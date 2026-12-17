package app.slots

import app.helpers.PackedSceneCompanion
import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.helpers.lazyEnsureNode
import godot.annotation.Script
import godot.api.Control
import godot.api.Label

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
