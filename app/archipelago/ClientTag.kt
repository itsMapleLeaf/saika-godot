package app.archipelago

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class ClientTag(val string: String) {
    companion object {
        // Signifies that this client is a reference client, its usefulness is mostly in debugging
        // to compare client behaviours more easily.
        val AP = ClientTag("AP")

        // Client participates in the DeathLink mechanic, therefore will send and receive DeathLink
        // bounce packets.
        val DeathLink = ClientTag("DeathLink")

        // Indicates the client is a hint game, made to send hints instead of locations. Special
        // join/leave message, game is optional.
        val HintGame = ClientTag("HintGame")

        // Indicates the client is a tracker, made to track instead of sending locations. Special
        // join/leave message, game is optional.
        val Tracker = ClientTag("Tracker")

        // Indicates the client is a basic client, made to chat instead of sending locations.
        // Special join/leave message, game is optional.
        val TextOnly = ClientTag("TextOnly")

        // Indicates the client does not want to receive text messages, improving performance if not
        // needed.
        val NoText = ClientTag("NoText")
    }
}
