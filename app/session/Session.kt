package app.session

import app.archipelago.*
import app.helpers.invert
import godot.annotation.Script
import godot.api.Node
import godot.api.Resource
import godot.common.extensions.convertToTitleCase
import godot.core.signal0
import godot.core.signal1
import godot.global.GD
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.decodeFromJsonElement
import kotlin.random.Random
import kotlin.random.nextUInt

@Serializable
data class SessionInput(
    val serverUrl: String,
    val gameName: String,
    val slotName: String,
)

enum class SessionConnectionStatus {
    Offline,
    Connecting,
    Online,
}

@Script
class Session(val input: SessionInput) : Node() {
    val stateChanged by signal0()

    var localTeamId = -1
    var localSlotId = -1

    val gameDataMap = mutableMapOf<String, GameData>()
    val gameData
        get() = gameDataMap[input.gameName] ?: GameData.empty

    val items = mutableMapOf<Int, Item>()
    val locations = mutableMapOf<Int, Location>()
    val messages = mutableListOf<Message>()
    val playerSlots = mutableMapOf<Int, PlayerSlot>()

    val connectionStatusChanged by signal1<SessionConnectionStatus>()
    var connectionStatus = SessionConnectionStatus.Offline
        set(value) {
            field = value
            connectionStatusChanged.emit(value)
        }

    val client =
        Client(
            input.serverUrl,
            onConnected = {
                connectionStatus = SessionConnectionStatus.Online
            },
            onDisconnected = {
                connectionStatus = SessionConnectionStatus.Offline
                items.clear()
                locations.clear()
                playerSlots.clear()
                stateChanged.emit()
            },
            onReceivedCommand = ::handleCommand,
        )

    override fun _ready() {
        addChild(client)
    }

    fun sendMessage(text: String) {
        client.send(OutgoingCommand.Say(text))
    }

    fun connect() {
        if (connectionStatus == SessionConnectionStatus.Offline) {
            client.connect()
            connectionStatus = SessionConnectionStatus.Connecting
        }
    }

    private fun setLocationChecked(id: Int, checked: Boolean) {
        locations.getOrPut(id) { Location(id) }.also { it.checked = checked }
    }

    private fun incrementItemCount(id: Int) {
        items.getOrPut(id) { Item(id) }.apply { count += 1 }
    }

    private fun handleCommand(command: IncomingCommand) {
        if (command !is IncomingCommand.DataPackage) {
            GD.print("[${input.slotName}] $command\n")
        }

        when (command) {
            is IncomingCommand.RoomInfo -> {
                client.send(
                    OutgoingCommand.Connect(
                        game = input.gameName,
                        name = input.slotName,
                        itemsHandling = ItemsHandling.All,
                    ),
                    OutgoingCommand.GetDataPackage(
                        games = command.games,
                    ),
                )
            }

            is IncomingCommand.Connected -> {
                localTeamId = command.team
                localSlotId = command.slot

                for (playerData in command.players) {
                    playerSlots[playerData.slot] =
                        PlayerSlot.fromNetwork(
                            playerData,
                            command.slotInfo[playerData.slot.toString()],
                        )
                }

                for (locationId in command.missingLocations) {
                    setLocationChecked(locationId, false)
                }

                for (locationId in command.checkedLocations) {
                    setLocationChecked(locationId, true)
                }

                stateChanged.emit()

                val readHintsKey = "_read_hints_${command.team}_${command.slot}"

                client.send(
                    OutgoingCommand.Get(
                        keys =
                            listOf(
                                readHintsKey,
                                "_read_item_name_groups_${input.gameName}",
                                "_read_location_name_groups_${input.gameName}",
                            ),
                    ),
                    OutgoingCommand.SetNotify(
                        keys = listOf(readHintsKey),
                    ),
                )
            }

            is IncomingCommand.DataPackage -> {
                for ((gameName, incomingGameData) in command.games) {
                    val gameData = gameDataMap.getOrPut(gameName) { GameData() }

                    gameData.locationNamesById.putAll(
                        incomingGameData.locationNameToId.invert(),
                    )
                    gameData.itemNamesById.putAll(
                        incomingGameData.itemNameToId.invert(),
                    )
                }

                stateChanged.emit()
            }

            is IncomingCommand.ReceivedItems -> {
                for (item in command.items) {
                    incrementItemCount(item.itemId)
                }
                stateChanged.emit()
            }

            is IncomingCommand.PrintJSON -> {
                messages.add(Message(command))
                stateChanged.emit()
            }

            is IncomingCommand.RoomUpdate -> {
                GD.print("$command\n")
                for (locationId in command.checkedLocations) {
                    setLocationChecked(locationId, true)
                }
                stateChanged.emit()
            }

            is IncomingCommand.Retrieved -> {
                val hintsKey = "_read_hints_${localTeamId}_${localSlotId}"

                val hintArrayElement =
                    command.keys[hintsKey]
                        ?: return GD.pushWarning(
                            "hints not found at key $hintsKey; all keys: ${command.keys.keys}",
                        )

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

                val hints = Json {
                    ignoreUnknownKeys = true
                    namingStrategy = JsonNamingStrategy.SnakeCase
                }
                    .decodeFromJsonElement<List<Hint>>(hintArrayElement)

                for (hint in hints) {
                    GD.print(hint)
                }
            }

            is IncomingCommand.InvalidPacket -> {
                GD.printErr("Invalid packet: ${command.text}")
            }

            else -> {}
        }
    }

    class GameData {
        companion object {
            val empty = GameData()
        }

        val locationNamesById = mutableMapOf<Int, String>()
        val itemNamesById = mutableMapOf<Int, String>()
    }

    inner class Item(val id: Int) {
        val displayName
            get() = gameData.itemNamesById[id] ?: "Unknown item ID $id"

        var count = 0
    }

    @Script("SessionLocation")
    inner class Location(val id: Int) : Resource() {
        val displayName
            get() = gameData.locationNamesById[id] ?: "Unknown location ID $id"

        var checked = false
    }

    data class PlayerSlot(
        val slotId: Int,
        val name: String,
        val alias: String,
        val team: Int,
        val game: String?,
    ) {
        val gameDisplayName
            get(): String {
                if (game == null) return "Unknown Game"
                if (!game.startsWith("Manual", ignoreCase = true)) return game

                val parts = game.split('_').drop(1)
                val name = parts.dropLast(1).joinToString(" ").convertToTitleCase()
                val creator = parts.lastOrNull()
                return "$name (by $creator)"
            }

        companion object {
            fun fromNetwork(
                networkPlayer: IncomingCommand.NetworkPlayer,
                networkSlot: IncomingCommand.NetworkSlot?,
            ) =
                PlayerSlot(
                    slotId = networkPlayer.slot,
                    name = networkPlayer.name,
                    alias = networkPlayer.alias,
                    team = networkPlayer.team,
                    game = networkSlot?.game,
                )
        }
    }

    inner class Message(val source: IncomingCommand.PrintJSON) {
        val id = Random.nextUInt()

        val sender
            get(): String? =
                when (source.type) {
                    IncomingCommand.PrintJSONType.Chat -> {
                        val playerSlotId = source.slot ?: return "Unknown Player"

                        val playerSlot = playerSlots[playerSlotId] ?: return "Player $playerSlotId"

                        listOfNotNull(playerSlot.name, playerSlot.gameDisplayName)
                            .joinToString(" · ")
                    }

                    else -> null
                }

        fun getBody(): String =
            source.data.joinToString("") { part ->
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
                            part.player
                                ?: return@joinToString "Item ${part.text} (Unknown Player ID)"

                        val playerSlot =
                            playerSlots[playerId]
                                ?: return@joinToString "Item ${part.text} (Unknown Player)"

                        val gameDataForPlayer =
                            gameDataMap[playerSlot.game]
                                ?: return@joinToString "Item ${part.text} (Game data not found)"

                        gameDataForPlayer.itemNamesById[itemId]
                            ?: "Item ${part.text} (Unknown name)"
                    }

                    JSONMessagePart.Type.LocationId -> {
                        val locationId =
                            part.text.toIntOrNull()
                                ?: return@joinToString "Location ${part.text} (Malformed ID)"

                        val playerId =
                            part.player
                                ?: return@joinToString "Location ${part.text} (Unknown Player ID)"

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
    }
}
