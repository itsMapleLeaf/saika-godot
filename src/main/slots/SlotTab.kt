package main.slots

import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Label
import godot.core.signal0
import godot.extension.connectLambda
import main.helpers.PackedSceneCompanion
import main.helpers.lazyEnsureNode
import main.helpers.nodeProperty

@Script
class SlotTab : Control() {
	companion object : PackedSceneCompanion<SlotTab>("uid://bbwgsih7844ap")

	val activated by signal0()
	val closed by signal0()

	val titleLabel by lazyEnsureNode<Label>("%Title")
	val activateButton by lazyEnsureNode<Button>("%Activate")
	val closeButton by lazyEnsureNode<Button>("%Close")

	var title: String by nodeProperty(Label::text, { titleLabel }) { "Title" }

	override fun _ready() {
		activateButton.pressed.connectLambda { activated.emit() }
		closeButton.pressed.connectLambda { closed.emit() }
	}
}
