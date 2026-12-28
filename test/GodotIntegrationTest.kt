package test

import app.helpers.withDefer
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GodotIntegrationTest {
	@Test
	fun connectAndJoinGame() {
		val command =
			listOf(
				System.getProperty("godotExecutable"),
				"--headless",
				"res://test/runner/TestRunner.tscn",
			)

		withDefer {
			val log =
				kotlin.io.path
					.createTempFile("godot-test", ".log")
					.toFile()
			defer { log.delete() }

			val process =
				ProcessBuilder(command)
					.redirectErrorStream(true)
					.redirectOutput(log)
					.start()
			defer { process.destroyForcibly() }

			assertTrue(
				process.waitFor(30, TimeUnit.SECONDS),
				"Godot timed out\n${log.readText()}",
			)
			val output = log.readText()
			assertEquals(0, process.exitValue(), output)
			assertTrue("Godot test passed" in output, output)
		}
	}
}
