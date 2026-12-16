package app

import app.helpers.ensureNode
import app.servers.ServerForm
import godot.annotation.Script
import godot.api.Control

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				navItemGroup = ensureNode<Control>("%Servers"),
				routePanelGroup = ensureNode<Control>("%RouteContent"),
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
			AppServerConfig(
				address = data.address,
				password = data.password,
				alias = data.alias,
			)

		with(appContext) {
			val server = AppServer.create(config)
			val slot = AppSlot.create(server)
			router.show(slot.route)
			saveSession()
		}
	}
}
