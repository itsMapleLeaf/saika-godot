package app.servers

import app.AppContext
import app.helpers.DisposableBase
import app.helpers.disposableListOf
import app.slots.SlotConfig
import app.slots.SlotState
import kotlinx.serialization.Serializable

@Serializable
data class ServerConfig(
	val address: String,
	val password: String,
	val alias: String,
	val slots: List<SlotConfig> = listOf(),
)

class ServerState private constructor(
	config: ServerConfig,
) : DisposableBase() {
	var address = config.address
	var password = config.password
	var alias = config.alias

	val slots = disposableListOf<SlotState>()

	val navItem = ServerNavItem.create()

	val config
		get() =
			ServerConfig(
				address = address,
				password = password,
				alias = alias,
				slots = slots.map { it.config },
			)

	companion object {
		context(appContext: AppContext)
		fun create(config: ServerConfig) =
			ServerState(config).apply {
				for (slotConfig in config.slots) {
					SlotState.create(this, slotConfig)
				}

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
