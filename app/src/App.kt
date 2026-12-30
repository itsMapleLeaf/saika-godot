package app

import app.archipelago.*
import app.helpers.PackedSceneCompanion
import app.helpers.removeWhiteSpace
import app.helpers.whenReady
import godot.annotation.Script
import godot.api.Control
import godot.api.Node
import kotlin.time.Duration.Companion.seconds

private data class ConnectFormData(
	var address: String = "localhost",
)

data class LoginFormData(
	var address: String,
	var slot: String = "Luna",
	var game: String = "Autopelago",
	var password: String = "",
)

@Script
class App : Control() {
	companion object : PackedSceneCompanion<App>("uid://dsb6l2head0o7")

	private var currentView: Node? = null
		set(value) {
			field?.let {
				// edge case: need to remove the node immediately
				// to avoid unique name conflicts
				removeChild(it)
				it.queueFree()
			}
			field = value
			if (value != null) addChild(value)
		}

	override fun _ready() {
		showConnectForm()
	}

	private fun showConnectForm() {
		val data = ConnectFormData()

		suspend fun submit(): ArchipelagoConnectedSocketContext {
			val socket = createSocket(data.address)
			addChild(socket)
			val roomInfo = socket.tryReceiveRoomInfo()
			return ArchipelagoConnectedSocketContext(
				socket = socket,
				roomInfo = roomInfo,
			)
		}

		currentView =
			Form(
				submitButtonText = "Connect",
				submitHandler =
					Form.asyncSubmitHandler(
						doSubmit = ::submit,
						afterSubmit = ::showLoginForm,
					),
			).apply {
				addLineEdit() boundTo data::address
			}
	}

	private fun showLoginForm(context: ArchipelagoConnectedSocketContext) {
		val data = LoginFormData(context.socket.url)

		currentView =
			Form(
				submitButtonText = "Join Game",
				submitHandler =
					Form.asyncSubmitHandler(
						doSubmit = { context.login(data) },
						afterSubmit = { connectedInfo ->
							showTracker(context, connectedInfo)
						},
					),
			).apply {
				addLineEdit(editable = false) boundTo data::address
				if (context.isPasswordRequired) {
					addLineEdit() boundTo data::password
				}
				addLineEdit() boundTo data::slot
				addLineEdit() boundTo data::game

				addAction("Change Address") {
					context.socket.yeet()
					showConnectForm()
				}
			}
	}

	private fun showTracker(
		context: ArchipelagoConnectedSocketContext,
		connectedInfo: ConnectedPacket,
	) {
		currentView =
			Tracker.create().apply {
				whenReady { init(context, connectedInfo) }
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

private fun createSocket(addressInput: String): ArchipelagoSocket {
	val address = addressInput.parseSimpleAddressInput()
	return ArchipelagoSocket(address)
}

private suspend fun ArchipelagoSocket.tryReceiveRoomInfo() =
	withTimeoutYeeted(5.seconds) {
		tryReceivePacketOf<RoomInfoPacket>()
	}

class ArchipelagoConnectedSocketContext(
	val socket: ArchipelagoSocket,
	val roomInfo: RoomInfoPacket,
) {
	val isPasswordRequired get() = roomInfo.password

	suspend fun login(args: LoginFormData): ConnectedPacket {
		socket.send(
			ConnectPacket(
				password = args.password,
				name = args.slot,
				game = GameName(args.game),
			),
		)

		return socket.withTimeoutYeeted(5.seconds) {
			while (true) {
				when (val packet = socket.tryReceivePacket()) {
					is ConnectedPacket -> {
						return@withTimeoutYeeted packet
					}

					is ConnectionRefusedPacket -> {
						throw LoginException(packet.errors)
					}

					else -> {}
				}
			}
			@Suppress("KotlinUnreachableCode")
			error("Unreachable")
		}
	}

	class LoginException(
		val errors: List<String>,
	) : Exception("Login refused: ${errors.joinToString()}")
}
