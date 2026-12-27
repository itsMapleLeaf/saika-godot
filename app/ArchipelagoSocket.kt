package app

import app.archipelago.*
import app.helpers.emit
import app.helpers.ktSignal
import app.helpers.ktSignal0
import godot.annotation.Script
import godot.api.Node
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import java.net.ConnectException
import kotlin.uuid.Uuid

private val socketJson =
	Json {
		namingStrategy = JsonNamingStrategy.SnakeCase
		ignoreUnknownKeys = true
		classDiscriminator = "cmd"
		encodeDefaults = true
	}

@Script
class ArchipelagoSocket : Node() {
	val onConnected = ktSignal0()
	val onConnectFailed = ktSignal0()
	val onClosed = ktSignal0()
	val onPacket = ktSignal<IncomingPacket>()

	private val client =
		HttpClient(CIO) {
			install(WebSockets.Plugin) {
				pingIntervalMillis = 10_000
				contentConverter = KotlinxWebsocketSerializationConverter(socketJson)

				extensions {
					install(WebSocketDeflateExtension.Companion)
				}
			}
		}

	private var isActive = false
	private var currentSocket: DefaultClientWebSocketSession? = null

	fun connect(url: String) {
		check(!isActive) { "Connection already active" }

		isActive = true

		// job is automatically canceled when node exits the tree,
		// which then closes the socket
		launch {
			val socket =
				try {
					client.webSocketSession(url)
				} catch (ex: ConnectException) {
					GD.printErr("Connection failed: $ex")
					onConnectFailed.emit()
					return@launch
				}

			currentSocket = socket
			onConnected.emit()

			while (true) {
				val packets = socket.receiveDeserialized<List<IncomingPacket>>()
				for (packet in packets) {
					onPacket.emit(packet)
				}
			}
		}.invokeOnCompletion { ex ->
			if (ex != null) {
				GD.printErr("Job completed with exception: $ex")
			}

			if (currentSocket != null) {
				currentSocket = null
				isActive = false
				onClosed.emit()
			}
		}
	}

	fun send(vararg packets: OutgoingPacket) {
		launch {
			currentSocket?.sendSerialized(packets.toList())
		}
	}
}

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
 * Update arguments from the Connect package, currently only updating tags and items_handling is
 * supported.
 */
@Serializable
@SerialName("ConnectUpdate")
data class ConnectUpdatePacket(
	/** Flags configuring which items should be sent by the server. */
	val itemsHandling: ItemsHandling,
	/** Denotes special features or capabilities that the sender is capable of. [ClientTag] */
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
 * Sent to the server to retrieve the items that are on a specified list of locations. The
 * server will respond with a [LocationInfoPacket] containing the items located
 * in the scouted locations. Fully remote clients without a patch file may use this to "place"
 * items onto their in-game locations, most commonly to display their names or item
 * classifications before/upon pickup.
 *
 * [LocationScoutsPacket] can also be used to inform the server of locations the client has seen, but
 * not checked. This creates a hint as if the player had run !hint_location on a location, but
 * without deducting hint points. This is useful in cases where an item appears in the game
 * world, such as 'ledge items' in A Link to the Past. To do this, set the [createAsHint]
 * parameter to a non-zero value.
 *
 * Note that [LocationScoutsPacket] with a non-zero [createAsHint] value will always create a
 * persistent hint (listed in the Hints tab of concerning players' TextClients), even if the
 * location was already found. If this is not desired behavior, you need to prevent sending
 * [LocationScoutsPacket] with [createAsHint] for already found locations in your client-side code.
 */
@Serializable
@SerialName("LocationScouts")
data class LocationScoutsPacket(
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

enum class ClientStatus(
	val value: Int,
) {
	Unknown(0),
	Connected(5),
	Ready(10),
	Playing(20),
	Goal(30),
}

fun Int.toClientStatusOrNull() =
	ClientStatus.entries.firstOrNull {
		it.value == this
	}
