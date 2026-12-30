package tests

import app.App
import app.helpers.getNodeChecked
import godot.annotation.Script
import godot.api.Button
import godot.api.Label
import godot.api.LineEdit
import godot.api.Node
import godot.coroutines.launch
import godot.global.GD
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("TestFunctionName")
@Script
class AppTests : Node() {
	override fun _ready() {
		val app = App.create()
		addChild(app)

		launch {
			connectAndJoinGame(app)
		}.invokeOnCompletion { failure ->
			if (failure != null) {
				GD.printErr("Tests failed: $failure")
				getTree()!!.quit(1)
			} else {
				GD.print("Tests passed!")
				getTree()!!.quit()
			}
		}
	}

	/**
	 * Requires a passwordless AP room on localhost:38281 with Luna / Autopelago.
	 */
	suspend fun connectAndJoinGame(app: App) {
		app.getNodeChecked<LineEdit>("%AddressInput").enterText("localhost")
		app.getNodeChecked<Button>("%ConnectButton").press()

		val joinButton = app.waitForNode<Button>("%JoinGameButton")
		assertTrue(!app.getNodeChecked<LineEdit>("%AddressInput").editable)
		val slot = app.getNodeChecked<LineEdit>("%SlotInput")
		val game = app.getNodeChecked<LineEdit>("%GameInput")
		slot.assertVisibleInTree()
		game.assertVisibleInTree()

		slot.enterText("Luna")
		game.enterText("Autopelago")
		joinButton.press()

		val tracker = app.waitForNode<Label>("%Tracker")
		tracker.assertVisibleInTree()
		assertEquals("Tracker!", tracker.text)
	}
}
