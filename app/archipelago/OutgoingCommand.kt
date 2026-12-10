package app.archipelago

import app.helpers.IntEnum
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
sealed class OutgoingCommand {
    @Serializable
    @SerialName("Connect")
    data class Connect(
        val name: String,
        val game: String,
        val password: String? = null,
        val version: Version = Version(0, 6, 0),
        val uuid: String = getArchipelagoCachedPlayerId(),
        val itemsHandling: ItemsHandling = ItemsHandling.None,
        val tags: List<ClientTag> = listOf(),
        val slotData: Boolean = false,
    ) : OutgoingCommand()

    /**
     * Update arguments from the Connect package, currently only updating tags and items_handling is
     * supported.
     */
    @Serializable
    @SerialName("ConnectUpdate")
    data class ConnectUpdate(
        /** Flags configuring which items should be sent by the server. */
        val itemsHandling: ItemsHandling,
        /** Denotes special features or capabilities that the sender is capable of. [ClientTag] */
        val tags: List<ClientTag>,
    ) : OutgoingCommand()

    @Serializable @SerialName("Sync") object Sync : OutgoingCommand()

    @Serializable
    @SerialName("LocationChecks")
    data class LocationChecks(val locations: List<Int>) : OutgoingCommand() {
        constructor(vararg locationIds: Int) : this(locations = locationIds.toList())
    }

    /**
     * Sent to the server to retrieve the items that are on a specified list of locations. The
     * server will respond with a [IncomingCommand.LocationInfo] packet containing the items located
     * in the scouted locations. Fully remote clients without a patch file may use this to "place"
     * items onto their in-game locations, most commonly to display their names or item
     * classifications before/upon pickup.
     *
     * [LocationScouts] can also be used to inform the server of locations the client has seen, but
     * not checked. This creates a hint as if the player had run !hint_location on a location, but
     * without deducting hint points. This is useful in cases where an item appears in the game
     * world, such as 'ledge items' in A Link to the Past. To do this, set the [createAsHint]
     * parameter to a non-zero value.
     *
     * Note that [LocationScouts] with a non-zero [createAsHint] value will always create a
     * persistent hint (listed in the Hints tab of concerning players' TextClients), even if the
     * location was already found. If this is not desired behavior, you need to prevent sending
     * [LocationScouts] with [createAsHint] for already found locations in your client-side code.
     */
    @Serializable
    @SerialName("LocationScouts")
    data class LocationScouts(
        /**
         * The ids of the locations seen by the client. May contain any number of locations, even
         * ones sent before; duplicates do not cause issues with the Archipelago server.
         */
        val locations: List<Int>,

        /**
         * If non-zero, the scouted locations get created and broadcasted as a player-visible hint.
         *
         * If 2 only new hints are broadcast, however this does not remove them from the
         * LocationInfo reply.
         */
        val createAsHint: Int,
    ) : OutgoingCommand()

    @Serializable
    @SerialName("CreateHints")
    data class CreateHints(
        val locations: List<Int>,
        val player: Int,
        val status: HintStatus,
    ) : OutgoingCommand()

    @Serializable
    @SerialName("UpdateHint")
    data class UpdateHint(
        val player: Int,
        val location: Int,
        val status: HintStatus,
    ) : OutgoingCommand()

    @Serializable
    @SerialName("StatusUpdate")
    data class StatusUpdate(val status: ClientStatus) : OutgoingCommand()

    @Serializable @SerialName("Say") data class Say(val text: String) : OutgoingCommand()

    @Serializable
    @SerialName("GetDataPackage")
    data class GetDataPackage(val games: List<String>) : OutgoingCommand()

    @Serializable
    @SerialName("Bounce")
    data class Bounce(
        @EncodeDefault(EncodeDefault.Mode.NEVER) val teams: List<Int>? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER) val games: List<String>? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER) val slots: List<Int>? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER) val tags: List<ClientTag>? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER) val operator: String? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER) val data: JsonObject? = null,
    ) : OutgoingCommand()

    @Serializable @SerialName("Get") data class Get(val keys: List<String>) : OutgoingCommand()

    @Serializable
    @SerialName("Set")
    data class Set(
        val keys: List<String>,
        val default: JsonElement,
        val wantReply: Boolean,
        val operations: List<JsonElement>, // TODO
    ) : OutgoingCommand()

    @Serializable
    @SerialName("SetNotify")
    data class SetNotify(val keys: List<String>) : OutgoingCommand()

    enum class ClientStatus(override val value: Int) : IntEnum {
        Unknown(0),
        Connected(5),
        Ready(10),
        Playing(20),
        Goal(30),
    }
}
