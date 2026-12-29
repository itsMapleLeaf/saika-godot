package main.slots

import godot.annotation.Script
import godot.api.Control
import godot.api.Label
import main.helpers.PackedSceneCompanion
import main.helpers.asGroupOf
import main.helpers.ensureNode
import main.helpers.lazyEnsureNode

@Script
class SlotTabGroup : Control() {
	companion object : PackedSceneCompanion<SlotTabGroup>("uid://bcmbghm0j70q4")

	val headingLabel by lazyEnsureNode<Label>("%Heading")

	val tabListContainer by lazy {
		ensureNode<Control>("%Items").asGroupOf<SlotTab>()
	}

	fun add(tab: SlotTab) {
		tabListContainer.add(tab)
	}
}
