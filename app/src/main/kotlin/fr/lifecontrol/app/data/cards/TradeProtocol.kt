package fr.lifecontrol.app.data.cards

import fr.lifecontrol.app.data.db.CardEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64

/**
 * Carte telle qu'elle voyage dans un QR d'échange (F-18c) : de quoi la retrouver sur Wikipédia, rien de plus.
 * Ni date ni taux de réussite : aucune donnée du journal ne quitte le téléphone.
 */
@Serializable
data class TradeCard(
    @SerialName("q") val qid: String,
    @SerialName("n") val title: String,
    @SerialName("r") val rarity: String,
    @SerialName("h") val themeId: String? = null,
) {
    /** Même carte : même identifiant Wikidata ou même titre (comme le tirage, qui ne donne jamais deux fois la même). */
    fun sameAs(card: CardEntity): Boolean =
        (card.qid != null && card.qid.equals(qid, ignoreCase = true)) || (card.title != null && card.title.equals(title, ignoreCase = true))

    companion object {
        fun of(card: CardEntity): TradeCard? {
            if (!card.isReady) return null
            return TradeCard(card.qid ?: return null, card.title ?: return null, card.rarity, card.themeId)
        }
    }
}

/**
 * Les trois QR d'un échange entre A (qui propose) et B :
 *  1. [Offer] (A → B) : la carte de A ([gift] : offerte, sans rien attendre en retour) ;
 *  2. [Accept] (B → A) : la carte de B (null : B l'accepte en cadeau), et le rappel de l'offre ;
 *  3. [Confirm] (A → B) : A a donné sa carte, B peut la recevoir.
 * Tous portent l'identifiant de [session] : un QR d'un autre échange est refusé. Même pour un don, la carte quitte
 * A avant d'arriver chez B : un QR scanné par plusieurs personnes ne crée pas de copies.
 */
sealed interface TradeMessage {
    val session: String

    data class Offer(override val session: String, val offered: TradeCard, val gift: Boolean = false) : TradeMessage

    /** [returned] null : rien en retour (don). */
    data class Accept(override val session: String, val offered: TradeCard, val returned: TradeCard?) : TradeMessage {
        val isGift: Boolean get() = returned == null
    }

    data class Confirm(override val session: String, val offered: TradeCard, val returned: TradeCard?) : TradeMessage
}

/** Résultat de la lecture d'un QR. */
sealed interface TradeDecode {
    data class Ok(val message: TradeMessage) : TradeDecode

    /** QR d'une version plus récente de l'application. */
    data object TooNew : TradeDecode

    /** Pas un QR d'échange (ou illisible). */
    data object Invalid : TradeDecode
}

object TradeCodec {
    const val PREFIX = "BULLET-TRADE:"
    const val VERSION = 1

    @Serializable
    private data class Wire(
        val v: Int,
        val t: String,
        val s: String,
        val a: TradeCard? = null,
        val b: TradeCard? = null,
        /** Offre faite en cadeau. */
        val g: Boolean = false,
    )

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = false }
    private val random = SecureRandom()

    fun newSession(): String {
        val bytes = ByteArray(9).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun encode(message: TradeMessage): String {
        val wire = when (message) {
            is TradeMessage.Offer -> Wire(VERSION, "offer", message.session, message.offered, g = message.gift)
            is TradeMessage.Accept -> Wire(VERSION, "accept", message.session, message.offered, message.returned)
            is TradeMessage.Confirm -> Wire(VERSION, "confirm", message.session, message.offered, message.returned)
        }
        val bytes = json.encodeToString(Wire.serializer(), wire).toByteArray(Charsets.UTF_8)
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun decode(text: String): TradeDecode {
        if (!text.startsWith(PREFIX)) return TradeDecode.Invalid
        val wire = try {
            val bytes = Base64.getUrlDecoder().decode(text.removePrefix(PREFIX).trim())
            json.decodeFromString(Wire.serializer(), bytes.toString(Charsets.UTF_8))
        } catch (e: IllegalArgumentException) {
            // Base64 ou JSON invalide (SerializationException en hérite).
            return TradeDecode.Invalid
        }
        if (wire.v > VERSION) return TradeDecode.TooNew
        if (wire.s.isBlank()) return TradeDecode.Invalid
        val message = when (wire.t) {
            "offer" -> wire.a?.let { TradeMessage.Offer(wire.s, it, wire.g) }
            "accept" -> wire.a?.let { TradeMessage.Accept(wire.s, it, wire.b) }
            "confirm" -> wire.a?.let { TradeMessage.Confirm(wire.s, it, wire.b) }
            else -> null
        } ?: return TradeDecode.Invalid
        return TradeDecode.Ok(message)
    }
}
