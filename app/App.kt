package app

import app.archipelago.*
import app.helpers.removeWhiteSpace
import godot.annotation.Script
import godot.api.*
import godot.extension.connectLambda
import godot.global.GD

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
					createSocket(data.address, onReceivedRoomInfo = { context ->
						showLoginForm(context)
					})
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

					login(context, password, slot, game)

					form.pending = true

					context.socket.onPacket { packet ->
						if (packet is ConnectedPacket) {
							showDashboard(context)
						}
						if (packet is ConnectionRefusedPacket) {
							form.pending = false
						}
					}
				}
			}
	}

	private fun showDashboard(context: ArchipelagoSocketContext) {
		// TODO: extract to new scene, probably
		fun disconnect() {
			context.socket.yeet()
			showConnectForm()
		}

		fun changeSlot() {
			context.socket.yeet()

			val newSocket = ArchipelagoSocket(context.address)
			this@App.addChild(newSocket)
			showLoginForm(
				context.copy(socket = newSocket),
			)
		}

		currentView =
			VBoxContainer().apply {
				addChild(Label().apply { text = "Dashboard!" })
				addChild(
					HBoxContainer().apply {
						addChild(
							Button().apply {
								text = "Disconnect"
								pressed.connectLambda { disconnect() }
							},
						)
						addChild(
							Button().apply {
								text = "Change Slot"
								pressed.connectLambda { changeSlot() }
							},
						)
					},
				)
			}
	}

	private fun createSocket(
		addressInput: String,
		onReceivedRoomInfo: (ArchipelagoSocketContext) -> Unit = {},
	) {
		val address = addressInput.parseSimpleAddressInput()

		ArchipelagoSocket(address).also(::addChild).apply {
			onConnectionFailed {
				GD.printErr("Failed to connect")
				showConnectForm()
			}

			onClosed {
				GD.print("Socket closed")
				showConnectForm()
			}

			onPacket { packet ->
				GD.print("Received packet: $packet")

				when (packet) {
					is RoomInfoPacket -> {
						onReceivedRoomInfo(
							ArchipelagoSocketContext(
								socket = this,
								address = address,
								roomInfo = packet,
							),
						)
					}

					else -> {}
				}
			}
		}
	}

	private fun login(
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
