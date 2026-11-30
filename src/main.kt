package game

import godot.annotation.Script
import godot.api.Node
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*


@Script
class Main : Node() {
    override fun _ready() {
        val client = HttpClient(CIO) {
            install(WebSockets) {
                pingIntervalMillis = 20_000
            }
        }

        launch {
            client.webSocket("ws://localhost:38281") {
                GD.print("Connected")
                while (true) {
                    val frame = incoming.receive() as? Frame.Text
                    val data = frame?.readText()
                    GD.print("Incoming message: $data")
                }
            }
            client.close()
        }
    }
}
