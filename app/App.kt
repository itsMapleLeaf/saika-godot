package app

import app.helpers.getNodeChecked
import app.helpers.removeWhiteSpace
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.JSON
import godot.api.LineEdit
import godot.core.Dictionary
import godot.core.VariantArray
import godot.core.dictionaryOf
import godot.core.variantArrayOf
import godot.extension.connectLambda
import godot.global.GD
import kotlin.reflect.KMutableProperty0
import kotlin.uuid.Uuid

@Script
class App : Control() {
	private val socket = WebSocket().also(::addChild)

	private var address = ""
	private var password = ""
	private var slotName = ""
	private var gameId = ""

	override fun _ready() {
		setupSocket()
		setupForm()
	}

	private fun setupForm() {
		fun setupInput(
			path: String,
			property: KMutableProperty0<String>,
		) = getNodeChecked<LineEdit>(path).apply {
			property.set(text)
			textChanged.connectLambda { text -> property.set(text) }
			textSubmitted.connectLambda { submit() }
		}

		setupInput("%AddressInput", ::address)
		setupInput("%PasswordInput", ::password)
		setupInput("%SlotInput", ::slotName)
		setupInput("%GameInput", ::gameId)

		getNodeChecked<Button>("%ConnectButton").apply {
			pressed.connectLambda {
				submit()
			}
		}
	}

	private fun submit() {
		socket.connect(address.parseSimpleAddressInput())
	}

	private fun setupSocket() {
		socket.connected.connectLambda {
			GD.print("Connected")
		}

		socket.connectionFailed.connectLambda {
			GD.printErr("Failed to connect")
		}

		socket.closed.connectLambda {
			GD.print("Socket closed")
		}

		socket.receivedMessage.connectLambda { messageText ->
			GD.print("Received message: $messageText")

			val commands = JSON.parseString(messageText)
			check(commands is VariantArray<*>)

			for (command in commands) {
				check(command is Dictionary<*, *>)

				val commandType = command["cmd"]
				when (commandType) {
					"RoomInfo" -> {
						socket.send(
							JSON.stringify(
								variantArrayOf(
									dictionaryOf(
										"cmd" to "Connect",
										"password" to password,
										"game" to gameId,
										"name" to slotName,
										"items_handling" to 0b111,
										"uuid" to Uuid.random().toString(),
										"tags" to variantArrayOf<String>(),
										"version" to
											dictionaryOf<String, Any>(
												"major" to 0,
												"minor" to 6,
												"build" to 8,
												"class" to "Version",
											),
									),
								),
							),
						)
					}

					"Connected" -> {}

					"ConnectionRefused" -> {}

					"PrintJSON" -> {}
				}
			}
		}
	}

	private fun String.parseSimpleAddressInput(): String {
		var result = removeWhiteSpace()

		val simpleAddressFormatRegex =
			Regex("""(?:(ws|wss)://)?([a-z.]+)(?::(\d+))?""", RegexOption.IGNORE_CASE)

		val matches = simpleAddressFormatRegex.matchEntire(result)
		if (matches != null) {
			var [protocol, host, port] = matches.destructured

			val localhostAddresses =
				setOf(
					"localhost",
					"0.0.0.0",
					"127.0.0.1",
					"::1",
				)

			protocol =
				protocol.ifEmpty {
					if (host in localhostAddresses) "ws" else "wss"
				}

			port = port.ifEmpty { "38281" }

			result = "$protocol://$host:$port"
		}

		return result
	}
}
