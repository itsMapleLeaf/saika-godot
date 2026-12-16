package app

import app.helpers.*
import godot.annotation.Script
import godot.api.*
import godot.core.HorizontalAlignment
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlin.random.Random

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

@Serializable
private data class AppServerConfig(
	val address: String,
	val password: String,
	val alias: String = address,
	val slots: List<AppSlotConfig> = listOf(),
)

private class AppServer(
	config: AppServerConfig,
) {
	var address = config.address
	var password = config.password
	var alias = config.alias

	// slots are populated from config by consumer
	val slots = mutableListOf<AppSlot>()

	val slotButtonGroup = VBoxContainer().asGroupOf<Button>()

	val navItem =
		VBoxContainer().apply {
			addChild(Label().apply { text = config.alias })
			addChild(slotButtonGroup.container)
		}

	val config
		get() =
			AppServerConfig(
				address = address,
				password = password,
				alias = alias,
				slots = slots.map { it.config },
			)
}

@Serializable
private data class AppSlotConfig(
	val name: String = "",
	val game: String = "",
)

private class AppSlot(
	config: AppSlotConfig,
	val server: AppServer,
	val route: Router.Route,
	val button: Button,
	val panel: AppSlotPanel,
) {
	var name = config.name
	var game = config.game

	val config get() = AppSlotConfig(name = name, game = game)
}

private typealias AppSlotPanel = Control

@Script
class App : Control() {
	private val servers = mutableListOf<AppServer>()
	private val serverNavItemGroup by lazy { nodeGroupOf<Control>("%Servers") }

	private val router =
		Router {
			MainRoute.instances + (
				servers.flatMap { server ->
					server.slots.map { it.route }
				}
			)
		}

	private val routeContent by lazy { ensureNode<Control>("%RouteContent") }

	override fun _ready() {
		val newServerRoute =
			MainRoute(
				router = router,
				button = ensureNode("%NewServerButton"),
				content = ensureNode("%NewServer"),
			)

		val settingsRoute =
			MainRoute(
				router = router,
				button = ensureNode("%SettingsButton"),
				content = ensureNode("%Settings"),
			)

		ensureNode<Control>("%ServerForm")
			.ensureNode<Button>("SubmitButton")
			.pressed
			.connectLambda {
				submitServer()
			}

		restoreData()

		router.show(newServerRoute)
	}

	private fun submitServer() {
		fun getFieldText(name: String) =
			ensureNode<Control>("%ServerForm")
				.ensureNode<LineEdit>("$name/LineEdit")
				.text
				.trim()

		val address = getFieldText("AddressField").ifEmpty { "localhost" }
		val password = getFieldText("PasswordField")
		val alias = getFieldText("AliasField").ifEmpty { "Server ${Random.nextInt(100, 999)}" }

		val server =
			addServer(
				AppServerConfig(
					address = address,
					password = password,
					alias = alias,
				),
			)

		val slot = addSlot(server)

		router.show(slot.route)

		saveData()
	}

	private fun addServer(serverConfig: AppServerConfig): AppServer {
		val server = AppServer(serverConfig)
		servers.add(server)
		serverNavItemGroup.add(server.navItem)
		return server
	}

	private fun removeServer(server: AppServer) {
		for (slot in server.slots) {
			removeSlot(slot)
		}

		servers.remove(server)
		serverNavItemGroup.remove(server.navItem)
	}

	private fun addSlot(
		server: AppServer,
		slotConfig: AppSlotConfig = AppSlotConfig(),
	): AppSlot {
		val panel =
			ensureNode<Control>("%SlotPanel").duplicate() as Control

		val button =
			Button().also {
				it.text = slotConfig.name.ifEmpty { "New Slot" }
				it.alignment = HorizontalAlignment.LEFT
			}

		val route =
			Router.Route { isCurrent ->
				panel.visible = isCurrent
				button.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			}

		val slot = AppSlot(slotConfig, server, route, button, panel)

		server.slots.add(slot)
		server.slotButtonGroup.add(slot.button)
		routeContent.addChild(slot.panel)

		button.pressed.connectLambda {
			router.show(route)
		}

		return slot
	}

	private fun removeSlot(slot: AppSlot) {
		slot.server.slots.remove(slot)
		slot.button.queueFree()
		slot.panel.queueFree()
	}

	private fun saveData() {
		appServerFileStore.save(servers.map { it.config })
	}

	private fun restoreData() {
		try {
			for (serverConfig in appServerFileStore.load().orEmpty()) {
				val server = addServer(serverConfig)
				for (slotConfig in serverConfig.slots) {
					addSlot(server, slotConfig)
				}
			}
		} catch (ex: Exception) {
			GD.printErr("Failed to restore servers: $ex")
		}
	}
}

private class MainRoute(
	val button: Button,
	val content: CanvasItem,
	router: Router,
) : Router.Route {
	companion object {
		val instances = mutableListOf<MainRoute>()
	}

	init {
		instances.add(this)

		button.pressed.connectLambda {
			router.show(this)
		}
	}

	override fun render(isCurrent: Boolean) {
		button.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
		content.visible = isCurrent
	}
}
