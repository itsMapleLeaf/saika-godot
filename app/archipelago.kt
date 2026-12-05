package app

import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.JsonConvertException
import io.ktor.serialization.WebsocketDeserializeException
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import java.util.Dictionary
import kotlin.uuid.Uuid


@Serializable
sealed class IncomingCommand {

    @Serializable
    @SerialName("RoomInfo")
    data class RoomInfo(
        val password: Boolean,
        val games: List<String>,
        val tags: List<String>,
        val version: Version,
        val generatorVersion: Version,
        val permissions: Map<String, Int>,
        val hintCost: Int,
        val locationCheckPoints: Int,
        val datapackageChecksums: Map<String, String>,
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
        val team: Int,
        val slot: Int,
        val players: List<NetworkPlayer>,
        val missingLocations: List<Int>,
        val checkedLocations: List<Int>,
        val slotData: Map<String, JsonElement> = mapOf(),
        val slotInfo: Map<String, NetworkSlot>,
        val hintPoints: Int,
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
        val type: Type? = null,
        val receiving: Int? = null,
        val item: NetworkItem? = null,
        val found: Boolean? = null,
        val team: Int? = null,
        val slot: Int? = null,
        val message: String? = null,
        val tags: List<Tag>? = null,
        val countdown: Int? = null,
    ) : IncomingCommand() {
        enum class Type {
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
        val datapackageChecksums: Map<String, String>? = null,
        val seedName: String? = null,
        val time: Double? = null,
        val team: Int? = null,
        val slot: Int? = null,
        val players: List<NetworkPlayer>? = null,
        val missingLocations: List<Int>? = null,
        val checkedLocations: List<Int> = emptyList(), // partial update
        val slotData: Map<String, JsonElement>? = null,
        val slotInfo: Map<String, NetworkSlot>? = null,
        val hintPoints: Int? = null,
    ) : IncomingCommand()


    @Serializable
    @SerialName("DataPackage")
    data class DataPackage(
        val data: Data,
    ) : IncomingCommand() {
        val games get() = data.games

        @Serializable
        data class Data(
            val games: Map<String, Game>,
        )

        @Serializable
        data class Game(
            val locationNameToId: Map<String, Int> = mapOf(),
            val itemNameToId: Map<String, Int> = mapOf(),
        )
    }


    @Serializable
    @SerialName("Bounced")
    data class Bounced(
        val teams: List<Int>? = null,
        val games: List<String>? = null,
        val slots: List<Int>? = null,
        val tags: List<String>? = null,
        val operator: String? = null,
        val data: JsonObject? = null,
    ) : IncomingCommand()


    @Serializable
    @SerialName("Retrieved")
    data class Retrieved(
        val keys: Map<String, JsonElement>? = null,
    ) : IncomingCommand()


    @Serializable
    @SerialName("SetReply")
    class SetReply(
        val key: String,
        val value: JsonElement,
        val originalValue: JsonElement? = null,
        val slot: Int,
    ) : IncomingCommand()
}


@Serializable
@Suppress("CanSealedSubClassBeObject")
sealed class OutgoingCommand {

    @Serializable
    @SerialName("Connect")
    data class Connect(
        val name: String,
        val game: String,
        val password: String? = null,
        val version: Version = Version(0, 5, 0),
        val uuid: String = Uuid.random().toString(),
        val itemsHandling: ItemsHandling = ItemsHandling.None,
        val tags: List<Tag> = listOf(),
        val slotData: Boolean = false,
    ) : OutgoingCommand()

    @Serializable
    @SerialName("ConnectUpdate")
    class ConnectUpdate : OutgoingCommand()

    @Serializable
    @SerialName("Sync")
    class Sync : OutgoingCommand()

    @Serializable
    @SerialName("LocationChecks")
    class LocationChecks : OutgoingCommand()

    @Serializable
    @SerialName("LocationScouts")
    class LocationScouts : OutgoingCommand()

    @Serializable
    @SerialName("CreateHints")
    class CreateHints : OutgoingCommand()

    @Serializable
    @SerialName("UpdateHint")
    class UpdateHint : OutgoingCommand()

    @Serializable
    @SerialName("StatusUpdate")
    class StatusUpdate : OutgoingCommand()

    @Serializable
    @SerialName("Say")
    class Say : OutgoingCommand()

    @Serializable
    @SerialName("GetDataPackage")
    data class GetDataPackage(val games: List<String>) : OutgoingCommand()

    @Serializable
    @SerialName("Bounce")
    class Bounce : OutgoingCommand()

    @Serializable
    @SerialName("Get")
    class Get : OutgoingCommand()

    @Serializable
    @SerialName("Set")
    class Set : OutgoingCommand()

    @Serializable
    @SerialName("SetNotify")
    class SetNotify : OutgoingCommand()

}


@Serializable
data class Version(
    val major: Int,
    val minor: Int,
    val build: Int,
) {
    // declared here so the AP server can correctly parse this as a `Version` object
    val `class` = "Version"
}


@Serializable(ItemsHandling.Serializer::class)
enum class ItemsHandling(
    val fromOtherWorlds: Boolean,
    val fromOwnWorld: Boolean,
    val startingInventory: Boolean,
) {
    None(false, false, false),
    FromOtherWorlds(true, false, false),
    FromOwnWorld(true, true, false),
    StartingInventory(true, false, true),
    All(true, true, true),
    ;

    val bits: Int
        get() {
            var result = 0
            if (fromOtherWorlds) result = result or 0b001
            if (fromOwnWorld) result = result or 0b010
            if (startingInventory) result = result or 0b100
            return result
        }


    companion object {
        fun fromBits(bits: Int): ItemsHandling {
            return entries.find { it.bits == bits }
                ?: error("Invalid ItemsHandling bits: 0b${bits.toString(2)}")
        }
    }


    object Serializer : KSerializer<ItemsHandling> {
        override val descriptor = PrimitiveSerialDescriptor(
            "archipelago.ItemsHandling",
            PrimitiveKind.INT,
        )

        override fun serialize(encoder: Encoder, value: ItemsHandling) {
            encoder.encodeInt(value.bits)
        }

        override fun deserialize(decoder: Decoder): ItemsHandling {
            return ItemsHandling.fromBits(decoder.decodeInt())
        }
    }
}


@Serializable
@JvmInline
value class Tag(val string: String) {
    companion object {
        // Signifies that this client is a reference client, its usefulness is mostly in debugging to compare client behaviours more easily.
        val AP = Tag("AP")

        // Client participates in the DeathLink mechanic, therefore will send and receive DeathLink bounce packets.
        val DeathLink = Tag("DeathLink")

        // Indicates the client is a hint game, made to send hints instead of locations. Special join/leave message, game is optional.
        val HintGame = Tag("HintGame")

        // Indicates the client is a tracker, made to track instead of sending locations. Special join/leave message, game is optional.
        val Tracker = Tag("Tracker")

        // Indicates the client is a basic client, made to chat instead of sending locations. Special join/leave message, game is optional.
        val TextOnly = Tag("TextOnly")

        // Indicates the client does not want to receive text messages, improving performance if not needed.
        val NoText = Tag("NoText")
    }
}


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
    val game: String,
    val type: SlotType,
    val groupMembers: List<Int>,
)


@Serializable
data class NetworkItem(
    @SerialName("item") val itemId: Int,
    val location: Int,
    val player: Int,
    val flags: Int,
)


@Serializable
@JvmInline
value class SlotType(val id: Int) {
    companion object {
        val Spectator = SlotType(0)
        val Player = SlotType(1)
        val Group = SlotType(2)
    }
}


@Serializable
data class JSONMessagePart(
    val type: Type? = null,
    val text: String? = null,
    val color: Color? = null,
    val flags: Int? = null,
    val player: Int? = null,
    val hintStatus: Int? = null,
) {
    @Serializable
    enum class Type {
        @SerialName("text")
        Text,

        @SerialName("player_id")
        PlayerId,

        @SerialName("player_name")
        PlayerName,

        @SerialName("item_id")
        ItemId,

        @SerialName("item_name")
        ItemName,

        @SerialName("location_id")
        LocationId,

        @SerialName("location_name")
        LocationName,

        @SerialName("entrance_name")
        EntranceName,

        @SerialName("hint_status")
        HintStatus,

        @SerialName("color")
        Color,
    }

    @Serializable
    enum class Color {
        @SerialName("bold")
        Bold,

        @SerialName("underline")
        Underline,

        @SerialName("black")
        Black,

        @SerialName("red")
        Red,

        @SerialName("green")
        Green,

        @SerialName("yellow")
        Yellow,

        @SerialName("blue")
        Blue,

        @SerialName("magenta")
        Magenta,

        @SerialName("cyan")
        Cyan,

        @SerialName("white")
        White,

        @SerialName("black_bg")
        BlackBg,

        @SerialName("red_bg")
        RedBg,

        @SerialName("green_bg")
        GreenBg,

        @SerialName("yellow_bg")
        YellowBg,

        @SerialName("blue_bg")
        BlueBg,

        @SerialName("magenta_bg")
        MagentaBg,

        @SerialName("cyan_bg")
        CyanBg,

        @SerialName("white_bg")
        WhiteBg,
    }
}


private val socketJson = Json {
    namingStrategy = JsonNamingStrategy.SnakeCase
    ignoreUnknownKeys = true
    classDiscriminator = "cmd"
    encodeDefaults = true

    @OptIn(ExperimentalSerializationApi::class)
    classDiscriminatorMode = ClassDiscriminatorMode.POLYMORPHIC
}


suspend fun startArchipelagoServerConnection(
    serverUrl: String,
    handleCommand: suspend IncomingCommandContext.() -> Unit,
) {
    HttpClient(CIO) {
        install(WebSockets.Plugin) {
            pingIntervalMillis = 10_000
            contentConverter = KotlinxWebsocketSerializationConverter(socketJson)

            extensions {
                install(WebSocketDeflateExtension.Companion)
            }
        }

        install(HttpTimeout) {
            connectTimeoutMillis = 1_000
            requestTimeoutMillis = 1_000
        }
    }.use { client ->
        client.webSocket(serverUrl) {
            while (true) {
                try {
                    val commands = receiveDeserialized<List<IncomingCommand>>()
                    for (command in commands) {
                        handleCommand(IncomingCommandContext(command, this))
                    }
                } catch (ex: WebsocketDeserializeException) {
                    GD.printErr(ex)
                } catch (ex: SerializationException) {
                    GD.printErr(ex)
                }
            }
        }
    }
}


class IncomingCommandContext(
    val command: IncomingCommand,
    private val socket: DefaultClientWebSocketSession
) {
    suspend fun reply(vararg commands: OutgoingCommand) {
        socket.sendSerialized<List<OutgoingCommand>>(commands.toList())
    }
}
