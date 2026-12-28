package test.runner

import godot.annotation.Script
import godot.api.Node
import godot.api.OS
import godot.coroutines.launch
import java.io.File
import java.net.URLClassLoader

@Script
class TestRunner : Node() {
	override fun _ready() {
		val tree = checkNotNull(getTree()) { "Tree not found" }
		launch {
			check(OS.isDebugBuild()) { "Tests can only be run in a debug build" }

			val classes = File("build/classes/kotlin/test").toURI().toURL()

			URLClassLoader(arrayOf(classes), GodotTest::class.java.classLoader)
				.use { loader ->
					val test =
						loader
							.loadClass("test.AppTest")
							.getDeclaredConstructor()
							.newInstance() as GodotTest

					test.run(checkNotNull(getNode("App")))
				}

			println("Godot test passed")
			tree.quit()
		}.invokeOnCompletion { error ->
			if (error == null) return@invokeOnCompletion
			
			error.printStackTrace()
			tree.quit(1)
		}
	}
}
