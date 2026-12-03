package app

import app.helpers.invert
import app.helpers.lazyNode
import app.helpers.mapToChildren
import godot.annotation.Script
import godot.api.Control
import godot.api.Label
import godot.api.TextServer
import godot.coroutines.launch
import godot.global.GD
import kotlinx.coroutines.CancellationException

private const val SERVER_URL = "ws://localhost:38281"


@Script
class SessionPanel : Control() {
    var gameName: String? = null

    var gameDataMap = mutableMapOf<String, GameData>()

    var receivedItemIds = mutableSetOf<Int>()
    var missingLocationIds = mutableSetOf<Int>()

    val gameData: GameData?
        get() = if (gameName != null) gameDataMap[gameName] else null

    val receivedItemNames
        get() = mapNames(receivedItemIds, gameData?.itemNamesById.orEmpty()) {
            "Unknown item (ID: $it)"
        }

    val missingLocationNames
        get() = mapNames(missingLocationIds, gameData?.locationNamesById.orEmpty()) {
            "Unknown item (ID: $it)"
        }

    val missingLocationsNode by lazyNode<Control>("%MissingLocations")
    val receivedItemsNode by lazyNode<Control>("%ReceivedItems")

    class GameData {
        val locationNamesById = mutableMapOf<Int, String>()
        val itemNamesById = mutableMapOf<Int, String>()
    }

    override fun _ready() {
        launch {
            while (true) {
                try {
                    connect(SERVER_URL) { handleCommand() }
                } catch (ex: Exception) {
                    if (ex is CancellationException) {
                        break
                    } else {
                        GD.printErr("Socket error: $ex")
                    }
                }
            }
        }
    }


    fun render() {
        missingLocationsNode.mapToChildren(missingLocationNames) { name ->
            Label().apply {
                text = name
                autowrapMode = TextServer.AutowrapMode.WORD_SMART
            }
        }

        receivedItemsNode.mapToChildren(receivedItemNames) { name ->
            Label().apply {
                text = name
                autowrapMode = TextServer.AutowrapMode.WORD_SMART
            }
        }
    }

    suspend fun IncomingCommandContext.handleCommand() {
        when (command) {
            is IncomingCommand.RoomInfo -> {
                reply(
                    OutgoingCommand.Connect(
                        name = "MapleFalsus",
                        game = "Manual_InFalsus_MapleLeaf",
                        tags = listOf(Tag.Tracker, Tag.TextOnly),
                        itemsHandling = ItemsHandling.All,
                    ),
                    OutgoingCommand.GetDataPackage(
                        games = command.games,
                    ),
                )
            }

            is IncomingCommand.Connected -> {
                val slotInfo = command.slotInfo[command.slot.toString()]
                    ?: error("Player slot info is missing")

                GD.print("Connected as ${slotInfo.name}\n")

                gameName = slotInfo.game
                missingLocationIds = command.missingLocations.toMutableSet()
                render()
            }

            is IncomingCommand.DataPackage -> {
                for ((gameName, incomingGameData) in command.games) {
                    val gameData = gameDataMap.getOrPut(gameName) { GameData() }

                    gameData.locationNamesById.putAll(
                        incomingGameData.locationNameToId.invert()
                    )
                    gameData.itemNamesById.putAll(
                        incomingGameData.itemNameToId.invert()
                    )
                }
                render()
            }

            is IncomingCommand.ReceivedItems -> {
                command.items.mapTo(receivedItemIds) { it.itemId }
                render()
            }

            is IncomingCommand.InvalidPacket -> {
                GD.printErr("Invalid packet: ${command.text}")
            }

            is IncomingCommand.PrintJSON -> {
                // TODO
            }

            else -> {
                GD.print("Unhandled command: $command\n")
            }
        }
    }

}


private fun mapNames(
    ids: Iterable<Int>,
    names: Map<Int, String>,
    fallback: (Int) -> String,
): List<String> =
    ids.map { id -> names[id] ?: fallback(id) }
