package app

import app.helpers.*
import app.servers.ServerConfig
import app.servers.ServerForm
import app.ui.Tab
import app.ui.TabbedRoute
import app.ui.tabbedRoute
import godot.annotation.Script
import godot.api.*
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.serialization.json.Json

private data class Server(
	val data: ServerConfig,
	val route: TabbedRoute,
)

private const val SERVERS_FILE_PATH = "user://servers.json"

@Script
class App : Node() {
	private val router: Router =
		Router {
			listOf(newServerRoute) + servers.map { it.route }
		}

	private val serverForm by lazy { ensureNode<ServerForm>("%ServerForm") }

	private val newServerRoute by lazy {
		router.tabbedRoute(
			tab = Tab(ensureNode<Control>("%NewServerTab")),
			panel = ensureNode<Control>("%NewServerPanel"),
		)
	}

	private val servers = mutableListOf<Server>()
	private val serverTabGroup by lazy { nodeGroupOf<Control>("%ServerTabs") }
	private val routePanelGroup by lazy { nodeGroupOf<CanvasItem>("%RoutePanels") }

	override fun _ready() {
		serverForm.onSubmit = {
			addServer(it)
		}

		loadServers().let { servers ->
			for (serverData in servers) {
				addServer(serverData)
			}
		}

		router.show(newServerRoute)
	}

	private fun addServer(data: ServerConfig) {
		val server =
			Server(
				data = data,
				route =
					router.tabbedRoute(
						tab =
							Tab.create().apply {
								title = data.alias
							},
						panel =
							Label().apply {
								text = """Panel for Server "${data.alias}""""
							},
					),
			)

		serverTabGroup.add(server.route.tab.node)
		routePanelGroup.add(server.route.panel)

		server.route.tab.closed.connectLambda {
			removeServer(server)
			saveServers()
		}

		servers.add(server)

		router.show(server.route)

		saveServers()
	}

	private fun removeServer(server: Server) {
		val index = servers.indexOf(server)

		server.route.tab.node
			.queueFree()
		server.route.panel.queueFree()
		servers.remove(server)

		router.show(
			servers.getOrNull(index)?.route ?: newServerRoute,
		)
	}

	private fun saveServers() {
		saveTextToFile(
			SERVERS_FILE_PATH,
			Json.encodeToString(servers.map { it.data }),
		)
	}

	private fun loadServers(): List<ServerConfig> =
		if (FileAccess.fileExists(SERVERS_FILE_PATH)) {
			try {
				Json.decodeFromString<List<ServerConfig>>(loadTextFromFile(SERVERS_FILE_PATH))
			} catch (ex: Exception) {
				GD.printErr("Failed to load servers: $ex")
				listOf()
			}
		} else {
			listOf()
		}
}
