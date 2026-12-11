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
        dataPackages[gameName]?.locationNamesById?.get(locationId)

    fun getItemName(itemId: Int, gameName: String = this.gameName) =
        dataPackages[gameName]?.itemNamesById?.get(itemId)

    fun getSlotPlayerName(slot: Int): String? {
        return slotInfo[slot]?.name
    }

    fun getSlotGameName(slot: Int): String? {
        return slotInfo[slot]?.game
    }

    suspend fun say(messageText: String) {
        send(OutgoingCommand.Say(messageText))
    }

    suspend fun checkLocation(vararg locationIds: Int) {
        send(OutgoingCommand.LocationChecks(locationIds.toList()))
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
    val status: Int,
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

fun IncomingCommand.PrintJSON.getBody(): String =
    data.joinToString("") { part ->
        when (part.type) {
            JSONMessagePart.Type.Color -> {
                formatColorPart(part)
            }

            JSONMessagePart.Type.PlayerId -> {
                val playerId =
                    part.text.toIntOrNull() ?: "Player ${part.text} (Malformed player ID)"

                playerSlots[playerId]?.name ?: "Player ${part.text} (Unknown Player ID)"
            }

            JSONMessagePart.Type.ItemId -> {
                val itemId =
                    part.text.toIntOrNull()
                        ?: return@joinToString "Item ${part.text} (Malformed ID)"

                val playerId =
                    part.player ?: return@joinToString "Item ${part.text} (Unknown Player ID)"

                val playerSlot =
                    playerSlots[playerId]
                        ?: return@joinToString "Item ${part.text} (Unknown Player)"

                val gameDataForPlayer =
                    gameDataMap[playerSlot.game]
                        ?: return@joinToString "Item ${part.text} (Game data not found)"

                gameDataForPlayer.itemNamesById[itemId] ?: "Item ${part.text} (Unknown name)"
            }

            JSONMessagePart.Type.LocationId -> {
                val locationId =
                    part.text.toIntOrNull()
                        ?: return@joinToString "Location ${part.text} (Malformed ID)"

                val playerId =
                    part.player ?: return@joinToString "Location ${part.text} (Unknown Player ID)"

                val playerSlot =
                    playerSlots[playerId]
                        ?: return@joinToString "Location ${part.text} (Unknown Player)"

                val gameDataForPlayer =
                    gameDataMap[playerSlot.game]
                        ?: return@joinToString "Location ${part.text} (Game data not found)"

                gameDataForPlayer.locationNamesById[locationId]
                    ?: "Location ${part.text} (Unknown name)"
            }

            JSONMessagePart.Type.HintStatus -> {
                part.hintStatus?.displayName
                part.text // TODO: assign a color for hint status
            }

            else -> part.text
        }
    }

private fun formatColorPart(part: JSONMessagePart) =
    when (part.color) {
        null -> part.text
        JSONMessagePart.Color.Bold -> "[b]${part.text}[/b]"
        JSONMessagePart.Color.Underline -> "[u]${part.text}[/u]"
        else -> formatActualColorPart(part, part.color)
    }

private fun formatActualColorPart(part: JSONMessagePart, color: JSONMessagePart.Color) =
    when (val bg = color.fromBackgroundColor) {
        null -> "[color=${color}]${part.text}[/color]"
        else -> "[bgcolor=$bg]${part.text}[/bgcolor]"
    }
*/
