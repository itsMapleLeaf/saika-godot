package app

import app.archipelago.ArchipelagoLoginException
import app.archipelago.connectToArchipelagoServer
import app.helpers.*
import app.servers.ServerConfig
import app.servers.ServerInstance
import app.slots.SlotConfig
import app.slots.SlotForm
import app.slots.SlotInstance
import app.slots.SlotTabGroup
import godot.api.Button
import godot.api.CanvasItem
import godot.api.Control
import godot.extension.connectLambda
import godot.global.GD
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
		val room = connectToArchipelagoServer(config.address, config.password)

		val server = addServer(config)
		val slot = server.addSlot(SlotConfig())

		slot.panel.form.gameOptions = room.roomInfo.games

		slot.onLogin = {
			try {
				room.login(slot.config.name, slot.config.game)
			} catch (e: ArchipelagoLoginException) {
				throw SlotForm.SubmitError(
					joinLines(
						"Login failed. Check your slot name and game and try again.",
						"Errors: ${e.errors.joinToString()}",
					),
				)
			}
		}

		router.show(slot.route)
		saveSession()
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

		slot.onActivate = {
			router.show(slot.route)
		}

		slot.onClose = {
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
