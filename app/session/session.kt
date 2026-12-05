package app.session

import app.*
import app.helpers.invert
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


class Session(
    val input: SessionInput,
    val onUpdate: (Session) -> Unit,
) {
    private var gameDataMap = mutableMapOf<String, GameData>()


    private val gameData
        get() = gameDataMap[input.gameName] ?: GameData()

    private val receivedItemIds = mutableSetOf<Int>()
    val receivedItemNames
        get() = mapNames(receivedItemIds, gameData.itemNamesById) {
            "Unknown item (ID: $it)"
        }

    private val missingLocationIds = mutableSetOf<Int>()
    private val checkedLocationIds = mutableSetOf<Int>()

    val locationStates
        get(): List<LocationState> {
            val missingLocationNames = mapNames(missingLocationIds, gameData.locationNamesById) {
                "Unknown location (ID: $it)"
            }

            val checkedLocationNames = mapNames(checkedLocationIds, gameData.locationNamesById) {
                "Unknown location (ID: $it)"
            }

            return missingLocationNames.map { LocationState(it, false) }.plus(
                checkedLocationNames.map { LocationState(it, true) }
            )
        }


    data class LocationState(
        val name: String,
        val checked: Boolean,
    )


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
                onUpdate(this@Session)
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
                onUpdate(this@Session)
            }

            is IncomingCommand.ReceivedItems -> {
                command.items.mapTo(receivedItemIds) { it.itemId }
                onUpdate(this@Session)
            }

            is IncomingCommand.InvalidPacket -> {
                GD.printErr("Invalid packet: ${command.text}")
            }

            is IncomingCommand.PrintJSON -> {
                GD.print(command)
            }

            is IncomingCommand.RoomUpdate -> {
                GD.print(command)
                checkedLocationIds.addAll(command.checkedLocations)
                onUpdate(this@Session)
            }

            else -> {
                GD.print("Unhandled command: $command\n")
            }
        }
    }

    private fun mapNames(
        ids: Iterable<Int>,
        names: Map<Int, String>,
        fallback: (Int) -> String,
    ): List<String> =
        ids.map { id -> names[id] ?: fallback(id) }.sorted()

    private class GameData {
        val locationNamesById = mutableMapOf<Int, String>()
        val itemNamesById = mutableMapOf<Int, String>()
    }
}
