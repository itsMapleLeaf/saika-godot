package app.archipelago

import app.helpers.invert
import godot.annotation.Script
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.decodeFromJsonElement

@Script
class Client(
    val serverUrl: String,
    val slotName: String,
    val gameName: String,
    val onConnectionStatusChanged: (status: ConnectionStatus) -> Unit,
    val onCommand: (command: IncomingCommand, client: Client) -> Unit,
) {
    var games = emptyList<String>()
    var dataPackageChecksums = emptyMap<String, String>()
    var locationCheckPoints = -1
    var hintCost = -1
    var seedName: String? = null
    var permissions = emptyMap<String, Int>()

    var team = -1
    var slot = -1
    val missingLocations = mutableSetOf<Int>()
    val checkedLocations = mutableSetOf<Int>()
    var hintPoints = -1
    var players = emptyList<IncomingCommand.NetworkPlayer>()
    var slotInfo = emptyMap<Int, IncomingCommand.NetworkSlot>()

    val receivedItems = mutableListOf<IncomingCommand.NetworkItem>()
    val messages = mutableListOf<IncomingCommand.PrintJSON>()
    val hints = mutableListOf<Hint>()

    val dataPackages = mutableMapOf<String, GameDataPackage>()

    var connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected
        set(value) {
            field = value
            onConnectionStatusChanged(value)
        }

    private var socket: DefaultClientWebSocketSession? = null

    private val socketJson = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        ignoreUnknownKeys = true
        classDiscriminator = "cmd"
        encodeDefaults = true

        @OptIn(ExperimentalSerializationApi::class)
        classDiscriminatorMode = ClassDiscriminatorMode.POLYMORPHIC
    }

    suspend fun connect() {
        val client =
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
            }

        client.use {
            connectionStatus = ConnectionStatus.Connecting

            try {
                client.webSocket(serverUrl) {
                    try {
                        this@Client.socket = this
                        receiveCommands(this)
                    } finally {
                        this@Client.socket = null
                    }
                }
            } catch (_: CancellationException) {
                GD.print("Cancelled")
                return
            } catch (ex: Exception) {
                GD.printErr("Failed to connect: $ex")
                return
            } finally {
                connectionStatus = ConnectionStatus.Disconnected
            }
        }
    }

    suspend fun disconnect() {
        socket?.close()
    }

    suspend fun send(vararg commands: OutgoingCommand) {
        val socket = requireNotNull(this.socket) { "Not connected" }
        socket.sendSerialized(commands.toList())
    }

    fun getLocationName(locationId: Int, gameName: String = this.gameName) =
        dataPackages[gameName]?.locationNamesById?.get(locationId) ?: "Location $locationId"

    fun getLocationName(locationId: Int, playerSlot: Int): String {
        val defaultName = "Location $locationId"
        val playerSlotInfo = slotInfo[playerSlot] ?: return defaultName
        return dataPackages[playerSlotInfo.game]?.locationNamesById[locationId] ?: defaultName
    }

    fun getItemName(itemId: Int, gameName: String = this.gameName) =
        dataPackages[gameName]?.itemNamesById?.get(itemId) ?: "Item $itemId"

    fun getItemName(itemId: Int, playerSlot: Int): String {
        val defaultName = "Item $itemId"
        val playerSlotInfo = slotInfo[playerSlot] ?: return defaultName
        return dataPackages[playerSlotInfo.game]?.itemNamesById[itemId] ?: defaultName
    }

    fun getSlotPlayerName(slot: Int): String {
        return slotInfo[slot]?.name ?: "Player $slot"
    }

    fun getSlotGameName(slot: Int): String {
        return slotInfo[slot]?.game ?: "Game for Player $slot"
    }

    suspend fun say(messageText: String) {
        send(OutgoingCommand.Say(messageText))
    }

    suspend fun checkLocation(vararg locationIds: Int) {
        send(OutgoingCommand.LocationChecks(locationIds.toList()))
    }

    fun formatMessage(message: IncomingCommand.PrintJSON): String =
        message.data.joinToString("") { part ->
            when (part.type) {
                JSONMessagePart.Type.Color -> {
                    formatColorPartAsBBCode(part)
                }

                JSONMessagePart.Type.PlayerId -> {
                    part.text.toIntOrNull()?.let {
                        getSlotPlayerName(it)
                    } ?: "Player ${part.text}"
                }

                JSONMessagePart.Type.ItemId -> {
                    part.text.toIntOrNull()?.let {
                        getItemName(it, part.player ?: return@let null)
                    } ?: "Item ${part.text}"
                }

                JSONMessagePart.Type.LocationId -> {
                    part.text.toIntOrNull()?.let {
                        getLocationName(it, part.player ?: return@let null)
                    } ?: "Location ${part.text}"
                }

                JSONMessagePart.Type.HintStatus -> {
                    part.text // TODO: assign a color for hint status
                }

                else -> part.text
            }
        }

    fun formatColorPartAsBBCode(part: JSONMessagePart) =
        when (part.color) {
            null -> part.text
            JSONMessagePart.Color.Bold -> "[b]${part.text}[/b]"
            JSONMessagePart.Color.Underline -> "[u]${part.text}[/u]"
            else -> formatActualColorPartAsBBCode(part, part.color)
        }

    fun formatActualColorPartAsBBCode(part: JSONMessagePart, color: JSONMessagePart.Color) =
        when (val bg = color.fromBackgroundColor) {
            null -> "[color=${color}]${part.text}[/color]"
            else -> "[bgcolor=$bg]${part.text}[/bgcolor]"
        }

    private suspend fun receiveCommands(socket: DefaultClientWebSocketSession) {
        while (true) {
            val commands =
                try {
                    socket.receiveDeserialized<List<IncomingCommand>>()
                } catch (ex: SerializationException) {
                    GD.printErr("Failed to deserialize commands: $ex")
                    continue
                } catch (ex: WebsocketDeserializeException) {
                    GD.printErr("Failed to deserialize commands: $ex")
                    continue
                } catch (_: ClosedReceiveChannelException) {
                    GD.printErr("Connection lost")
                    break
                } catch (_: CancellationException) {
                    GD.print("Cancelled")
                    break
                }

            for (command in commands) {
                if (command !is IncomingCommand.DataPackage) {
                    GD.print("[${slotName}] $command\n")
                }

                try {
                    handleCommand(command)
                    onCommand(command, this)
                } catch (_: CancellationException) {
                    GD.print("Cancelled")
                    break
                } catch (ex: Exception) {
                    GD.printErr("Error while handling command: $ex")
                    GD.printErr("Command: $command")
                }
            }
        }
    }

    private suspend fun handleCommand(command: IncomingCommand) {
        when (command) {
            is IncomingCommand.RoomInfo -> {
                games = command.games
                dataPackageChecksums = command.datapackageChecksums
                locationCheckPoints = command.locationCheckPoints
                hintCost = command.hintCost
                seedName = command.seedName
                permissions = command.permissions

                send(
                    OutgoingCommand.Connect(
                        game = gameName,
                        name = slotName,
                        itemsHandling = ItemsHandling.All,
                        uuid = getArchipelagoCachedPlayerId(),
                    ),
                )
            }

            is IncomingCommand.Connected -> {
                connectionStatus = ConnectionStatus.Connected

                team = command.team
                slot = command.slot
                missingLocations.addAll(command.missingLocations)
                checkedLocations.addAll(command.checkedLocations)
                hintPoints = command.hintPoints
                players = command.players
                slotInfo = command.slotInfo.mapKeys { (id, _) -> id.toInt() }

                val readHintsKey = "_read_hints_${command.team}_${command.slot}"

                val keys =
                    listOf(
                        readHintsKey,
                        "_read_item_name_groups_${gameName}",
                        "_read_location_name_groups_${gameName}",
                    )

                send(
                    OutgoingCommand.Get(keys),
                    OutgoingCommand.SetNotify(listOf(readHintsKey)),
                    OutgoingCommand.GetDataPackage(games),
                )
            }

            is IncomingCommand.ConnectionRefused -> {
                // TODO: we need some sort of disconnected state,
                // but that doesn't make sense at the moment
            }

            is IncomingCommand.DataPackage -> {
                for ((gameName, incomingGameData) in command.games) {
                    with(dataPackages.getOrPut(gameName) { GameDataPackage() }) {
                        itemNamesById.putAll(
                            incomingGameData.itemNameToId.invert(),
                        )
                        locationNamesById.putAll(
                            incomingGameData.locationNameToId.invert(),
                        )
                    }
                }
            }

            is IncomingCommand.ReceivedItems -> {
                receivedItems.addAll(command.items)
            }

            is IncomingCommand.PrintJSON -> {
                messages.add(command)
            }

            is IncomingCommand.RoomUpdate -> {
                val checkedLocationSet = command.checkedLocations.toSet()
                missingLocations.removeAll(checkedLocationSet)
                checkedLocations.addAll(checkedLocationSet)
            }

            is IncomingCommand.Retrieved -> {
                val hintsKey = "_read_hints_${team}_${slot}"
                GD.print(hintsKey)

                val hintArrayElement =
                    command.keys[hintsKey]
                        ?: return GD.pushWarning(
                            "hints not found at key $hintsKey; all keys: ${command.keys.keys}",
                        )

                val receivedHints = socketJson.decodeFromJsonElement<List<Hint>>(hintArrayElement)
                hints.addAll(receivedHints)
            }

            is IncomingCommand.InvalidPacket -> {
                GD.printErr("Invalid packet: ${command.text}")
            }

            else -> {}
        }
    }
}

enum class ConnectionStatus {
    Disconnected,
    Connecting,
    Connected,
}

@Serializable
data class Hint(
    val receivingPlayer: Int,
    val item: Int,
    val itemFlags: Int,
    val findingPlayer: Int,
    val location: Int,
    val entrance: String,
    val status: HintStatus,
    val found: Boolean,
)

data class GameDataPackage(
    val itemNamesById: MutableMap<Int, String> = mutableMapOf(),
    val locationNamesById: MutableMap<Int, String> = mutableMapOf(),
)

/*

val IncomingCommand.PrintJSON.sender
    get(): String? =
        when (type) {
            IncomingCommand.PrintJSONType.Chat -> {
                val playerSlotId = slot ?: return "Unknown Player"

                val playerSlot = playerSlots[playerSlotId] ?: return "Player $playerSlotId"

                listOfNotNull(playerSlot.name, playerSlot.gameDisplayName).joinToString(" · ")
            }

            else -> null
        }


*/
