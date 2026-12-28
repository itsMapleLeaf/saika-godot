package app

import app.archipelago.*
import app.helpers.checkNotNull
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

	data class ConnectFormData(
		var address: String = "localhost",
	)

	data class LoginFormData(
		var address: String,
		var slot: String = "Luna",
		var game: String = "Autopelago",
		var password: String = "",
	)

	override fun _ready() {
		showConnectForm()
	}

	private fun showConnectForm() {
		val data = ConnectFormData()

		currentView =
			Form(submitButtonText = "Connect").apply {
				addLineEdit() boundTo data::address
				onSubmit {
					connect(data.address)
				}
			}
	}

	private fun showLoginForm(
		socket: ArchipelagoSocket,
		address: String,
		isPasswordRequired: Boolean,
	) {
		val data = LoginFormData(address)

		currentView =
			Form(submitButtonText = "Join Game").apply {
				addLineEdit(editable = false) boundTo data::address
				if (isPasswordRequired) {
					addLineEdit() boundTo data::password
				}
				addLineEdit() boundTo data::slot
				addLineEdit() boundTo data::game

				addAction("Change Address") {
					socket.yeet()
					showConnectForm()
				}

				onSubmit {
					(val password, val slot, val game) = data
					login(socket, password, slot, game)
				}

				socket.onPacket { packet ->
					if (packet is ConnectedPacket) {
						showDashboard(socket, address, isPasswordRequired)
					}
				}
			}
	}

	private fun showDashboard(
		socket: ArchipelagoSocket,
		address: String,
		isPasswordRequired: Boolean,
	) {
		// TODO: extract to new scene, probably
		currentView =
			VBoxContainer().apply {
				addChild(Label().apply { text = "Dashboard!" })
				addChild(
					HBoxContainer().apply {
						addChild(
							Button().apply {
								text = "Disconnect"
								pressed.connectLambda {
									socket.yeet()
									showConnectForm()
								}
							},
						)
						addChild(
							Button().apply {
								text = "Change Slot"
								pressed.connectLambda {
									socket.yeet()

									val newSocket = ArchipelagoSocket(address)
									this@App.addChild(newSocket)
									showLoginForm(newSocket, address, isPasswordRequired)
								}
							},
						)
					},
				)
			}
	}

	private fun connect(addressInput: String) {
		val address = addressInput.parseSimpleAddressInput()

		ArchipelagoSocket(address).also(::addChild).apply {
			onConnected {
				GD.print("Connected")
			}

			onConnectFailed {
				GD.printErr("Failed to connect")
				showConnectForm()
			}

			onClosed {
				GD.print("Socket closed")
				showConnectForm()
			}

			var roomInfo: RoomInfoPacket? = null

			onPacket { packet ->
				GD.print("Received packet: $packet")

				when (packet) {
					is RoomInfoPacket -> {
						roomInfo = packet
						showLoginForm(this, address, roomInfo.password)
					}

					is ConnectedPacket -> {
						roomInfo.checkNotNull { "Room info not received" }
						showDashboard(this, address, roomInfo.password)
					}

					else -> {}
				}
			}
		}
	}

	private fun login(
		socket: ArchipelagoSocket,
		password: String,
		slot: String,
		game: String,
	) {
		socket.send(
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
