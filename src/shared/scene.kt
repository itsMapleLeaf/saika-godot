package game.shared

import godot.api.Node
import godot.api.PackedScene
import godot.global.GD

fun <T : Node> loadSceneAs(path: String) =
    TypedPackedScene<T>(path)

class TypedPackedScene<T : Node>(val path: String) {
    val scene = GD.load<PackedScene>(path)
        ?: error("Failed to load packed scene at \"$path\"")

    fun instantiate(): T {
        val instance = scene.instantiate()
            ?: error("Failed to instantiate packed scene at \"$path\"")

        @Suppress("UNCHECKED_CAST")
        return instance as T
    }
}

open class PackedSceneCompanion<N : Node>(val scenePath: String) {
    fun loadScene() =
        loadSceneAs<N>(scenePath)

    fun create(configure: N.() -> Unit): N =
        loadScene().instantiate().also(configure)
}
