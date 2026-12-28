package app.servers

import app.helpers.DisposableBase
import app.helpers.disposableListOf
import app.slots.SlotConfig
import app.slots.SlotInstance
import app.slots.SlotTabGroup
import kotlinx.serialization.Serializable

@Serializable
data class ServerConfig(
	val address: String,
	val password: String,
	val alias: String,
	val slots: List<SlotConfig> = listOf(),
)

class ServerInstance(
	config: ServerConfig,
) : DisposableBase() {
	var address = config.address
	var password = config.password
	var alias = config.alias

	val slots: List<SlotInstance>
		field = disposableListOf<SlotInstance>()

	val hasNoSlots
		get() =
			slots.isEmpty()

	val slotRoutes
		get() =
			slots.map { it.route }

	var onSlotAdded: (SlotInstance) -> Unit = {}

	val tabGroup = SlotTabGroup.create()

	val config
		get() =
			ServerConfig(
				address = address,
				password = password,
				alias = alias,
				slots = slots.map { it.config.value },
			)

	init {
		for (slotConfig in config.slots) {
			addSlot(slotConfig)
		}
		render()
	}

	fun addSlot(slotConfig: SlotConfig): SlotInstance {
		val slot = SlotInstance(slotConfig)
		slots.add(slot)

		tabGroup.add(slot.tab)

		onSlotAdded(slot)

		return slot
	}

	fun removeSlot(slot: SlotInstance) {
		slots.remove(slot)
	}

	fun render() {
		tabGroup.headingLabel.text = alias.ifEmpty { address }
	}
}
