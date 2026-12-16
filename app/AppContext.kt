package app

import app.helpers.JsonFileAccessStore
import app.helpers.Router
import app.helpers.disposableListOf
import godot.api.Button
import godot.api.CanvasItem
import godot.api.Control
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

class AppContext(
	val navItemGroup: Control,
	val routePanelGroup: Control,
) {
	val appServerFileStore =
		JsonFileAccessStore(
			path = "user://servers.json",
			serializer = serializer<List<AppServerConfig>>(),
			json = (
				Json {
					prettyPrint = true
					prettyPrintIndent = "\t"
				}
			),
		)

	val servers = disposableListOf<AppServer>()

	val router =
		Router {
			servers.flatMap { server -> server.slots.map { it.route } }
		}

	fun mainRoute(
		button: Button,
		content: CanvasItem,
	): Router.Route {
		val route =
			router.staticRoute { isCurrent ->
				button.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
				content.visible = isCurrent
			}

		button.pressed.connectLambda {
			router.show(route)
		}

		return route
	}

	fun addServerNavItem(node: Control) {
		navItemGroup.addChild(node)
	}

	fun addRoutePanel(node: Control) {
		routePanelGroup.addChild(node)
	}

	fun saveSession() {
		appServerFileStore.save(servers.map { it.config })
	}

	fun restoreSession() {
		try {
			for (serverConfig in appServerFileStore.load().orEmpty()) {
				val server = AppServer.create(serverConfig)
				for (slotConfig in serverConfig.slots) {
					AppSlot.create(server, slotConfig)
				}
			}
		} catch (ex: Exception) {
			GD.printErr("Failed to restore servers: $ex")
		}
	}
}
