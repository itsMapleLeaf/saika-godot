package test

import app.helpers.getNodeChecked
import godot.api.Button
import godot.api.Label
import godot.api.LineEdit
import godot.api.Node
import test.runner.GodotTest
import test.runner.enterText
import test.runner.press
import test.runner.waitFor

class AppTest : GodotTest {
	/** Requires a passwordless AP room on localhost:38281 with Luna / Autopelago. */
	override suspend fun run(appNode: Node) {
		appNode.getNodeChecked<LineEdit>("%AddressInput").enterText("localhost")
		appNode.getNodeChecked<Button>("%ConnectButton").press()

		val joinButton = appNode.waitFor<Button>("%JoinGameButton")
		assert(!appNode.getNodeChecked<LineEdit>("%AddressInput").editable)
		val slot = appNode.getNodeChecked<LineEdit>("%SlotInput")
		val game = appNode.getNodeChecked<LineEdit>("%GameInput")
		assert(slot.isVisibleInTree())
		assert(game.isVisibleInTree())
		assert(!appNode.hasNode("%PasswordInput"))

		slot.enterText("Luna")
		game.enterText("Autopelago")
		joinButton.press()

		val tracker = appNode.waitFor<Label>("%Tracker")
		assert(tracker.isVisibleInTree() && tracker.text == "Tracker!")
	}
}
