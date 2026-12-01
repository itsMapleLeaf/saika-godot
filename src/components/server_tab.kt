package app.components

import godot.annotation.Script
import godot.api.FoldableContainer

@Script
class ServerTab : FoldableContainer() {
    fun render(server: app.data.Server) {
        title = server.name.ifEmpty { "${server.host}:${server.port}" }
    }
}
