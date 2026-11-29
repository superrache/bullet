package fr.lifecontrol.app.data

import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import fr.lifecontrol.app.data.cards.TradeCard
import fr.lifecontrol.app.data.content.CardRarity
import fr.lifecontrol.app.data.db.AppDatabase
import fr.lifecontrol.app.data.db.CardEntity
import fr.lifecontrol.app.data.repository.CardService
import fr.lifecontrol.app.data.repository.TradeOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/** Échange de cartes (F-18c), côté données : Hilt, Room et Wikipédia simulé (FakeWikimedia). */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = HiltTestApplication::class)
class CardTradeTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var cardService: CardService
    @Inject lateinit var db: AppDatabase

    @Before
    fun setUp() {
        hilt.inject()
        cardService.random = kotlin.random.Random(3)
    }

    private suspend fun readyCards(n: Int) = withTimeout(10_000) { cardService.cards.first { c -> c.count { it.isReady } >= n } }
        .filter { it.isReady }

    @Test
    fun echange_donneUneCarteEtRecupereLAutre() = runBlocking {
        cardService.debugDraw(CardRarity.COMMON)
        val given = readyCards(1).single()
        val received = TradeCard("Q42", "Sujet reçu", "LEGENDARY", "history")
        assertThat(cardService.owns(received)).isFalse()

        val outcome = cardService.trade(given.id, received)
        assertThat(outcome).isInstanceOf(TradeOutcome.Done::class.java)
        val id = (outcome as TradeOutcome.Done).receivedId
        assertThat(id).startsWith("trade-")

        // La carte reçue est récupérée sur Wikipédia, avec sa rareté d'origine.
        val card = withTimeout(10_000) { cardService.cards.first { c -> c.any { it.id == id && it.isReady } } }.single { it.id == id }
        assertThat(card.title).isEqualTo("Sujet reçu")
        assertThat(card.rarity).isEqualTo("LEGENDARY")
        assertThat(card.source).isEqualTo(CardEntity.SOURCE_TRADE)
        assertThat(card.successRate).isLessThan(0.0)
        assertThat(cardService.owns(received)).isTrue()

        // La carte donnée quitte la collection mais reste comme trace (la carte du jour n'est pas réattribuée).
        assertThat(cardService.cards.value.map { it.id }).doesNotContain(given.id)
        assertThat(db.cardDao().get(given.id)?.status).isEqualTo(CardEntity.STATUS_TRADED)

        // On ne redonne pas une carte déjà échangée.
        assertThat(cardService.trade(given.id, TradeCard("Q7", "Autre", "RARE"))).isEqualTo(TradeOutcome.CardGone)
    }

    @Test
    fun don_sansRienEnRetour() = runBlocking {
        cardService.debugDraw(CardRarity.RARE)
        val given = readyCards(1).single()

        // Celui qui offre : sa carte quitte la collection, il ne reçoit rien.
        assertThat(cardService.trade(given.id, null)).isEqualTo(TradeOutcome.Done(null))
        assertThat(cardService.cards.value.map { it.id }).doesNotContain(given.id)
        assertThat(db.cardDao().get(given.id)?.status).isEqualTo(CardEntity.STATUS_TRADED)

        // Celui qui reçoit le cadeau : une carte de plus, sans rien donner.
        val gift = TradeCard("Q5", "Cadeau", "RARE", "history")
        val outcome = cardService.trade(null, gift) as TradeOutcome.Done
        val id = outcome.receivedId!!
        val card = withTimeout(10_000) { cardService.cards.first { c -> c.any { it.id == id && it.isReady } } }.single { it.id == id }
        assertThat(card.title).isEqualTo("Cadeau")
        assertThat(cardService.trade(null, gift)).isEqualTo(TradeOutcome.AlreadyOwned)
    }

    @Test
    fun pasDeDoublon() = runBlocking {
        cardService.debugDraw(CardRarity.RARE)
        cardService.debugDraw(CardRarity.COMMON)
        val (first, second) = readyCards(2)
        val copy = TradeCard.of(second)!!
        assertThat(cardService.owns(copy)).isTrue()
        assertThat(cardService.trade(first.id, copy)).isEqualTo(TradeOutcome.AlreadyOwned)
        assertThat(db.cardDao().get(first.id)?.isReady).isTrue()
    }
}
