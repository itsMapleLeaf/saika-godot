package app.session

import app.helpers.PackedSceneCompanion
import app.helpers.ensureNode
import app.session.LocationButton.State.Idle
import app.session.LocationButton.State.Sending
import godot.annotation.Export
import godot.annotation.Script
import godot.annotation.Tool
import godot.api.Button
import godot.api.Control
import godot.core.signal0
import godot.extension.connectLambda
import kotlin.math.min

@Script
@Tool
class LocationButton : Control() {
    companion object : PackedSceneCompanion<LocationButton>("uid://ccvukg7iuhyra") {
        private const val SEND_TIME_SECONDS = 0.5
    }

    val sent by signal0()

    @Export var label = ""

    @Export var disabled = false

    private var state: State = Idle

    private val button by lazy { ensureNode<Button>("%Button") }
    private val progressFill by lazy { ensureNode<Control>("%ProgressFill") }

    private sealed class State {
        object Idle : State()

        class Sending : State() {
            var currentTime: Double = 0.0
        }

        object Sent : State()
    }

    override fun _ready() {
        button.buttonDown.connectLambda {
            if (state == Idle) state = Sending()
        }

        button.buttonUp.connectLambda {
            if (state is Sending) state = Idle
        }
    }

    override fun _process(delta: Double) {
        if (disabled) {
            button.text = label
            button.disabled = true
            progressFill.scaleMutate { x = 0.0 }
            return
        }

        when (val state = state) {
            Idle -> {
                button.text = label
                progressFill.scaleMutate { x = 0.0 }
            }

            is Sending -> {
                state.currentTime = min(state.currentTime + delta, SEND_TIME_SECONDS)
                if (state.currentTime == SEND_TIME_SECONDS) {
                    this.state = State.Sent
                    sent.emit()
                    return _process(0.0)
                }

                button.text = "$label (Sending...)"
                progressFill.scaleMutate {
                    x = state.currentTime / SEND_TIME_SECONDS
                }
            }

            State.Sent -> {
                button.text = label
                progressFill.scaleMutate { x = 1.0 }
            }
        }
    }
}
