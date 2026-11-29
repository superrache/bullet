package fr.lifecontrol.app.data.cards

import com.google.common.truth.Truth.assertThat
import fr.lifecontrol.app.data.db.CardEntity
import org.junit.Test
import java.util.Base64

class TradeProtocolTest {

    private val a = TradeCard("Q90", "Paris", "RARE", "monuments")
    private val b = TradeCard("Q2", "Terre", "LEGENDARY", "space")

    @Test
    fun lesTroisMessages_fontLAllerRetour() {
        val session = TradeCodec.newSession()
        val messages = listOf(
            TradeMessage.Offer(session, a),
            TradeMessage.Accept(session, a, b),
            TradeMessage.Confirm(session, a, b),
            // Don : offre en cadeau, rien en retour.
            TradeMessage.Offer(session, a, gift = true),
            TradeMessage.Accept(session, a, null),
            TradeMessage.Confirm(session, a, null),
        )
        for (m in messages) {
            val text = TradeCodec.encode(m)
            assertThat(text).startsWith(TradeCodec.PREFIX)
            assertThat(TradeCodec.decode(text)).isEqualTo(TradeDecode.Ok(m))
        }
    }

    @Test
    fun qrCourt_etSansDonneeDuJournal() {
        val text = TradeCodec.encode(TradeMessage.Accept(TradeCodec.newSession(), a, b.copy(themeId = null)))
        assertThat(text.length).isLessThan(250)
        val json = String(Base64.getUrlDecoder().decode(text.removePrefix(TradeCodec.PREFIX)))
        assertThat(json).doesNotContain("day")
        assertThat(json).doesNotContain("rate")
        assertThat(json).doesNotContain("null")
    }

    @Test
    fun sessionsAleatoires() {
        assertThat((1..50).map { TradeCodec.newSession() }.toSet()).hasSize(50)
    }

    @Test
    fun codesInvalides_refuses() {
        assertThat(TradeCodec.decode("https://example.org")).isEqualTo(TradeDecode.Invalid)
        assertThat(TradeCodec.decode(TradeCodec.PREFIX + "%%%")).isEqualTo(TradeDecode.Invalid)
        assertThat(TradeCodec.decode(TradeCodec.PREFIX + b64("""{"v":1,"t":"accept","s":"x","b":{"q":"Q1","n":"A","r":"RARE"}}""")))
            .isEqualTo(TradeDecode.Invalid)
        assertThat(TradeCodec.decode(TradeCodec.PREFIX + b64("""{"v":1,"t":"gift","s":"x"}"""))).isEqualTo(TradeDecode.Invalid)
        assertThat(TradeCodec.decode(TradeCodec.PREFIX + b64("""{"v":1,"t":"offer","s":"","a":{"q":"Q1","n":"A","r":"RARE"}}""")))
            .isEqualTo(TradeDecode.Invalid)
    }

    @Test
    fun versionPlusRecente_signalee() {
        val text = TradeCodec.PREFIX + b64("""{"v":2,"t":"offer","s":"x","a":{"q":"Q1","n":"A","r":"RARE"},"extra":1}""")
        assertThat(TradeCodec.decode(text)).isEqualTo(TradeDecode.TooNew)
    }

    @Test
    fun memeCarte_parIdentifiantOuTitre() {
        val card = CardEntity("day-2026-11-29", "2026-11-29", "day", "RARE", 0.5, CardEntity.STATUS_READY, 1L, qid = "Q90", title = "Paris")
        assertThat(a.sameAs(card)).isTrue()
        assertThat(a.copy(qid = "Q1").sameAs(card)).isTrue()
        assertThat(a.copy(title = "paris").sameAs(card.copy(qid = null))).isTrue()
        assertThat(b.sameAs(card)).isFalse()
        assertThat(TradeCard.of(card)).isEqualTo(TradeCard("Q90", "Paris", "RARE", null))
        assertThat(TradeCard.of(card.copy(status = CardEntity.STATUS_PENDING))).isNull()
    }

    private fun b64(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
}
