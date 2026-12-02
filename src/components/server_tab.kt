package app.components

import app.Server
import godot.annotation.Script
import godot.api.FoldableContainer

@Script
class ServerTab : FoldableContainer() {
    fun render(server: Server) {
        title = server.name.ifEmpty { "${server.host}:${server.port}" }
    }
}
