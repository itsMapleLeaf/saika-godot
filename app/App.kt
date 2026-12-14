package app

import app.helpers.JsonFileAccessStore
import app.helpers.Router
import app.helpers.ensureNode
import app.helpers.nodeGroupOf
import app.servers.ServerConfig
import app.servers.ServerForm
import app.ui.Tab
import app.ui.TabbedRoute
import app.ui.tabbedRoute
import godot.annotation.Script
import godot.api.CanvasItem
import godot.api.Control
import godot.api.Label
import godot.api.Node
import godot.extension.connectLambda
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

private val serverFileStore =
	JsonFileAccessStore(
		path = "user://servers.json",
		serializer = serializer<List<ServerConfig>>(),
		json = (
			Json {
				prettyPrint = true
				prettyPrintIndent = "\t"
			}
		),
	)

private data class Server(
	val data: ServerConfig,
	val route: TabbedRoute,
)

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

		restoreServers()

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
		serverFileStore.save(servers.map { it.data })
	}

	private fun restoreServers() {
		for (serverData in serverFileStore.load().orEmpty()) {
			addServer(serverData)
		}
	}
}
