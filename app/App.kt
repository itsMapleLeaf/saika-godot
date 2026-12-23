package app

import app.archipelago.ArchipelagoClient
import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.servers.ServerConfig
import app.servers.ServerForm
import app.slots.SlotTabGroup
import godot.annotation.Script
import godot.api.Control
import godot.global.GD

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				serverNavItemGroup = ensureNode<Control>("%Servers").asGroupOf<SlotTabGroup>(),
				routePanelGroup = ensureNode<Control>("%RouteContent").asGroupOf<Control>(),
			)

		ensureNode<ServerForm>("%ServerForm").onSubmit = { data ->
			val result =
				context.setupNewServer(
					ServerConfig(
						address = data.address,
						password = data.password,
						alias = data.alias,
					),
				)

			when (result) {
				is ArchipelagoClient.ConnectionSuccess -> {
					""
				}

				is ArchipelagoClient.SocketConnectionError -> {
					"Failed to connect. Check the server address and try again."
				}

				is ArchipelagoClient.UnknownConnectionError -> {
					GD.printErr("Unknown error: ${result.cause}")
					"An unknown error occurred"
				}
			}
		}

		with(context) {
			val newServerRoute =
				mainRoute(
					button = ensureNode("%NewServerButton"),
					content = ensureNode("%NewServer"),
				)

			mainRoute(
				button = ensureNode("%SettingsButton"),
				content = ensureNode("%Settings"),
			)

			restoreSession()
			router.show(newServerRoute)
		}
	}
}
