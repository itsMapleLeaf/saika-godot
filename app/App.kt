package app

import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.servers.ServerConfig
import app.servers.ServerForm
import app.slots.SlotTabGroup
import godot.annotation.Script
import godot.api.Control
import godot.global.GD
import io.ktor.utils.io.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				serverNavItemGroup = ensureNode<Control>("%Servers").asGroupOf<SlotTabGroup>(),
				routePanelGroup = ensureNode<Control>("%RouteContent").asGroupOf<Control>(),
			)

		ensureNode<ServerForm>("%ServerForm").onSubmit = { data ->
			val config =
				ServerConfig(
					address = data.address,
					password = data.password,
					alias = data.alias,
				)

			try {
				context.setupNewServer(config)
				""
			} catch (_: CancellationException) {
				currentCoroutineContext().ensureActive()
				"Something went wrong, try again."
			} catch (e: Exception) {
				GD.pushWarning("Failed to connect: $e")
				"Couldn't connect. Make sure the server address is right, then try again."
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
