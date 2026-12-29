package main.archipelago

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.uuid.Uuid

@Serializable
sealed interface OutgoingPacket

@Serializable
@SerialName("Connect")
data class ConnectPacket(
	val name: String,
	val game: GameName,
	val password: String = "",
	val version: Version = Version(0, 6, 8),
	val uuid: String = Uuid.random().toString(),
	val itemsHandling: ItemsHandling = ItemsHandling.None,
	val tags: List<ClientTag> = listOf(),
	val slotData: Boolean = false,
) : OutgoingPacket

/**
 * Update arguments from the Connect package, currently only updating tags and
 * items_handling is
 * supported.
 */
@Serializable
@SerialName("ConnectUpdate")
data class ConnectUpdatePacket(
	/** Flags configuring which items should be sent by the server. */
	val itemsHandling: ItemsHandling,
	/**
	 * Denotes special features or capabilities that the sender is capable of.
	 * [ClientTag]
	 */
	val tags: List<ClientTag>,
) : OutgoingPacket

@Serializable
@SerialName("Sync")
object SyncPacket : OutgoingPacket

@Serializable
@SerialName("LocationChecks")
data class LocationChecksPacket(
	val locations: List<LocationId>,
) : OutgoingPacket

/**
 * Sent to the server to retrieve the items that are on a specified list of
 * locations. The
 * server will respond with a [LocationInfoPacket] containing the items located
 * in the scouted locations. Fully remote clients without a patch file may use
 * this to "place"
 * items onto their in-game locations, most commonly to display their names or
 * item
 * classifications before/upon pickup.
 *
 * [LocationScoutsPacket] can also be used to inform the server of locations the
 * client has seen, but
 * not checked. This creates a hint as if the player had run !hint_location on a
 * location, but
 * without deducting hint points. This is useful in cases where an item appears
 * in the game
 * world, such as 'ledge items' in A Link to the Past. To do this, set the
 * [createAsHint]
 * parameter to a non-zero value.
 *
 * Note that [LocationScoutsPacket] with a non-zero [createAsHint] value will
 * always create a
 * persistent hint (listed in the Hints tab of concerning players' TextClients),
 * even if the
 * location was already found. If this is not desired behavior, you need to
 * prevent sending
 * [LocationScoutsPacket] with [createAsHint] for already found locations in
 * your client-side code.
 */
@Serializable
@SerialName("LocationScouts")
data class LocationScoutsPacket(
	/**
	 * The ids of the locations seen by the client. May contain any number of
	 * locations, even
	 * ones sent before; duplicates do not cause issues with the Archipelago
	 * server.
	 */
	val locations: List<Int>,
	/**
	 * If non-zero, the scouted locations get created and broadcasted as a
	 * player-visible hint.
	 *
	 * If 2 only new hints are broadcast, however this does not remove them from
	 * the
	 * LocationInfo reply.
	 */
	val createAsHint: Int,
) : OutgoingPacket

@Serializable
@SerialName("CreateHints")
data class CreateHintsPacket(
	val locations: List<Int>,
	val player: Int,
	val status: HintStatus,
) : OutgoingPacket

@Serializable
@SerialName("UpdateHint")
data class UpdateHintPacket(
	val player: Int,
	val location: Int,
	val status: HintStatus,
) : OutgoingPacket

@Serializable
@SerialName("StatusUpdate")
data class StatusUpdatePacket(
	val status: ClientStatus,
) : OutgoingPacket

@Serializable
@SerialName("Say")
data class SayPacket(
	val text: String,
) : OutgoingPacket

@Serializable
@SerialName("GetDataPackage")
data class GetDataPackagePacket(
	val games: List<GameName>,
) : OutgoingPacket

@Serializable
@SerialName("Bounce")
data class BouncePacket(
	// the server yells loudly if any of these are present as null, so don't encode them
	@EncodeDefault(EncodeDefault.Mode.NEVER) val teams: List<Int>? = null,
	@EncodeDefault(EncodeDefault.Mode.NEVER) val games: List<String>? = null,
	@EncodeDefault(EncodeDefault.Mode.NEVER) val slots: List<Int>? = null,
	@EncodeDefault(EncodeDefault.Mode.NEVER) val tags: List<ClientTag>? = null,
	@EncodeDefault(EncodeDefault.Mode.NEVER) val operator: String? = null,
	@EncodeDefault(EncodeDefault.Mode.NEVER) val data: JsonObject? = null,
) : OutgoingPacket

@Serializable
@SerialName("Get")
data class GetPacket(
	val keys: List<String>,
) : OutgoingPacket

@Serializable
@SerialName("Set")
data class SetPacket(
	val keys: List<String>,
	val default: JsonElement,
	val wantReply: Boolean,
	val operations: List<JsonElement>, // TODO
) : OutgoingPacket

@Serializable
@SerialName("SetNotify")
data class SetNotifyPacket(
	val keys: List<String>,
) : OutgoingPacket
