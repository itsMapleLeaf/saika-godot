package app.archipelago.v1

import app.archipelago.types.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
sealed class IncomingCommand {
	@Serializable
	@SerialName("RoomInfo")
	data class RoomInfo(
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
	) : IncomingCommand()

	@Serializable
	@SerialName("InvalidPacket")
	data class InvalidPacket(
		val type: String,
		val text: String,
	) : IncomingCommand()

	@Serializable
	@SerialName("Connected")
	data class Connected(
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
	) : IncomingCommand()

	@Serializable
	@SerialName("ConnectionRefused")
	data class ConnectionRefused(
		val errors: List<String>,
	) : IncomingCommand()

	@Serializable
	@SerialName("PrintJSON")
	data class PrintJSON(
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
	) : IncomingCommand()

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
	data class ReceivedItems(
		val items: List<NetworkItem>,
		val index: Int,
	) : IncomingCommand()

	@Serializable
	@SerialName("LocationInfo")
	data class LocationInfo(
		val locations: List<NetworkItem>,
	) : IncomingCommand()

	@Serializable
	@SerialName("RoomUpdate")
	data class RoomUpdate(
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
	) : IncomingCommand()

	@Serializable
	@SerialName("DataPackage")
	data class DataPackage(
		val data: Data,
	) : IncomingCommand() {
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
	data class Bounced(
		val teams: List<TeamNumber>? = null,
		val games: List<String>? = null,
		val slots: List<Int>? = null,
		val tags: List<String>? = null,
		val operator: String? = null,
		val data: JsonObject? = null,
	) : IncomingCommand()

	@Serializable
	@SerialName("Retrieved")
	data class Retrieved(
		val keys: Map<String, JsonElement> = mapOf(),
	) : IncomingCommand()

	@Serializable
	@SerialName("SetReply")
	class SetReply(
		val key: String,
		val value: JsonElement,
		val originalValue: JsonElement? = null,
		val slot: Int,
	) : IncomingCommand()

	@Serializable
	data class NetworkPlayer(
		val name: String,
		val alias: String,
		val slot: Int,
		val team: Int,
	)

	@Serializable
	data class NetworkSlot(
		val name: String,
		val game: GameName,
		val type: Type,
		val groupMembers: List<Int>,
	) {
		@Serializable
		@JvmInline
		value class Type(
			val id: Int,
		) {
			companion object {
				val Spectator = Type(0)
				val Player = Type(1)
				val Group = Type(2)
			}
		}
	}

	@Serializable
	data class NetworkItem(
		@SerialName("item") val itemId: ItemId,
		val location: Int,
		val player: Int,
		val flags: Int,
	)
}
