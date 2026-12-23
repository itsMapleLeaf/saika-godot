package app

import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.servers.ServerConfig
import app.servers.ServerForm
import app.slots.SlotTabGroup
import godot.annotation.Script
import godot.api.Control
import godot.coroutines.nodeScope
import io.ktor.utils.io.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.net.ConnectException

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				coroutineScope = nodeScope(),
				serverNavItemGroup = ensureNode<Control>("%Servers").asGroupOf<SlotTabGroup>(),
				routePanelGroup = ensureNode<Control>("%RouteContent").asGroupOf<Control>(),
			)

		ensureNode<ServerForm>("%ServerForm").onSubmit = { data ->
			try {
				context.setupNewServer(
					ServerConfig(
						address = data.address,
						password = data.password,
						alias = data.alias,
					),
				)
				""
			} catch (ex: Throwable) {
				if (ex is CancellationException) {
					currentCoroutineContext().ensureActive()
				}

				when (ex) {
					is ConnectException -> {
						"Failed to connect. Check the server address and try again."
					}

					else -> {
						"An unknown error occurred"
					}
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
