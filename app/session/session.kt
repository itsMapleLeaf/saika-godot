package app.session

import app.archipelago.*
import app.helpers.invert
import godot.annotation.Script
import godot.api.Node
import godot.api.Resource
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

	val gameDataMap = mutableMapOf<String, GameData>()
	val gameData get() = gameDataMap[input.gameName] ?: GameData.empty

	val items = mutableMapOf<Int, Item>()
	val locations = mutableMapOf<Int, Location>()
	val messages = mutableListOf<Message>()

	val client = Client(input.serverUrl, onReceivedCommand = ::handleCommand)


	override fun _ready() {
		addChild(client)
		client.connect()
	}


	fun sendMessage(text: String) {
		client.send(OutgoingCommand.Say(text))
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


	private fun handleCommand(command: IncomingCommand) {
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
				messages.add(Message(command.data))
				changed.emit()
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

	class Message(parts: List<JSONMessagePart>) {
		val id = Random.nextUInt()
		val text = parts.joinToString("") { part ->
			when (part.type) {
				JSONMessagePart.Type.Text, null -> part.text
				JSONMessagePart.Type.Color -> formatColorPart(part)
				else -> part.text
			}
		}

		companion object {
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
}
