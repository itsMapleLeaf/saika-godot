package app.slots

import app.AppContext
import app.archipelago.GameName
import app.helpers.DisposableBase
import app.helpers.Router
import app.helpers.whenReady
import app.servers.ServerState
import godot.extension.connectLambda
import kotlinx.serialization.Serializable

@Serializable
data class SlotConfig(
	val name: String = "",
	val game: GameName = GameName(""),
)

enum class SlotStatus {
	Disconnected,
	Connecting,
	Connected,
}

class SlotState private constructor(
	config: SlotConfig = SlotConfig(),
) : DisposableBase() {
	var name = config.name
	var game = config.game

	val config get() = SlotConfig(name = name, game = game)

	val tab = SlotTab.create()
	var state = SlotStatus.Disconnected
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
			server: ServerState,
			config: SlotConfig = SlotConfig(),
		) = SlotState(config).apply {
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
				state = SlotStatus.Connected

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
					SlotStatus.Disconnected -> configRoute
					SlotStatus.Connecting -> dashboardRoute
					SlotStatus.Connected -> dashboardRoute
				},
			)
		}
	}
}
