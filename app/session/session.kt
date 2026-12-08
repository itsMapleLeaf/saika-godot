package app.session

import app.archipelago.*
import app.helpers.invert
import godot.annotation.Script
import godot.api.Node
import godot.api.Resource
import godot.common.extensions.convertToTitleCase
import godot.core.signal0
import godot.global.GD
import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.random.nextUInt

@Serializable
data class SessionInput(
	val serverUrl: String,
	val gameName: String,
	val slotName: String,
)

@Script
class Session(val input: SessionInput) : Node() {
	val changed by signal0()

	var connectionStatus: ConnectionStatus = ConnectionStatus.Offline

	enum class ConnectionStatus {
		Offline,
		Connecting,
		Online,
	}

	val client = Client(
		input.serverUrl,
		onConnected = {
			connectionStatus = ConnectionStatus.Online
			changed.emit()
		},
		onDisconnected = {
			connectionStatus = ConnectionStatus.Offline
			items.clear()
			locations.clear()
			playerSlots.clear()
			changed.emit()
		},
		onReceivedCommand = ::handleCommand,
	)

	val gameDataMap = mutableMapOf<String, GameData>()
	val gameData get() = gameDataMap[input.gameName] ?: GameData.empty

	val items = mutableMapOf<Int, Item>()
	val locations = mutableMapOf<Int, Location>()
	val messages = mutableListOf<Message>()
	val playerSlots = mutableMapOf<Int, PlayerSlot>()

	private var localSlotId: Int? = null
	val localPlayerSlot get() = localSlotId?.let { id -> playerSlots[id] }


	override fun _ready() {
		addChild(client)
		client.connect()
		connectionStatus = ConnectionStatus.Connecting
	}


	fun sendMessage(text: String) {
		client.send(OutgoingCommand.Say(text))
	}

	fun reconnect() {
		if (connectionStatus == ConnectionStatus.Offline) {
			client.connect()
			connectionStatus = ConnectionStatus.Connecting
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
				localSlotId = command.slot

				for (playerData in command.players) {
					playerSlots[playerData.slot] = PlayerSlot.fromNetwork(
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
				messages.add(Message(command))
				changed.emit()
			}

			is IncomingCommand.RoomUpdate -> {
				GD.print("$command\n")
				for (locationId in command.checkedLocations) {
					setLocationChecked(locationId, true)
				}
				changed.emit()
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
		val displayName get() = gameData.itemNamesById[id] ?: "Unknown item ID $id"
		var count = 0
	}

	@Script("SessionLocation")
	inner class Location(val id: Int) : Resource() {
		val displayName get() = gameData.locationNamesById[id] ?: "Unknown location ID $id"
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
			) = PlayerSlot(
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
			get(): String? = when (source.type) {
				IncomingCommand.PrintJSONType.Chat -> {
					val playerSlotId = source.slot
						?: return "Unknown Player"

					val playerSlot = playerSlots[playerSlotId]
						?: return "Player $playerSlotId"

					listOfNotNull(playerSlot.name, playerSlot.gameDisplayName).joinToString(" · ")
				}

				else -> null
			}

		fun getBody(): String = source.data.joinToString("") { part ->
			when (part.type) {
				JSONMessagePart.Type.Color -> formatColorPart(part)
				JSONMessagePart.Type.PlayerId -> part.player?.let { id -> playerSlots[id]?.name } ?: "Unknown Player"

				JSONMessagePart.Type.ItemId -> {
					val itemId = part.text.toIntOrNull()
						?: return@joinToString "Item ${part.text} (Malformed item ID)"

					val playerId = part.player
						?: return@joinToString "Item ${part.text} (Unknown Player ID)"

					val playerSlot = playerSlots[playerId]
						?: return@joinToString "Item ${part.text} (Unknown Player)"

					val gameDataForPlayer = gameDataMap[playerSlot.name]
						?: return@joinToString "Item ${part.text} (Game data not found)"

					gameDataForPlayer.itemNamesById[itemId] ?: "Item ${part.text} (Unknown name)"
				}

				JSONMessagePart.Type.LocationId -> {
					val itemId = part.text.toIntOrNull()
						?: return@joinToString "Item ${part.text} (Malformed item ID)"

					val playerId = part.player
						?: return@joinToString "Item ${part.text} (Unknown Player ID)"

					val playerSlot = playerSlots[playerId]
						?: return@joinToString "Item ${part.text} (Unknown Player)"

					val gameDataForPlayer = gameDataMap[playerSlot.name]
						?: return@joinToString "Item ${part.text} (Game data not found)"

					gameDataForPlayer.itemNamesById[itemId] ?: "Item ${part.text} (Unknown name)"
				}

				JSONMessagePart.Type.HintStatus -> {
					"${part.text} (${part.hintStatus.name})"
				}

				else -> part.text
			}
		}

		private fun formatColorPart(part: JSONMessagePart) = when (part.color) {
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
