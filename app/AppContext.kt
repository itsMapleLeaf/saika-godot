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
	private val navItemGroup: Control,
	private val routePanelGroup: Control,
) {
	private val appServerFileStore =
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

	val servers: List<AppServer>
		field = disposableListOf<AppServer>()

	private val tabbedRoutes = mutableListOf<Router.Route>()

	val router =
		Router {
			tabbedRoutes + (
				servers.flatMap { server -> server.slots.map { it.route } }
			)
		}

	fun mainRoute(
		button: Button,
		content: CanvasItem,
	): Router.Route {
		val route =
			Router.Route { isCurrent ->
				button.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
				content.visible = isCurrent
			}

		tabbedRoutes.add(route)

		button.pressed.connectLambda {
			router.show(route)
		}

		return route
	}

	fun addServer(server: AppServer): AppServer {
		servers.add(server)

		addServerNavItem(server.navItem)
		server.onDispose {
			server.navItem.queueFree()
		}

		return server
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
				val server = addServer(AppServer(serverConfig))
				for (slotConfig in serverConfig.slots) {
					server.addSlot(AppSlot(slotConfig))
				}
			}
		} catch (ex: Exception) {
			GD.printErr("Failed to restore servers: $ex")
		}
	}
}
