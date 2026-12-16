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

class AppSlot private constructor(
	config: AppSlotConfig = AppSlotConfig(),
) : DisposableBase() {
	var name = config.name
	var game = config.game

	val config get() = AppSlotConfig(name = name, game = game)

	val tab = SlotTab.create()
	var state = AppSlotState.Disconnected
	val panel = SlotPanel.create()

	val route =
		Router.Route { isCurrent ->
			panel.visible = isCurrent
			tab.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			tab.closeButton.visible = isCurrent
		}

	companion object {
		context(appContext: AppContext)
		fun create(
			server: AppServer,
			config: AppSlotConfig = AppSlotConfig(),
		) = AppSlot(config).apply {
			server.slots.add(this)

			server.navItem.addItem(tab)
			onDispose { tab.queueFree() }

			appContext.addRoutePanel(panel)
			onDispose { panel.queueFree() }

			tab.activateButton.pressed.connectLambda {
				appContext.router.show(route)
			}

			tab.closeButton.pressed.connectLambda {
				dispose()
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
				name = data.name
				game = data.game
				state = AppSlotState.Connected

				render()

				appContext.saveSession()
			}

			render()
		}
	}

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
