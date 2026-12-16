package app

import app.helpers.DisposableBase
import app.helpers.disposableListOf
import app.servers.ServerNavItem
import godot.extension.connectLambda
import kotlinx.serialization.Serializable

@Serializable
data class AppServerConfig(
	val address: String,
	val password: String,
	val alias: String = address,
	val slots: List<AppSlotConfig> = listOf(),
)

class AppServer(
	config: AppServerConfig,
) : DisposableBase() {
	var address = config.address
	var password = config.password
	var alias = config.alias

	// slots are populated from config by consumer
	val slots = disposableListOf<AppSlot>()

	val navItem = ServerNavItem.create()

	val config
		get() =
			AppServerConfig(
				address = address,
				password = password,
				alias = alias,
				slots = slots.map { it.config },
			)

	context(appContext: AppContext)
	fun addSlot(slot: AppSlot = AppSlot()): AppSlot {
		slots.add(slot)

		appContext.addRoutePanel(slot.panel)
		slot.onDispose {
			slot.panel.queueFree()
		}

		navItem.addItem(slot.tab)
		slot.onDispose {
			slot.tab.queueFree()
		}

		slot.tab.activateButton.pressed.connectLambda {
			appContext.router.show(slot.route)
		}

		slot.tab.closeButton.pressed.connectLambda {
			slot.dispose()
			if (slots.isEmpty()) {
				dispose()
			}
			appContext.saveSession()
		}

		return slot
	}
}
