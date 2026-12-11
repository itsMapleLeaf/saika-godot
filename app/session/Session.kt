package app.session

import app.archipelago.Client
import app.components.Tab
import godot.annotation.Script
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class SessionInput(
    val serverUrl: String,
    val gameName: String,
    val slotName: String,
)

@Script
class Session(val input: SessionInput) : Node() {
    val tab = Tab.create()
    val panel = SessionPanel.create()

    val client: Client =
        Client(
            serverUrl = input.serverUrl,
            gameName = input.gameName,
            slotName = input.slotName,
            onConnectionStatusChanged = { panel.render(client) },
            onCommand = { _, _ -> panel.render(client) },
        )

    override fun _ready() {
        tab.title = input.slotName
        tab.active = false

        panel.connectButtonPressed.connectLambda {
            launch { client.connect() }
        }

        panel.messageSubmitted.connectLambda {
            launch { client.say(it) }
        }

        panel.locationSent.connectLambda { locationId ->
            launch { client.checkLocation(locationId) }
        }

        panel.render(client)
    }

    fun connect() {
        launch { client.connect() }
    }

    override fun _onDestroy() {
        tab.node.queueFree()
        panel.queueFree()
        queueFree()

        launch {
            withContext(NonCancellable) { client.disconnect() }
        }
    }
}
