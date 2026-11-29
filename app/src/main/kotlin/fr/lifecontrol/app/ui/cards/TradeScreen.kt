package fr.lifecontrol.app.ui.cards

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lifecontrol.app.R
import fr.lifecontrol.app.data.cards.TradeCard
import fr.lifecontrol.app.data.cards.TradeCodec
import fr.lifecontrol.app.data.cards.TradeDecode
import fr.lifecontrol.app.data.cards.TradeMessage
import fr.lifecontrol.app.data.content.CardRarity
import fr.lifecontrol.app.data.content.CardThemeRepository
import fr.lifecontrol.app.data.db.CardEntity
import fr.lifecontrol.app.data.repository.CardService
import fr.lifecontrol.app.data.repository.TradeOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Étapes d'un échange ou d'un don (F-18c). A propose (ou offre), B répond. Lors d'un échange, personne ne donne
 * sa carte avant d'avoir reçu celle de l'autre : A le fait en lisant l'acceptation de B, B en lisant la confirmation
 * de A. Un don suit les mêmes étapes, sans carte en retour.
 */
sealed interface TradeStep {
    data object Start : TradeStep

    // --- A : celui qui propose ou offre ---
    data class PickOffer(val gift: Boolean) : TradeStep
    data class ShowOffer(val offer: TradeMessage.Offer, val cardId: String) : TradeStep
    data class ScanAccept(val offer: TradeMessage.Offer, val cardId: String) : TradeStep
    data class ReviewAccept(val offer: TradeMessage.Offer, val accept: TradeMessage.Accept, val cardId: String) : TradeStep
    data class ShowConfirm(val confirm: TradeMessage.Confirm, val receivedId: String?) : TradeStep

    // --- B : celui qui répond (cardId null : rien donné en retour) ---
    data object ScanOffer : TradeStep
    data class PickReturn(val offer: TradeMessage.Offer) : TradeStep
    data class ShowAccept(val offer: TradeMessage.Offer, val accept: TradeMessage.Accept, val cardId: String?) : TradeStep
    data class ScanConfirm(val offer: TradeMessage.Offer, val accept: TradeMessage.Accept, val cardId: String?) : TradeStep
    data class Done(val receivedId: String, val gift: Boolean) : TradeStep
}

data class TradeUiState(val step: TradeStep = TradeStep.Start, @StringRes val error: Int? = null, val busy: Boolean = false)

@HiltViewModel
class TradeViewModel @Inject constructor(
    private val cardService: CardService,
    private val themes: CardThemeRepository,
) : ViewModel() {
    val cards = cardService.cards

    private val _state = MutableStateFlow(TradeUiState())
    val state: StateFlow<TradeUiState> = _state.asStateFlow()

    /** Dernier QR lu : le scanner le relit à chaque image, on ne le traite qu'une fois. */
    private var lastScan: String? = null

    fun themeLabel(card: TradeCard): String? = card.themeId?.let(themes::theme)?.displayName

    private fun go(step: TradeStep) {
        lastScan = null
        _state.value = TradeUiState(step)
    }

    private fun fail(@StringRes error: Int) = _state.update { it.copy(error = error, busy = false) }

    fun propose() = go(TradeStep.PickOffer(gift = false))
    fun offerGift() = go(TradeStep.PickOffer(gift = true))
    fun respond() = go(TradeStep.ScanOffer)

    fun pickOffer(card: CardEntity) {
        val step = _state.value.step as? TradeStep.PickOffer ?: return
        val offered = TradeCard.of(card) ?: return
        go(TradeStep.ShowOffer(TradeMessage.Offer(TradeCodec.newSession(), offered, step.gift), card.id))
    }

    /** B répond avec une carte, ou sans rien en retour ([card] null : cadeau accepté ou demandé). */
    fun pickReturn(card: CardEntity?) {
        val step = _state.value.step as? TradeStep.PickReturn ?: return
        val returned = card?.let { TradeCard.of(it) ?: return }
        val accept = TradeMessage.Accept(step.offer.session, step.offer.offered, returned)
        go(TradeStep.ShowAccept(step.offer, accept, card?.id))
    }

    fun scanReply() {
        val step = _state.value.step as? TradeStep.ShowOffer ?: return
        go(TradeStep.ScanAccept(step.offer, step.cardId))
    }

    fun scanConfirm() {
        val step = _state.value.step as? TradeStep.ShowAccept ?: return
        go(TradeStep.ScanConfirm(step.offer, step.accept, step.cardId))
    }

    /** Retour d'une étape (false : quitter l'échange). */
    fun back(): Boolean {
        val previous = when (val s = _state.value.step) {
            TradeStep.Start, is TradeStep.ShowConfirm, is TradeStep.Done -> return false
            is TradeStep.PickOffer, TradeStep.ScanOffer -> TradeStep.Start
            is TradeStep.ShowOffer -> TradeStep.PickOffer(s.offer.gift)
            is TradeStep.ScanAccept -> TradeStep.ShowOffer(s.offer, s.cardId)
            is TradeStep.ReviewAccept -> TradeStep.ScanAccept(s.offer, s.cardId)
            is TradeStep.PickReturn -> TradeStep.ScanOffer
            is TradeStep.ShowAccept -> TradeStep.PickReturn(s.offer)
            is TradeStep.ScanConfirm -> TradeStep.ShowAccept(s.offer, s.accept, s.cardId)
        }
        go(previous)
        return true
    }

    fun onScanned(text: String) {
        if (text == lastScan || _state.value.busy) return
        lastScan = text
        val message = when (val decoded = TradeCodec.decode(text)) {
            TradeDecode.Invalid -> return fail(R.string.trade_error_invalid)
            TradeDecode.TooNew -> return fail(R.string.trade_error_too_new)
            is TradeDecode.Ok -> decoded.message
        }
        when (val step = _state.value.step) {
            TradeStep.ScanOffer -> {
                if (message !is TradeMessage.Offer) return fail(R.string.trade_error_not_offer)
                _state.update { it.copy(busy = true) }
                viewModelScope.launch {
                    if (cardService.owns(message.offered)) fail(R.string.trade_error_offer_owned) else go(TradeStep.PickReturn(message))
                }
            }
            is TradeStep.ScanAccept -> {
                if (message !is TradeMessage.Accept) return fail(R.string.trade_error_not_accept)
                if (message.session != step.offer.session || message.offered != step.offer.offered) {
                    return fail(R.string.trade_error_other_session)
                }
                _state.update { it.copy(busy = true) }
                viewModelScope.launch {
                    val returned = message.returned
                    if (returned != null && cardService.owns(returned)) fail(R.string.trade_error_return_owned)
                    else go(TradeStep.ReviewAccept(step.offer, message, step.cardId))
                }
            }
            is TradeStep.ScanConfirm -> {
                if (message !is TradeMessage.Confirm) return fail(R.string.trade_error_not_confirm)
                if (message.session != step.accept.session || message.offered != step.accept.offered || message.returned != step.accept.returned) {
                    return fail(R.string.trade_error_other_session)
                }
                commit(step.cardId, message.offered) { TradeStep.Done(it!!, gift = step.cardId == null) }
            }
            else -> Unit
        }
    }

    /** A valide : il donne sa carte (et reçoit celle de B, s'il y en a une), puis affiche la confirmation. */
    fun acceptTrade() {
        val step = _state.value.step as? TradeStep.ReviewAccept ?: return
        val a = step.accept
        commit(step.cardId, a.returned) { TradeStep.ShowConfirm(TradeMessage.Confirm(a.session, a.offered, a.returned), it) }
    }

    private fun commit(givenId: String?, received: TradeCard?, next: (String?) -> TradeStep) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val outcome = cardService.trade(givenId, received)) {
                is TradeOutcome.Done -> go(next(outcome.receivedId))
                TradeOutcome.CardGone -> fail(R.string.trade_error_card_gone)
                TradeOutcome.AlreadyOwned -> fail(R.string.trade_error_return_owned)
            }
        }
    }
}

@Composable
fun CardTradeScreen(onBack: () -> Unit, viewModel: TradeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var confirmLeave by remember { mutableStateOf(false) }
    val leave = {
        if (state.step is TradeStep.ShowConfirm) confirmLeave = true
        else if (!viewModel.back()) onBack()
    }
    BackHandler(onBack = leave)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trade_title)) },
                navigationIcon = {
                    IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back)) }
                },
            )
        },
    ) { padding ->
        val ready = cards.filter { it.isReady }
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (val step = state.step) {
                TradeStep.Start -> StartStep(onPropose = viewModel::propose, onGift = viewModel::offerGift, onRespond = viewModel::respond)
                is TradeStep.PickOffer -> CardPicker(
                    ready,
                    header = { StepText(1, if (step.gift) R.string.trade_pick_gift else R.string.trade_pick_offer) },
                    onPick = viewModel::pickOffer,
                )
                is TradeStep.ShowOffer -> QrStep(
                    stepNo = 1,
                    text = if (step.offer.gift) R.string.trade_show_gift else R.string.trade_show_offer,
                    payload = TradeCodec.encode(step.offer),
                    action = R.string.trade_scan_reply,
                    onAction = viewModel::scanReply,
                ) { OwnCard(cards, step.cardId, if (step.offer.gift) R.string.trade_your_gift else R.string.trade_your_card) }
                is TradeStep.ScanAccept -> ScanStep(3, R.string.trade_scan_accept, state, viewModel::onScanned)
                is TradeStep.ReviewAccept -> ReviewStep(
                    step = step,
                    themeLabel = step.accept.returned?.let(viewModel::themeLabel),
                    given = cards.firstOrNull { it.id == step.cardId },
                    state = state,
                    onAccept = viewModel::acceptTrade,
                    onRefuse = onBack,
                )
                is TradeStep.ShowConfirm -> QrStep(
                    stepNo = 4,
                    text = if (step.receivedId == null) R.string.trade_show_confirm_gift else R.string.trade_show_confirm,
                    payload = TradeCodec.encode(step.confirm),
                    action = R.string.trade_finish,
                    onAction = { confirmLeave = true },
                ) { step.receivedId?.let { ReceivedCard(cards, it) } }
                TradeStep.ScanOffer -> ScanStep(1, R.string.trade_scan_offer, state, viewModel::onScanned)
                is TradeStep.PickReturn -> if (step.offer.gift) {
                    GiftStep(step.offer.offered, viewModel.themeLabel(step.offer.offered), onAccept = { viewModel.pickReturn(null) })
                } else {
                    CardPicker(
                        ready,
                        header = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.trade_they_offer), style = MaterialTheme.typography.titleSmall)
                                TradeCardPreview(step.offer.offered, viewModel.themeLabel(step.offer.offered), Modifier.widthIn(max = 150.dp))
                                StepText(2, R.string.trade_pick_return)
                            }
                        },
                        footer = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = { viewModel.pickReturn(null) }, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(R.string.trade_ask_gift))
                                }
                                Text(
                                    stringResource(R.string.trade_ask_gift_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onPick = viewModel::pickReturn,
                    )
                }
                is TradeStep.ShowAccept -> QrStep(
                    stepNo = 2,
                    text = if (step.accept.isGift) R.string.trade_show_accept_gift else R.string.trade_show_accept,
                    payload = TradeCodec.encode(step.accept),
                    action = R.string.trade_scan_confirm,
                    onAction = viewModel::scanConfirm,
                ) { step.cardId?.let { OwnCard(cards, it, R.string.trade_your_card) } }
                is TradeStep.ScanConfirm -> ScanStep(4, R.string.trade_scan_confirm_text, state, viewModel::onScanned)
                is TradeStep.Done -> DoneStep(cards, step.receivedId, step.gift, onBack)
            }
        }
    }

    if (confirmLeave) {
        val gift = (state.step as? TradeStep.ShowConfirm)?.receivedId == null
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            text = { Text(stringResource(if (gift) R.string.trade_leave_confirm_gift else R.string.trade_leave_confirm)) },
            confirmButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.trade_finish)) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(stringResource(R.string.trade_keep_qr)) } },
        )
    }
}

@Composable
private fun StepText(stepNo: Int, @StringRes text: Int) {
    Column {
        Text(
            stringResource(R.string.trade_step, stepNo),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StepColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
private fun StartStep(onPropose: () -> Unit, onGift: () -> Unit, onRespond: () -> Unit) {
    StepColumn {
        Text("🔁", fontSize = 56.sp)
        Text(stringResource(R.string.trade_intro), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        RoleCard(Icons.Rounded.SwapHoriz, R.string.trade_role_propose, R.string.trade_role_propose_text, onPropose)
        RoleCard(Icons.Rounded.Redeem, R.string.trade_role_gift, R.string.trade_role_gift_text, onGift)
        RoleCard(Icons.Rounded.QrCodeScanner, R.string.trade_role_respond, R.string.trade_role_respond_text, onRespond)
        Text(
            stringResource(R.string.trade_safety),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RoleCard(icon: androidx.compose.ui.graphics.vector.ImageVector, @StringRes title: Int, @StringRes text: Int, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(16.dp))
            Column {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CardPicker(
    cards: List<CardEntity>,
    header: @Composable () -> Unit,
    onPick: (CardEntity) -> Unit,
    footer: (@Composable () -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { header() }
        if (cards.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.trade_no_card), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(cards, key = { it.id }) { card -> CardTile(card, Modifier.clickable { onPick(card) }) }
        footer?.let { item(span = { GridItemSpan(maxLineSpan) }) { it() } }
    }
}

@Composable
private fun QrStep(
    stepNo: Int,
    @StringRes text: Int,
    payload: String,
    @StringRes action: Int,
    onAction: () -> Unit,
    card: @Composable () -> Unit,
) {
    StepColumn {
        StepText(stepNo, text)
        QrCode(payload, Modifier.fillMaxWidth().widthIn(max = 360.dp))
        card()
        Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(stringResource(action)) }
    }
}

@Composable
private fun ScanStep(stepNo: Int, @StringRes text: Int, state: TradeUiState, onScanned: (String) -> Unit) {
    StepColumn {
        StepText(stepNo, text)
        QrScanner(onScanned, Modifier.fillMaxWidth().widthIn(max = 360.dp))
        if (state.busy) CircularProgressIndicator()
        state.error?.let { ErrorText(it) }
    }
}

@Composable
private fun ErrorText(@StringRes error: Int) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
        Text(
            stringResource(error),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun ReviewStep(
    step: TradeStep.ReviewAccept,
    themeLabel: String?,
    given: CardEntity?,
    state: TradeUiState,
    onAccept: () -> Unit,
    onRefuse: () -> Unit,
) {
    val received = step.accept.returned
    StepColumn {
        StepText(
            3,
            when {
                received != null -> R.string.trade_review
                step.offer.gift -> R.string.trade_review_gift
                else -> R.string.trade_review_free
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            given?.let { CardTile(it, Modifier.widthIn(max = 130.dp)) }
            if (received != null) {
                Text("⇄", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
                TradeCardPreview(received, themeLabel, Modifier.widthIn(max = 130.dp))
            } else {
                Text("🎁", fontSize = 40.sp)
            }
        }
        if (received == null) {
            Text(
                stringResource(R.string.trade_nothing_back),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        state.error?.let { ErrorText(it) }
        Button(onClick = onAccept, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (received == null) R.string.trade_give else R.string.trade_do))
        }
        OutlinedButton(onClick = onRefuse, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.trade_refuse)) }
    }
}

/** B reçoit une carte offerte : rien à donner en retour. */
@Composable
private fun GiftStep(card: TradeCard, themeLabel: String?, onAccept: () -> Unit) {
    StepColumn {
        Text("🎁", fontSize = 56.sp)
        StepText(2, R.string.trade_they_gift)
        TradeCardPreview(card, themeLabel, Modifier.widthIn(max = 150.dp))
        Text(
            stringResource(R.string.trade_gift_text),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.trade_accept_gift)) }
    }
}

@Composable
private fun DoneStep(cards: List<CardEntity>, receivedId: String, gift: Boolean, onClose: () -> Unit) {
    StepColumn {
        Text(if (gift) "🎁" else "🎉", fontSize = 56.sp)
        Text(
            stringResource(if (gift) R.string.trade_done_gift else R.string.trade_done),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        ReceivedCard(cards, receivedId)
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_close)) }
    }
}

@Composable
private fun OwnCard(cards: List<CardEntity>, cardId: String, @StringRes label: Int) {
    cards.firstOrNull { it.id == cardId }?.let {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
            CardTile(it, Modifier.widthIn(max = 130.dp))
        }
    }
}

/** Carte reçue : affichée dès qu'elle est récupérée sur Wikipédia. */
@Composable
private fun ReceivedCard(cards: List<CardEntity>, receivedId: String) {
    val card = cards.firstOrNull { it.id == receivedId } ?: return
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.trade_received), style = MaterialTheme.typography.labelLarge)
        Box(Modifier.widthIn(max = 130.dp)) {
            if (card.isReady) {
                var open by remember { mutableStateOf(false) }
                CardTile(card, Modifier.clickable { open = true })
                if (open) CardDetailDialog(card) { open = false }
            } else {
                TradeCardPreview(
                    TradeCard(card.qid.orEmpty(), card.title.orEmpty(), card.rarity, card.themeId),
                    card.themeLabel,
                    Modifier,
                    loading = true,
                )
            }
        }
    }
}

/** Aperçu d'une carte qu'on n'a pas encore (sans image) : cadre de la rareté, titre et thème. */
@Composable
private fun TradeCardPreview(card: TradeCard, themeLabel: String?, modifier: Modifier, loading: Boolean = false) {
    val rarity = CardRarity.parse(card.rarity)
    val color = rarityColor(rarity)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .aspectRatio(0.72f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.6f))))
            .padding(5.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(rarityLabel(rarity), style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
            Text(
                card.title,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            themeLabel?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
            if (loading) {
                Spacer(Modifier.height(4.dp))
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
    }
}
