package app

import app.archipelago.ArchipelagoServerConnection
import app.archipelago.IncomingCommand
import app.helpers.JsonFileAccessStore
import app.helpers.Router
import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.servers.ServerConfigV1
import app.servers.ServerForm
import app.slots.SlotConfigV1
import app.slots.SlotForm
import app.ui.Tab
import app.ui.TabbedRoute
import app.ui.tabbedRoute
import godot.annotation.Script
import godot.api.CanvasItem
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

private val serverFileStore =
	JsonFileAccessStore(
		path = "user://servers.json",
		serializer = serializer<List<ServerConfigV1>>(),
		json = (
			Json {
				prettyPrint = true
				prettyPrintIndent = "\t"
			}
		),
	)

@Script
class AppV1 : Node() {
	private data class AppServer(
		val config: ServerConfigV1,
		val route: TabbedRoute,
		val slots: MutableList<AppSlot> = mutableListOf(),
	)

	private data class AppSlot(
		val connection: ArchipelagoServerConnection,
		val form: SlotForm,
		val config: SlotConfigV1? = null,
	)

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

	private val servers = mutableListOf<AppServer>()

	private val serverTabGroup by lazy {
		ensureNode<Control>("%ServerTabs").asGroupOf<Control>()
	}

	private val routePanelGroup by lazy {
		ensureNode<Control>("%RoutePanels").asGroupOf<CanvasItem>()
	}

	override fun _ready() {
		serverForm.onSubmit = { data ->
			addServer(
				ServerConfigV1(
					addressInput = data.address,
					password = data.password,
					aliasInput = data.alias,
				),
			)
		}

		restoreServers()

		router.show(newServerRoute)
	}

	private fun addServer(data: ServerConfigV1) {
		val tab = Tab.create()
		tab.title = data.alias

		val slotForm = SlotForm.create()

		val panel = slotForm

		val route = router.tabbedRoute(tab, panel)

		val server = AppServer(data, route)

		serverTabGroup.add(tab.node)
		routePanelGroup.add(panel)

		tab.closed.connectLambda {
			removeServer(server)
			saveServers()
		}

		servers.add(server)

		router.show(route)

		launch {
			ArchipelagoServerConnection.start(data.address) { connection ->
				val slot = AppSlot(connection, slotForm)
				server.slots.add(slot)

				connection.onCommand = { command ->
					if (command is IncomingCommand.RoomInfo) {
						slotForm.gameOptions = command.games
					}
				}
			}
		}

		saveServers()
	}

	private fun removeServer(server: AppServer) {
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
		serverFileStore.save(servers.map { it.config })
	}

	private fun restoreServers() {
		for (serverData in serverFileStore.load().orEmpty()) {
			addServer(serverData)
		}
	}
}
