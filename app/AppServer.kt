package app

import app.helpers.DisposableBase
import app.helpers.disposableListOf
import app.servers.ServerNavItem
import kotlinx.serialization.Serializable

@Serializable
data class AppServerConfig(
	val address: String,
	val password: String,
	val alias: String,
	val slots: List<AppSlotConfig> = listOf(),
)

class AppServer private constructor(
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

	companion object {
		context(appContext: AppContext)
		fun create(config: AppServerConfig) =
			AppServer(config).apply {
				appContext.servers.add(this)

				appContext.addServerNavItem(navItem)
				onDispose { navItem.queueFree() }

				render()
			}
	}

	fun render() {
		navItem.headingLabel.text = alias.ifEmpty { address }
	}
}
