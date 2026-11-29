package fr.lifecontrol.app.data.repository

import fr.lifecontrol.app.data.cards.CardGenerator
import fr.lifecontrol.app.data.cards.CardImageStore
import fr.lifecontrol.app.data.cards.TradeCard
import fr.lifecontrol.app.data.content.CardThemeRepository
import fr.lifecontrol.app.data.content.CardRarity
import androidx.room.withTransaction
import fr.lifecontrol.app.data.db.AppDatabase
import fr.lifecontrol.app.data.db.CardEntity
import fr.lifecontrol.app.di.ApplicationScope
import fr.lifecontrol.domain.model.DayStatus
import fr.lifecontrol.domain.model.Direction
import fr.lifecontrol.domain.model.Frequency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

sealed interface TradeOutcome {
    /** [receivedId] null : don, rien reçu en retour. */
    data class Done(val receivedId: String?) : TradeOutcome

    /** La carte à donner n'est plus dans la collection (déjà échangée, données importées entre-temps…). */
    data object CardGone : TradeOutcome

    /** La carte à recevoir est déjà dans la collection. */
    data object AlreadyOwned : TradeOutcome
}

/** Statut d'une habitude pour un jour, avec ce qu'il faut pour le compter. */
data class HabitDay(val status: DayStatus, val weekly: Boolean = false, val passive: Boolean = false)

/** Bilan d'une journée pour la carte du jour. */
data class DayScore(val successes: Int, val total: Int, val complete: Boolean) {
    val rate: Double get() = if (total == 0) 0.0 else successes.toDouble() / total
}

object CardRules {
    /**
     * Compte les habitudes suivies ce jour-là.
     *  - « N fois par semaine » non réalisée aujourd'hui : ni comptée ni bloquante (pas un écart, RG-06) ;
     *  - mode passif (arrêter / limiter) pas encore saisi : compté comme tenu, comme il le sera en fin de journée ;
     *  - toute autre habitude en attente rend la journée incomplète ;
     *  - jour passé non renseigné : compté comme non tenu.
     */
    fun score(days: List<HabitDay>): DayScore {
        var successes = 0
        var total = 0
        var complete = true
        for (d in days) when (d.status) {
            DayStatus.SUCCESS -> { successes++; total++ }
            DayStatus.FAILURE, DayStatus.MISSING -> total++
            DayStatus.PENDING -> when {
                d.weekly -> Unit
                d.passive -> { successes++; total++ }
                else -> { total++; complete = false }
            }
            DayStatus.NEUTRAL, DayStatus.FUTURE -> Unit
        }
        return DayScore(successes, total, complete && total > 0)
    }

    /** Chaque tâche « À faire » cochée dans la journée ajoute cette chance d'améliorer la carte du jour… */
    const val LUCK_PER_TASK = 0.10

    /** … dans cette limite. */
    const val MAX_LUCK = 0.50

    /** Chance que la carte du jour monte d'un cran de rareté, selon le nombre de tâches cochées ce jour-là. */
    fun upgradeChance(tasksDone: Int): Double = (tasksDone * LUCK_PER_TASK).coerceIn(0.0, MAX_LUCK)

    /**
     * Rareté de la carte du jour : fixée par le taux de réussite, puis, avec une chance qui grandit avec les tâches
     * cochées ce jour-là ([upgradeChance]), un cran au-dessus (commune → rare, rare → légendaire).
     */
    fun rarity(rate: Double, tasksDone: Int, random: Random): CardRarity {
        val base = CardRarity.forSuccessRate(rate)
        val better = CardRarity.entries.getOrNull(base.ordinal + 1) ?: return base
        return if (random.nextDouble() < upgradeChance(tasksDone)) better else base
    }
}

/**
 * Carte du jour : une carte par jour, quoi qu'il arrive, dès que toutes les habitudes du jour sont renseignées
 * (ou le lendemain, avec le bilan final, si la journée est restée incomplète). Sa rareté dépend du taux de réussite,
 * avec une chance de mieux selon les tâches « À faire » cochées ce jour-là avant le tirage ([CardRules.rarity]).
 * Elle est générée en direct depuis Wikipédia ; hors connexion, elle reste « à récupérer » et sera générée plus tard.
 */
@Singleton
class CardService @Inject constructor(
    journalRepository: JournalRepository,
    todoRepository: TodoRepository,
    private val db: AppDatabase,
    private val generator: CardGenerator,
    private val images: CardImageStore,
    private val themes: CardThemeRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val cardDao = db.cardDao()
    private val awardMutex = Mutex()
    private val generateMutex = Mutex()

    /** Source d'aléa (remplaçable dans les tests). */
    var random: Random = Random.Default

    val cards: StateFlow<List<CardEntity>> = cardDao.observeAll()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _generating = MutableStateFlow<Set<String>>(emptySet())
    /** Cartes en cours de génération (animation de tirage). */
    val generating: StateFlow<Set<String>> = _generating.asStateFlow()

    private val _failed = MutableStateFlow<Set<String>>(emptySet())
    /** Cartes dont la dernière génération a échoué (hors connexion…). */
    val failed: StateFlow<Set<String>> = _failed.asStateFlow()

    private val revealChannel = Channel<String>(Channel.BUFFERED)
    /** Identifiants des cartes à révéler (le tirage s'affiche pendant la génération). */
    val reveals: Flow<String> = revealChannel.receiveAsFlow()

    init {
        scope.launch {
            combine(journalRepository.journal.filterNotNull(), todoRepository.todos) { journal, todos ->
                journal to todos.doneCountByDay()
            }.collectLatest { (journal, tasksDone) ->
                fun scoreOf(day: LocalDate) = CardRules.score(
                    journal.habits.filter { it.isActiveOn(day) }.map { h ->
                        HabitDay(
                            status = journal.history(h.id)?.status(day) ?: DayStatus.NEUTRAL,
                            weekly = h.goalAt(day).frequency is Frequency.TimesPerWeek,
                            passive = h.passiveMode && h.direction != Direction.START,
                        )
                    },
                )
                val yesterday = journal.today.minusDays(1)
                val yesterdayScore = scoreOf(yesterday)
                val todayScore = scoreOf(journal.today)
                withContext(NonCancellable) {
                    // La veille : bilan définitif, même si elle n'a pas été complétée.
                    if (yesterdayScore.total > 0) award(yesterday, yesterdayScore.rate, tasksDone[yesterday] ?: 0)
                    if (todayScore.complete) award(journal.today, todayScore.rate, tasksDone[journal.today] ?: 0)
                }
            }
        }
        scope.launch {
            images.keepOnly(cardDao.getAll().filter { !it.isTraded }.map { it.id }.toSet())
            retryPending()
        }
    }

    private suspend fun award(day: LocalDate, rate: Double, tasksDone: Int) = awardMutex.withLock {
        if (cardDao.get(CardEntity.dailyId(day.toString())) != null) return@withLock
        val card = CardEntity(
            id = CardEntity.dailyId(day.toString()),
            day = day.toString(),
            source = "day",
            rarity = CardRules.rarity(rate, tasksDone, random).name,
            successRate = rate,
            createdAt = System.currentTimeMillis(),
        )
        if (cardDao.insert(card) != -1L) {
            revealChannel.send(card.id)
            scope.launch { generate(card.id) }
        }
    }

    /** Génère les cartes restées à récupérer (au démarrage, au retour dans l'application, ou à la demande). */
    fun retryPending() {
        scope.launch {
            cardDao.getAll().filter { !it.isReady && !it.isTraded }.forEach { generate(it.id, revealWhenReady = it.id in _failed.value) }
        }
    }

    fun retry(cardId: String) {
        scope.launch { generate(cardId, revealWhenReady = false) }
    }

    private suspend fun generate(cardId: String, revealWhenReady: Boolean = false) {
        if (cardId in _generating.value) return
        _generating.update { it + cardId }
        _failed.update { it - cardId }
        try {
            generateMutex.withLock {
                val card = cardDao.get(cardId) ?: return
                if (card.isReady || card.isTraded) return
                val g = if (card.source == CardEntity.SOURCE_TRADE && card.title != null) {
                    // Carte reçue lors d'un échange : on sait déjà laquelle, il reste à la récupérer.
                    generator.fetch(card.title, card.themeId)
                } else {
                    val owned = cardDao.getAll().filter { it.isReady }.flatMap { listOfNotNull(it.qid, it.title) }.toSet()
                    generator.generate(CardRarity.parse(card.rarity), owned, random)
                }
                images.save(cardId, g.imageBytes)
                cardDao.update(
                    card.copy(
                        status = CardEntity.STATUS_READY, qid = g.qid, title = g.title, themeId = g.themeId,
                        themeLabel = g.themeLabel.ifBlank { card.themeLabel }, summary = g.summary, text = g.text, url = g.url, views = g.views,
                        imageUrl = g.imageUrl, imageArtist = g.imageArtist, imageLicense = g.imageLicense,
                        imageLicenseUrl = g.imageLicenseUrl, imagePage = g.imagePage,
                    ),
                )
            }
            if (revealWhenReady) revealChannel.send(cardId)
        } catch (e: IOException) {
            _failed.update { it + cardId }
        } finally {
            _generating.update { it - cardId }
        }
    }

    /** Image d'une carte ; retéléchargée si absente (après un import, par exemple). */
    suspend fun image(card: CardEntity, maxWidth: Int): android.graphics.Bitmap? {
        images.load(card.id, maxWidth)?.let { return it }
        val url = card.imageUrl ?: return null
        return try {
            images.save(card.id, generator.fetchImage(url))
            images.load(card.id, maxWidth)
        } catch (e: IOException) {
            null
        }
    }

    /** Déjà dans la collection (tirée ou à récupérer) ? */
    suspend fun owns(card: TradeCard): Boolean = cardDao.getAll().any { !it.isTraded && card.sameAs(it) }

    /**
     * Échange (F-18c) : donne [givenId] et reçoit [received], en une transaction. L'un des deux peut manquer :
     * un don (rien reçu en retour) ou un cadeau reçu (rien donné). La carte donnée reste comme trace
     * (statut TRADED) ; la carte reçue est récupérée sur Wikipédia (ou plus tard, hors connexion).
     */
    suspend fun trade(givenId: String?, received: TradeCard?): TradeOutcome {
        require(givenId != null || received != null)
        val result = awardMutex.withLock {
            db.withTransaction {
                val given = givenId?.let { cardDao.get(it) }
                if (givenId != null && (given == null || !given.isReady)) return@withTransaction TradeOutcome.CardGone
                if (received != null && cardDao.getAll().any { !it.isTraded && it.id != givenId && received.sameAs(it) }) {
                    return@withTransaction TradeOutcome.AlreadyOwned
                }
                given?.let { cardDao.update(it.copy(status = CardEntity.STATUS_TRADED)) }
                if (received == null) return@withTransaction TradeOutcome.Done(null)
                val card = CardEntity(
                    id = CardEntity.tradeId(UUID.randomUUID().toString()),
                    day = LocalDate.now().toString(),
                    source = CardEntity.SOURCE_TRADE,
                    rarity = CardRarity.parse(received.rarity).name,
                    successRate = -1.0,
                    createdAt = System.currentTimeMillis(),
                    qid = received.qid,
                    title = received.title,
                    themeId = received.themeId,
                    themeLabel = received.themeId?.let(themes::theme)?.displayName,
                )
                cardDao.insert(card)
                TradeOutcome.Done(card.id)
            }
        }
        if (result is TradeOutcome.Done) {
            givenId?.let { images.delete(it) }
            result.receivedId?.let { scope.launch { generate(it) } }
        }
        return result
    }

    /** Débogage : une carte de la rareté voulue, tout de suite (hors carte du jour). */
    fun debugDraw(rarity: CardRarity) {
        scope.launch {
            val card = CardEntity(
                id = "debug-" + UUID.randomUUID(),
                day = LocalDate.now().toString(),
                source = "debug",
                rarity = rarity.name,
                successRate = -1.0,
                createdAt = System.currentTimeMillis(),
            )
            cardDao.insert(card)
            revealChannel.send(card.id)
            generate(card.id)
        }
    }

    /** Débogage : oublie toutes les cartes, y compris celle du jour (qui pourra être regagnée). */
    fun debugReset() {
        scope.launch {
            awardMutex.withLock {
                cardDao.clear()
                images.keepOnly(emptySet())
            }
        }
    }
}
