package app

import app.archipelago.ArchipelagoClient
import app.helpers.GroupNode
import app.helpers.JsonFileAccessStore
import app.helpers.Router
import app.helpers.disposableListOf
import app.servers.ServerConfig
import app.servers.ServerInstance
import app.slots.SlotConfig
import app.slots.SlotInstance
import app.slots.SlotTabGroup
import godot.api.Button
import godot.api.CanvasItem
import godot.api.Control
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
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

class AppContext(
	val serverNavItemGroup: GroupNode<SlotTabGroup>,
	val routePanelGroup: GroupNode<Control>,
	val coroutineScope: CoroutineScope,
) {
	val servers = disposableListOf<ServerInstance>()

	val router =
		Router {
			servers.flatMap { it.slotRoutes }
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

	suspend fun setupNewServer(config: ServerConfig) {
		val client = ArchipelagoClient.connect(config.address, config.password)

		val server = addServer(config)
		val slot = server.addSlot(SlotConfig())

		saveSession()

		slot.showConnecting()

		slot.onCloseTab {
			coroutineScope.launch {
				client.disconnect()
			}
		}

		client.onConnect { (val games) ->
			slot.showLogin(games)

			slot.onLogin = { (val name, val game) ->
				client.login(name, game)
			}

			router.show(slot.route)
		}

		client.onDisconnect {
			slot.showLogin(
				errorMessage = "Disconnected from server.",
			)
		}

		client.onLoginSuccess {
			slot.showDashboard()
		}

		client.onLoginError { errors ->
			slot.showLogin(
				errorMessage = "Login refused: ${errors.joinToString()}",
			)
		}

		coroutineScope.launch { client.receiveCommands() }
	}

	fun addServer(serverConfig: ServerConfig): ServerInstance {
		val server = ServerInstance(serverConfig)
		servers.add(server)

		serverNavItemGroup.add(server.tabGroup)
		server.onDispose { server.tabGroup.queueFree() }

		for (slot in server.slots) {
			mountSlot(server, slot)
		}

		server.onSlotAdded = { slot -> mountSlot(server, slot) }

		return server
	}

	private fun mountSlot(
		server: ServerInstance,
		slot: SlotInstance,
	) {
		routePanelGroup.add(slot.panel)
		slot.onDispose { slot.panel.queueFree() }

		slot.onActivateTab = {
			router.show(slot.route)
		}

		slot.onCloseTab {
			server.removeSlot(slot)
			if (server.hasNoSlots) servers.remove(server)
			saveSession()
		}

		slot.onChangeConfig = {
			saveSession()
		}
	}

	fun saveSession() {
		serverFileStore.save(servers.map { it.config })
	}

	fun restoreSession() {
		try {
			for (serverConfig in serverFileStore.load().orEmpty()) {
				addServer(serverConfig)
			}
		} catch (ex: Exception) {
			GD.printErr("Failed to restore servers: $ex")
		}
	}
}
