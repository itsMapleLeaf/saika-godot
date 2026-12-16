package app

import app.helpers.DisposableBase
import app.helpers.Router
import app.slots.SlotPanel
import app.slots.SlotTab
import kotlinx.serialization.Serializable

@Serializable
data class AppSlotConfig(
	val name: String = "",
	val game: String = "",
)

class AppSlot(
	config: AppSlotConfig = AppSlotConfig(),
) : DisposableBase() {
	var name = config.name
	var game = config.game

	val config get() = AppSlotConfig(name = name, game = game)

	val panel = SlotPanel.create()

	val tab =
		SlotTab.create().also {
			it.title = name.ifEmpty { "New Slot" }
		}

	val route =
		Router.Route { isCurrent ->
			panel.visible = isCurrent
			tab.modulateMutate { a = if (isCurrent) 1.0 else 0.5 }
			tab.closeButton.visible = isCurrent
		}
}
