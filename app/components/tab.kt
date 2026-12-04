package app.components

import app.helpers.loadSceneAs
import godot.api.Control
import godot.core.Signal0

class Tab(val node: Control) {
    companion object {
        fun create(): Tab =
            Tab(loadSceneAs<Control>("uid://bep7uu8jr50og").instantiate())
    }

    val activate
        get() = node.Signal0("activate")

    val close
        get() = node.Signal0("close")

    var title
        get() = node.get("title") as String
        set(value) = node.set("title", value)

    var active
        get() = node.get("active") as Boolean
        set(value) = node.set("active", value)

    var closeable
        get() = node.get("closeable") as Boolean
        set(value) = node.set("closeable", value)
}
