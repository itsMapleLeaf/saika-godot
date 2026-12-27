package app.archipelago.types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
sealed interface IncomingPacket

@Serializable
@SerialName("RoomInfo")
data class RoomInfoPacket(
	val password: Boolean,
	val games: List<GameName>,
	val tags: List<ClientTag>,
	val version: Version,
	val generatorVersion: Version,
	val permissions: Map<String, Int>,
	val hintCost: Int,
	val locationCheckPoints: Int,
	val datapackageChecksums: Map<GameName, String>,
	val seedName: String,
	val time: Double,
) : IncomingPacket

@Serializable
@SerialName("InvalidPacket")
data class InvalidPacket(
	val type: String,
	val text: String,
) : IncomingPacket

@Serializable
@SerialName("Connected")
data class ConnectedPacket(
	val team: TeamNumber,
	val slot: SlotNumber,
	val players: List<NetworkPlayer>,
	val missingLocations: List<LocationId>,
	val checkedLocations: List<LocationId>,
	val hintPoints: Int,
	val slotInfo: Map<SlotNumber, NetworkSlot>,
	/**
	 * Arbitrary slot data set by APWorlds.
	 * Keys correspond to [NetworkSlot.name]
	 */
	val slotData: Map<String, JsonElement>? = null,
) : IncomingPacket

@Serializable
@SerialName("ConnectionRefused")
data class ConnectionRefusedPacket(
	val errors: List<String>,
) : IncomingPacket

@Serializable
@SerialName("PrintJSON")
data class PrintJSONPacket(
	val data: List<JSONMessagePart>,
	val type: PrintJSONType = PrintJSONType.Chat,
	val receiving: SlotNumber? = null,
	val item: NetworkItem? = null,
	val found: Boolean? = null,
	val team: TeamNumber? = null,
	val slot: SlotNumber? = null,
	val message: String? = null,
	val tags: List<ClientTag>? = null,
	val countdown: Int? = null,
) : IncomingPacket

enum class PrintJSONType {
	// A player received an item.
	ItemSend,

	// A player used the !getitem command.
	ItemCheat,

	// A player hinted.
	Hint,

	// A player connected.
	Join,

	// A player disconnected.
	Part,

	// A player sent a chat message.
	Chat,

	// The server broadcasted a message.
	ServerChat,

	// The client has triggered a tutorial message, such as when first connecting.
	Tutorial,

	// A player changed their tags.
	TagsChanged,

	// Someone (usually the client) entered an ! command.
	CommandResult,

	// The client entered an !admin command.
	AdminCommandResult,

	// A player reached their goal.
	Goal,

	// A player released the remaining items in their world.
	Release,

	// A player collected the remaining items for their world.
	Collect,

	// The current server countdown has progressed.
	Countdown,
}

@Serializable
@SerialName("ReceivedItems")
data class ReceivedItemsPacket(
	val items: List<NetworkItem>,
	val index: Int,
) : IncomingPacket

@Serializable
@SerialName("LocationInfo")
data class LocationInfoPacket(
	val locations: List<NetworkItem>,
) : IncomingPacket

@Serializable
@SerialName("RoomUpdate")
data class RoomUpdatePacket(
	val password: Boolean? = null,
	val games: List<String>? = null,
	val tags: List<String>? = null,
	val version: Version? = null,
	val generatorVersion: Version? = null,
	val permissions: Map<String, Int>? = null,
	val hintCost: Int? = null,
	val locationCheckPoints: Int? = null,
	val datapackageChecksums: Map<GameName, String>? = null,
	val seedName: String? = null,
	val time: Double? = null,
	val team: TeamNumber? = null,
	val slot: SlotNumber? = null,
	val players: List<NetworkPlayer>? = null,
	val missingLocations: List<LocationId>? = null,
	val checkedLocations: List<LocationId> = emptyList(), // partial update
	val slotData: Map<SlotNumber, JsonElement>? = null,
	val slotInfo: Map<String, NetworkSlot>? = null,
	val hintPoints: Int? = null,
) : IncomingPacket

@Serializable
@SerialName("DataPackage")
data class DataPackagePacket(
	val data: Data,
) : IncomingPacket {
	val games
		get() = data.games

	@Serializable
	data class Data(
		val games: Map<GameName, Game>,
	)

	@Serializable
	data class Game(
		val locationNameToId: Map<String, LocationId> = mapOf(),
		val itemNameToId: Map<String, ItemId> = mapOf(),
	)
}

@Serializable
@SerialName("Bounced")
data class BouncedPacket(
	val teams: List<TeamNumber>? = null,
	val games: List<String>? = null,
	val slots: List<Int>? = null,
	val tags: List<String>? = null,
	val operator: String? = null,
	val data: JsonObject? = null,
) : IncomingPacket

@Serializable
@SerialName("Retrieved")
data class RetrievedPacket(
	val keys: Map<String, JsonElement> = mapOf(),
) : IncomingPacket

@Serializable
@SerialName("SetReply")
class SetReplyPacket(
	val key: String,
	val value: JsonElement,
	val originalValue: JsonElement? = null,
	val slot: Int,
) : IncomingPacket
