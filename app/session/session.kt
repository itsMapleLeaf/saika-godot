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
    val receivedItemIds = mutableSetOf<Int>()
    val missingLocationIds = mutableSetOf<Int>()
    val checkedLocationIds = mutableSetOf<Int>()

    val gameData get() = gameDataMap[input.gameName] ?: GameData.empty

    val receivedItems
        get() = receivedItemIds.map { itemId ->
            Item(
                itemId,
                gameData.itemNamesById[itemId]
                    ?: "Unknown item ID $itemId"
            )
        }

    // TODO: make this less horrifying
    val locations
        get() = missingLocationIds.map { locationId ->
            Location(
                locationId,
                gameData.locationNamesById[locationId]
                    ?: "Unknown location ID $locationId",
                checked = false,
            )
        } + checkedLocationIds.map { locationId ->
            Location(
                locationId,
                gameData.locationNamesById[locationId]
                    ?: "Unknown location ID $locationId",
                checked = true,
            )
        }

    data class Item(
        val id: Int,
        val name: String,
    )

    data class Location(
        val id: Int,
        val name: String,
        val checked: Boolean,
    )

    class GameData {
        val locationNamesById = mutableMapOf<Int, String>()
        val itemNamesById = mutableMapOf<Int, String>()

        companion object {
            val empty = GameData()
        }
    }

    data class LocationState(
        val name: String,
        val checked: Boolean,
    )

    override fun _ready() {
        launch {
            startServerConnection()
        }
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

                missingLocationIds.addAll(command.missingLocations)
                checkedLocationIds.addAll(command.checkedLocations)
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
                receivedItemIds.addAll(command.items.map { it.itemId })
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
                checkedLocationIds.addAll(command.checkedLocations)
                changed.emit()
            }

            else -> {
                GD.print("Unhandled command: $command\n")
            }
        }
    }

}
