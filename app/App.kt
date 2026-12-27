package app

import app.archipelago.ArchipelagoSocket
import app.archipelago.types.*
import app.helpers.getNodeChecked
import app.helpers.removeWhiteSpace
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.LineEdit
import godot.extension.connectLambda
import godot.global.GD
import kotlin.reflect.KMutableProperty0

@Script
class App : Control() {
	private val socket = ArchipelagoSocket().also(::addChild)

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
		socket.onConnected {
			GD.print("Connected")
		}

		socket.onConnectFailed {
			GD.printErr("Failed to connect")
		}

		socket.onClosed {
			GD.print("Socket closed")
		}

		socket.onPacket { packet ->
			GD.print("Received packet: $packet")

			when (packet) {
				is RoomInfoPacket -> {
					socket.send(
						ConnectPacket(
							name = slotName,
							game = GameName(gameId),
						),
					)
				}

				is ConnectedPacket -> {}

				is ConnectionRefusedPacket -> {}

				is InvalidPacket -> {}

				is PrintJSONPacket -> {}

				is ReceivedItemsPacket -> {}

				is BouncedPacket -> {}

				is DataPackagePacket -> {}

				is LocationInfoPacket -> {}

				is RetrievedPacket -> {}

				is RoomUpdatePacket -> {}

				is SetReplyPacket -> {}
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
