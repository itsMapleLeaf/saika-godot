package app

import app.helpers.Router
import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.helpers.nodeGroupOf
import godot.annotation.Script
import godot.api.*
import godot.core.HorizontalAlignment
import godot.extension.connectLambda
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.random.Random

@Script
class App : Control() {
	val servers = mutableListOf<AppServer>()
	val serverListNode by lazy { nodeGroupOf<Control>("%Servers") }

	val serverRoutes get() =
		servers.flatMap { server ->
			server.slots.map { it.route }
		}

	val router =
		Router {
			MainRoute.instances + serverRoutes
		}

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

		val routeContent = ensureNode<Control>("%RouteContent")

		router.show(newServerRoute)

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

				val server = AppServer(address, password, alias)
				servers.add(server)
				serverListNode.add(server.navItemNode)

				val slotPanel = ensureNode<Control>("%SlotPanel").duplicate() as Control
				slotPanel.show()
				routeContent.addChild(slotPanel)
			
				val slot = server.addSlot(name = "", game = "")
				slot.panel = slotPanel

				router.show(slot.route)

				slot.button.pressed.connectLambda {
					router.show(slot.route)
				}
			}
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
