package app.slots

import app.archipelago.GameName
import app.helpers.DisposableBase
import app.helpers.Router
import app.helpers.observed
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
	var onChangeConfig: (config: SlotConfig) -> Unit = {}
	var config by observed(configInit) { config ->
		tab.title = config.name
		onChangeConfig(config)
	}

	val tab = SlotTab.create()
	var onActivate: () -> Unit = {}
	var onClose: () -> Unit = {}

	val panel = SlotPanel.create()
	var onLogin: suspend (config: SlotConfig) -> Unit = {}

	val route =
		Router.Route { isCurrent ->
			panel.visible = isCurrent
			tab.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			tab.closeButton.visible = isCurrent
		}

	init {
		tab.activated.connectLambda { onActivate() }
		tab.closed.connectLambda { onClose() }

		panel.form.onSubmit = { data ->
			config = SlotConfig(data.name, data.game)
			onLogin(config)
		}
	}

	fun showConnecting() {
		// TODO("Not yet implemented")
	}

	fun showLogin(gameOptions: List<GameName>) {
		panel.form.nameField.inputText = config.name
		panel.form.gameOptions = gameOptions
		panel.router.show(panel.configRoute)
	}

	fun showLogin(errorMessage: String) {
		panel.form.nameField.inputText = config.name
		panel.form.errorMessage = errorMessage
		panel.router.show(panel.configRoute)
	}

	fun showDashboard() {
		panel.router.show(panel.dashboardRoute)
	}
}
