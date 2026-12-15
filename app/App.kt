package app

import app.helpers.*
import godot.annotation.Script
import godot.api.*
import godot.core.HorizontalAlignment
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlin.random.Random

private val appServerFileStore =
	JsonFileAccessStore(
		path = "user://servers.json",
		serializer = serializer<List<AppServer>>(),
		json = (
			Json {
				prettyPrint = true
				prettyPrintIndent = "\t"
			}
		),
	)

@Script
class App : Control() {
	val servers = mutableListOf<AppServer>()
	val serverListNode by lazy { nodeGroupOf<Control>("%Servers") }

	val serverRoutes
		get() =
			servers.flatMap { server ->
				server.slots.map { it.route }
			}

	val router =
		Router {
			MainRoute.instances + serverRoutes
		}

	val routeContent by lazy { ensureNode<Control>("%RouteContent") }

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
				fun getFieldText(name: String) =
					ensureNode<Control>("%ServerForm")
						.ensureNode<LineEdit>("$name/LineEdit")
						.text
						.trim()

				val address = getFieldText("AddressField").ifEmpty { "localhost" }
				val password = getFieldText("PasswordField")
				val alias = getFieldText("AliasField").ifEmpty { "Server ${Random.nextInt(100, 999)}" }

				val server = addServer(AppServer(address, password, alias))

				val slot = server.addSlot(name = "", game = "")
				slot.panel = createSlotPanel()
				slot.button.pressed.connectLambda {
					router.show(slot.route)
				}

				router.show(slot.route)

				saveServers()
			}

		restoreServers()

		router.show(newServerRoute)
	}

	private fun saveServers() {
		appServerFileStore.save(servers)
	}

	private fun restoreServers() {
		try {
			for (server in appServerFileStore.load().orEmpty()) {
				addServer(server)
			}
		} catch (ex: Exception) {
			GD.printErr("Failed to restore servers: $ex")
		}
	}

	private fun addServer(server: AppServer): AppServer {
		servers.add(server)
		serverListNode.add(server.navItemNode)

		for (slot in server.slots) {
			server.slotListNode.add(slot.button)

			slot.panel = createSlotPanel()
			slot.button.pressed.connectLambda {
				router.show(slot.route)
			}
		}

		return server
	}

	private fun createSlotPanel(): Control {
		val slotPanel = ensureNode<Control>("%SlotPanel").duplicate() as Control
		slotPanel.show()
		routeContent.addChild(slotPanel)
		return slotPanel
	}
}

@Serializable
class AppServer(
	val address: String,
	val password: String,
	val alias: String,
) {
	val slots: MutableList<AppSlot> = mutableListOf()

	@Transient
	val slotListNode = VBoxContainer().asGroupOf<Button>()

	@Transient
	val navItemNode =
		VBoxContainer().apply {
			addChild(Label().apply { text = alias.ifEmpty { address } })
			addChild(slotListNode.container)
		}

	fun addSlot(
		name: String,
		game: String,
	): AppSlot {
		val slot = AppSlot(name, game)
		slots.add(slot)
		slotListNode.add(slot.button)

		return slot
	}
}

@Serializable
class AppSlot(
	val name: String,
	val game: String,
) {
	@Transient
	val button =
		Button().also {
			it.text = name.ifEmpty { "New Slot" }
			it.alignment = HorizontalAlignment.LEFT
		}

	@Transient
	var panel: Control? = null

	@Transient
	val route =
		Router.Route { isCurrent ->
			button.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			panel?.visible = isCurrent
		}
}

class MainRoute(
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
