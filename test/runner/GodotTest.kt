package test.runner

import godot.api.Node

interface GodotTest {
	suspend fun run(appNode: Node)
}
