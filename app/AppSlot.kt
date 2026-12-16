package app

import app.archipelago.GameName
import app.helpers.DisposableBase
import app.helpers.Router
import app.helpers.whenReady
import app.slots.SlotPanel
import app.slots.SlotTab
import godot.extension.connectLambda
import kotlinx.serialization.Serializable

@Serializable
data class AppSlotConfig(
	val name: String = "",
	val game: GameName = GameName(""),
)

enum class AppSlotState {
	Disconnected,
	Connecting,
	Connected,
}

class AppSlot(
	var name: String,
	var game: GameName,
	val tab: SlotTab,
	val panel: SlotPanel,
	val route: Router.Route,
) : DisposableBase() {
	val config get() = AppSlotConfig(name = name, game = game)

	var state = AppSlotState.Disconnected

	fun render() {
		tab.title = name.ifEmpty { "New Slot" }

		with(panel) {
			router.show(
				when (state) {
					AppSlotState.Disconnected -> configRoute
					AppSlotState.Connecting -> dashboardRoute
					AppSlotState.Connected -> dashboardRoute
				},
			)
		}
	}
}

context(appContext: AppContext)
fun createSlot(
	server: AppServer,
	config: AppSlotConfig = AppSlotConfig(),
): AppSlot {
	val tab = SlotTab.create()

	val panel = SlotPanel.create()

	val route =
		Router.Route { isCurrent ->
			panel.visible = isCurrent
			tab.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			tab.closeButton.visible = isCurrent
		}

	val slot =
		AppSlot(
			name = config.name,
			game = config.game,
			tab = tab,
			panel = panel,
			route = route,
		)

	server.slots.add(slot)

	server.navItem.addItem(slot.tab)
	slot.onDispose { slot.tab.queueFree() }

	appContext.addRoutePanel(slot.panel)
	slot.onDispose { slot.panel.queueFree() }

	slot.tab.activateButton.pressed.connectLambda {
		appContext.router.show(slot.route)
	}

	slot.tab.closeButton.pressed.connectLambda {
		slot.dispose()
		if (server.slots.isEmpty()) {
			server.dispose()
		}
		appContext.saveSession()
	}

	panel.form.whenReady {
		panel.form.gameOptions = listOf("Autopelago").map(::GameName)
		panel.form.nameField.inputText = config.name
	}

	@Suppress("DestructuringDeclaration")
	panel.form.onSubmit = { data ->
		slot.name = data.name
		slot.game = data.game
		slot.state = AppSlotState.Connected

		slot.render()

		appContext.saveSession()
	}

	return slot
}
