package app.slots

import app.helpers.PackedSceneCompanion
import app.helpers.lazyEnsureNode
import app.helpers.nodeProperty
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Label

@Script
class SlotTab : Control() {
	companion object : PackedSceneCompanion<SlotTab>("uid://bbwgsih7844ap")

	val titleLabel by lazyEnsureNode<Label>("%Title")
	val activateButton by lazyEnsureNode<Button>("%Activate")
	val closeButton by lazyEnsureNode<Button>("%Close")

	var title: String by nodeProperty(Label::text, { titleLabel }) { "Title" }
}
