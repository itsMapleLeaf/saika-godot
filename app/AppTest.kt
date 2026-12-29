package app

import app.helpers.getNodeChecked
import godot.annotation.Script
import godot.api.Button
import godot.api.Label
import godot.api.LineEdit
import godot.api.Node
import godot.coroutines.launch

@Script
class AppTest : Node() {
	override fun _ready() {
		val tree = checkNotNull(getTree())
		launch {
			try {
				connectAndJoinGame(getNodeChecked<App>("App"))
				println("Godot test passed")
				tree.quit()
			} catch (failure: Throwable) {
				failure.printStackTrace()
				tree.quit(1)
			}
		}
	}

	/** Requires a passwordless AP room on localhost:38281 with Luna / Autopelago. */
	private suspend fun connectAndJoinGame(appNode: App) {
		appNode.getNodeChecked<LineEdit>("%AddressInput").enterText("localhost")
		appNode.getNodeChecked<Button>("%ConnectButton").press()

		val joinButton = appNode.waitFor<Button>("%JoinGameButton")
		check(!appNode.getNodeChecked<LineEdit>("%AddressInput").editable)
		val slot = appNode.getNodeChecked<LineEdit>("%SlotInput")
		val game = appNode.getNodeChecked<LineEdit>("%GameInput")
		check(slot.isVisibleInTree())
		check(game.isVisibleInTree())
		check(!appNode.hasNode("%PasswordInput"))

		slot.enterText("Luna")
		game.enterText("Autopelago")
		joinButton.press()

		val tracker = appNode.waitFor<Label>("%Tracker")
		check(tracker.isVisibleInTree() && tracker.text == "Tracker!")
	}
}
