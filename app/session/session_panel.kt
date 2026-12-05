package app.session

import app.helpers.PackedSceneCompanion
import app.helpers.lazyNode
import app.helpers.mapToChildren
import godot.annotation.Script
import godot.api.CheckBox
import godot.api.Control
import godot.api.Label
import godot.api.TextServer

@Script
class SessionPanel : Control() {
    val missingLocationsNode by lazyNode<Control>("%MissingLocations")
    val receivedItemsNode by lazyNode<Control>("%ReceivedItems")

    fun render(state: Session) {
        missingLocationsNode.mapToChildren(state.locationStates) { state ->
            CheckBox().apply {
                text = state.name
                autowrapMode = TextServer.AutowrapMode.WORD_SMART
                setPressedNoSignal(state.checked)
            }
        }

        receivedItemsNode.mapToChildren(state.receivedItemNames) { name ->
            Label().apply {
                text = name
                autowrapMode = TextServer.AutowrapMode.WORD_SMART
            }
        }
    }

    companion object : PackedSceneCompanion<SessionPanel>("uid://dxtj8fr33ld78")
}
