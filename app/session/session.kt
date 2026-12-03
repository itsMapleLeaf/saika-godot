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
    val panel: SessionPanel,
) {
    private var gameDataMap = mutableMapOf<String, GameData>()

    private val receivedItemIds = mutableSetOf<Int>()
    private val missingLocationIds = mutableSetOf<Int>()

    private val gameData
        get() = gameDataMap[input.gameName] ?: GameData.empty

    val receivedItemNames
        get() = mapNames(receivedItemIds, gameData.itemNamesById) {
            "Unknown item (ID: $it)"
        }

    val missingLocationNames
        get() = mapNames(missingLocationIds, gameData.locationNamesById) {
            "Unknown item (ID: $it)"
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
                panel.render(this@Session)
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
                panel.render(this@Session)
            }

            is IncomingCommand.ReceivedItems -> {
                command.items.mapTo(receivedItemIds) { it.itemId }
                panel.render(this@Session)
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


private class GameData {
    val locationNamesById = mutableMapOf<Int, String>()
    val itemNamesById = mutableMapOf<Int, String>()

    companion object {
        val empty = GameData()
    }
}

private fun mapNames(
    ids: Iterable<Int>,
    names: Map<Int, String>,
    fallback: (Int) -> String,
): List<String> =
    ids.map { id -> names[id] ?: fallback(id) }
