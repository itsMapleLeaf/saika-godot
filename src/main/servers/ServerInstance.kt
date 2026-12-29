package main.servers

import kotlinx.serialization.Serializable
import main.helpers.DisposableBase
import main.helpers.disposableListOf
import main.slots.SlotConfig
import main.slots.SlotInstance
import main.slots.SlotTabGroup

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
