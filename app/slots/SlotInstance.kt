package app.slots

import app.archipelago.GameName
import app.helpers.DisposableBase
import app.helpers.Router
import app.helpers.whenReady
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
	var config = configInit
		private set(value) {
			field = value
			render()
			onChangeConfig(value)
		}

	var status = SlotStatus.Disconnected
		private set(value) {
			field = value
			render()
		}

	val tab = SlotTab.create()
	var onActivate: () -> Unit = {}
	var onClose: () -> Unit = {}

	val panel = SlotPanel.create()
	var onLogin: suspend () -> Unit = {}

	val route =
		Router.Route { isCurrent ->
			panel.visible = isCurrent
			tab.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			tab.closeButton.visible = isCurrent
		}

	init {
		tab.activated.connectLambda { onActivate() }
		tab.closed.connectLambda { onClose() }

		panel.form.whenReady {
			panel.form.gameOptions = listOf("Autopelago").map(::GameName)
			panel.form.nameField.inputText = configInit.name
		}

		panel.form.onSubmit = { data ->
			config = SlotConfig(data.name, data.game)
			status = SlotStatus.Connecting

			try {
				onLogin()
				status = SlotStatus.Connected
			} catch (e: Throwable) {
				status = SlotStatus.Disconnected
				throw e
			}
		}

		render()
	}

	fun render() {
		tab.title = config.name.ifEmpty { "New Slot" }

		panel.router.show(
			when (status) {
				SlotStatus.Disconnected -> panel.configRoute
				SlotStatus.Connecting -> panel.connectingRoute
				SlotStatus.Connected -> panel.dashboardRoute
			},
		)
	}
}
