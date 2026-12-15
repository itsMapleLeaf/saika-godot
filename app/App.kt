package app

import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.extension.connectLambda

@Script
class App : Control() {
	val sidebar by lazy { ensureNode<Control>("%Sidebar") }
	val newServerContent by lazy { ensureNode<Control>("%NewServer") }
	val connectButton by lazy { ensureNode<Button>("%ConnectButton") }
	val slotPanel by lazy { ensureNode<Control>("%SlotPanel") }

	override fun _ready() {
		newServerContent.show()
		sidebar.hide()

		connectButton.pressed.connectLambda {
			sidebar.show()
			newServerContent.hide()
			slotPanel.show()
		}
	}
}
