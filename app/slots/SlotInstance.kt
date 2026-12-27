package app.slots

import app.archipelago.types.GameName
import app.helpers.*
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

class SlotInstance(
	configInit: SlotConfig,
) : DisposableBase() {
	val config =
		observableOf(configInit) { config ->
			tab.title = config.name
		}

	val tab = SlotTab.create()

	val onActivateTab: UnitEvent
		field = mutableEvent()

	val onCloseTab: UnitEvent
		field = mutableEvent()

	val panel = SlotPanel.create()
	var onLogin: suspend (config: SlotConfig) -> Unit = {}

	val route =
		Router.Route { isCurrent ->
			panel.visible = isCurrent
			tab.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			tab.closeButton.visible = isCurrent
		}

	init {
		tab.activated.connectLambda { onActivateTab.emit() }
		tab.closed.connectLambda { onCloseTab.emit() }

		panel.form.onSubmit = { data ->
			config.value = SlotConfig(data.name, data.game)
			onLogin(config.value)
		}
	}

	fun showConnecting() {
		// TODO("Not yet implemented")
	}

	fun showLogin(gameOptions: List<GameName>) {
		panel.form.nameField.inputText = config.value.name
		panel.form.gameOptions = gameOptions
		panel.router.show(panel.configRoute)
	}

	fun showLogin(errorMessage: String) {
		panel.form.nameField.inputText = config.value.name
		panel.form.errorMessage = errorMessage
		panel.router.show(panel.configRoute)
	}

	fun showDashboard() {
		panel.router.show(panel.dashboardRoute)
	}
}
