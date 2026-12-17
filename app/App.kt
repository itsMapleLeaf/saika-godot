package app

import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.servers.ServerConfig
import app.servers.ServerForm
import app.slots.SlotConfig
import app.slots.SlotTabGroup
import godot.annotation.Script
import godot.api.Control

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				serverNavItemGroup = ensureNode<Control>("%Servers").asGroupOf<SlotTabGroup>(),
				routePanelGroup = ensureNode<Control>("%RouteContent").asGroupOf<Control>(),
			)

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

			ensureNode<ServerForm>("%ServerForm").onSubmit = { data ->
				onServerFormSubmit(data)
			}
		}
	}

	context(appContext: AppContext)
	private fun onServerFormSubmit(data: ServerForm.Data) {
		val config =
			ServerConfig(
				address = data.address,
				password = data.password,
				alias = data.alias,
				slots = listOf(),
			)

		with(appContext) {
			val server = addServer(config)
			val slot = server.addSlot(SlotConfig())
			router.show(slot.route)
			saveSession()
		}
	}
}
