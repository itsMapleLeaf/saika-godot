package app

import app.archipelago.*
import app.helpers.KtSignalUnlisten
import app.helpers.removeWhiteSpace
import godot.annotation.Script
import godot.api.*
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Script
class App : Control() {
	private var currentView: Node? = null
		set(value) {
			field?.queueFree()
			field = value
			if (value != null) addChild(value)
		}

	private data class ConnectFormData(
		var address: String = "localhost",
	)

	private data class LoginFormData(
		var address: String,
		var slot: String = "Luna",
		var game: String = "Autopelago",
		var password: String = "",
	)

	private data class ArchipelagoSocketContext(
		val socket: ArchipelagoSocket,
		val address: String,
		val roomInfo: RoomInfoPacket,
	) {
		val isPasswordRequired get() = roomInfo.password
	}

	override fun _ready() {
		showConnectForm()
	}

	private fun showConnectForm() {
		val data = ConnectFormData()

		currentView =
			Form(submitButtonText = "Connect").apply {
				addLineEdit() boundTo data::address
				onSubmit {
					pending = true
					launch {
						val context = connect(data.address)
						showLoginForm(context)
					}.invokeOnCompletion {
						pending = false
					}
				}
			}
	}

	private fun showLoginForm(context: ArchipelagoSocketContext) {
		val data = LoginFormData(context.address)

		currentView =
			Form(submitButtonText = "Join Game").also { form ->
				with(form) {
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

				form.onSubmit {
					(val password, val slot, val game) = data

					form.pending = true

					launch {
						login(context, password, slot, game)
						showDashboard(context)
					}.invokeOnCompletion {
						form.pending = false
					}
				}
			}
	}

	private fun showDashboard(context: ArchipelagoSocketContext) {
		// TODO: extract all this stuff to a standalone scene, probably

		val disconnectButton =
			Button().apply {
				text = "Disconnect"
				pressed.connectLambda {
					context.socket.yeet()
					showConnectForm()
				}
			}

		val changeSlotButton =
			Button().apply {
				text = "Change Slot"
				pressed.connectLambda {
					context.socket.yeet()

					val newSocket = ArchipelagoSocket(context.address)
					this@App.addChild(newSocket)
					showLoginForm(
						context.copy(socket = newSocket),
					)
				}
			}
		
		currentView =
			VBoxContainer().apply {
				addChild(Label().apply { text = "Dashboard!" })
				addChild(
					HBoxContainer().apply {
						addChild(disconnectButton)
						addChild(changeSlotButton)
					},
				)
			}
	}

	private suspend fun connect(addressInput: String): ArchipelagoSocketContext {
		val address = addressInput.parseSimpleAddressInput()
		val socket = ArchipelagoSocket(address).also(::addChild)

		return suspendCancellableCoroutine { continuation ->
			val unlistenFns = mutableSetOf<KtSignalUnlisten>()

			fun unbindListeners() {
				for (unlisten in unlistenFns) unlisten()
			}

			socket
				.onConnectionFailed {
					continuation.resumeWithException(Exception("Failed to connect"))
					showConnectForm()
					unbindListeners()
				}.also(unlistenFns::add)

			socket
				.onClosed {
					continuation.resumeWithException(Exception("Connection was closed"))
					showConnectForm()
					unbindListeners()
				}.also(unlistenFns::add)

			socket
				.onPacket { packet ->
					GD.print("Received packet: $packet")

					if (packet is RoomInfoPacket) {
						continuation.resume(
							ArchipelagoSocketContext(
								socket = socket,
								address = address,
								roomInfo = packet,
							),
							onCancellation = { _, value, _ ->
								value.socket.yeet()
							},
						)
						unbindListeners()
					}
				}.also(unlistenFns::add)
		}
	}

	private suspend fun login(
		context: ArchipelagoSocketContext,
		password: String,
		slot: String,
		game: String,
	) {
		context.socket.send(
			ConnectPacket(
				password = password,
				name = slot,
				game = GameName(game),
			),
		)

		return suspendCancellableCoroutine { continuation ->
			context.socket.onPacket { packet ->
				when (packet) {
					is ConnectedPacket -> {
						continuation.resume(Unit)
					}

					is ConnectionRefusedPacket -> {
						continuation.resumeWithException(
							Exception("Login refused: ${packet.errors}"),
						)
					}

					else -> {}
				}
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
