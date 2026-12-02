package app.components

import app.Server
import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.core.signal0

@Script
class ServerTab : Control() {
    val newSlotAction by signal0()
    val removeAction by signal0()

    val titleButton by lazy { ensureNode<Button>("%Title") }

    fun render(server: Server) {
        titleButton.text = server.name.ifEmpty { "${server.host}:${server.port}" }
    }
}
