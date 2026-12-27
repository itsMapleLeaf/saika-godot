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

@Script
class App : Control() {
	private val socket = ArchipelagoSocket().also(::addChild)

	private lateinit var addressInput: LineEdit
	private lateinit var passwordInput: LineEdit
	private lateinit var slotInput: LineEdit
	private lateinit var gameInput: LineEdit
	private lateinit var submitButton: Button

	private var authState: AuthState = AuthState.Disconnected

	private sealed interface AuthState {
		object Disconnected : AuthState

		class Connected(
			val room: RoomInfoPacket,
		) : AuthState

		object Authenticated : AuthState
	}

	override fun _ready() {
		fun LineEdit.submitOnEnter() =
			apply {
				textSubmitted.connectLambda {
					submit()
				}
			}
		
		addressInput =
			getNodeChecked<LineEdit>("%AddressInput")
				.submitOnEnter()

		passwordInput =
			getNodeChecked<LineEdit>("%PasswordInput")
				.submitOnEnter()

		slotInput =
			getNodeChecked<LineEdit>("%SlotInput")
				.submitOnEnter()

		gameInput =
			getNodeChecked<LineEdit>("%GameInput")
				.submitOnEnter()

		submitButton =
			getNodeChecked<Button>("%ConnectButton").apply {
				pressed.connectLambda {
					submit()
				}
			}

		socket.onConnected {
			GD.print("Connected")
		}

		socket.onConnectFailed {
			GD.printErr("Failed to connect")
			authState = AuthState.Disconnected
			updateView()
		}

		socket.onClosed {
			GD.print("Socket closed")
			authState = AuthState.Disconnected
			updateView()
		}

		socket.onPacket { packet ->
			GD.print("Received packet: $packet")
			handleSocketPacket(packet)
		}

		updateView()
	}

	private fun submit() {
		when (authState) {
			AuthState.Disconnected -> connect()
			is AuthState.Connected -> login()
			AuthState.Authenticated -> error("Can't submit while authenticated")
		}
	}

	private fun connect() {
		val address = addressInput.text.parseSimpleAddressInput()
		socket.connect(address.parseSimpleAddressInput())
	}

	private fun login() {
		val password = passwordInput.text
		val slotName = slotInput.text
		val gameId = gameInput.text

		socket.send(
			ConnectPacket(
				name = slotName,
				game = GameName(gameId),
				password = password,
			),
		)
	}

	private fun updateView() {
		when (val state = authState) {
			AuthState.Disconnected -> {
				gameInput.visible = false
				slotInput.visible = false
				passwordInput.visible = false
				submitButton.text = "Connect"
			}

			is AuthState.Connected -> {
				gameInput.visible = true
				slotInput.visible = true
				passwordInput.visible = state.room.password
				submitButton.text = "Login"
			}

			AuthState.Authenticated -> {}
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

	private fun handleSocketPacket(packet: IncomingPacket) {
		when (packet) {
			is RoomInfoPacket -> {
				authState = AuthState.Connected(room = packet)
				updateView()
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
