package app.session

import app.*
import app.helpers.invert
import godot.annotation.Script
import godot.api.Node
import godot.core.signal0
import godot.coroutines.launch
import godot.global.GD
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable

const val SERVER_URL = "ws://localhost:38281"


@Serializable
data class SessionInput(
    val serverUrl: String,
    val gameName: String,
    val slotName: String,
)


@Script
class Session(val input: SessionInput) : Node() {
    val changed by signal0()

    val gameDataMap = mutableMapOf<String, GameData>()
    val gameData get() = gameDataMap[input.gameName] ?: GameData.empty

    val items = mutableMapOf<Int, Item>()
    val locations = mutableMapOf<Int, Location>()

    class GameData {
        val locationNamesById = mutableMapOf<Int, String>()
        val itemNamesById = mutableMapOf<Int, String>()

        companion object {
            val empty = GameData()
        }
    }

    inner class Item(val id: Int) {
        val name get() = gameData.itemNamesById[id] ?: "Unknown item ID $id"
        var count = 0
    }

    inner class Location(val id: Int) {
        val name get() = gameData.locationNamesById[id] ?: "Unknown location ID $id"
        var checked = false
    }

    override fun _ready() {
        launch {
            startServerConnection()
        }
    }

    private fun setLocationChecked(id: Int, checked: Boolean) {
        locations
            .getOrPut(id) { Location(id) }
            .also { it.checked = checked }
    }

    private fun incrementItemCount(id: Int) {
        items
            .getOrPut(id) { Item(id) }
            .apply { count += 1 }
    }


    suspend fun startServerConnection() {
        try {
            startArchipelagoServerConnection(input.serverUrl) { handleCommand() }
        } catch (ex: Exception) {
            if (ex is CancellationException) {
                currentCoroutineContext().ensureActive()
            } else {
                GD.printErr("Socket error: $ex")
            }
        }
    }

    private suspend fun IncomingCommandContext.handleCommand() {
        when (command) {
            is IncomingCommand.RoomInfo -> {
                reply(
                    OutgoingCommand.Connect(
                        game = input.gameName,
                        name = input.slotName,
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


                for (locationId in command.missingLocations) {
                    setLocationChecked(locationId, false)
                }

                for (locationId in command.checkedLocations) {
                    setLocationChecked(locationId, true)
                }

                changed.emit()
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

                changed.emit()
            }

            is IncomingCommand.ReceivedItems -> {
                for (item in command.items) {
                    incrementItemCount(item.itemId)
                }
                changed.emit()
            }

            is IncomingCommand.InvalidPacket -> {
                GD.printErr("Invalid packet: ${command.text}")
            }

            is IncomingCommand.PrintJSON -> {
                GD.print("$command\n")
            }

            is IncomingCommand.RoomUpdate -> {
                GD.print("$command\n")
                for (locationId in command.checkedLocations) {
                    setLocationChecked(locationId, true)
                }
                changed.emit()
            }

            else -> {
                GD.print("Unhandled command: $command\n")
            }
        }
    }

}
