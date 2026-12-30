
import godot.gradle.GodotLanguage
import org.jetbrains.gradle.ext.packagePrefix
import org.jetbrains.gradle.ext.settings

plugins {
	kotlin("jvm") version libs.versions.kotlin
	kotlin("plugin.serialization") version libs.versions.kotlin

	id("com.utopia-rise.godot-jvm") version "1.0.1"
	id("org.jetbrains.gradle.plugin.idea-ext") version "1.4.1"
	id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
}

dependencies {
	val ktorVersion = libs.versions.ktor.get()
	implementation("io.ktor:ktor-client-cio-jvm:$ktorVersion")
	implementation("io.ktor:ktor-client-cio:$ktorVersion")
	implementation("io.ktor:ktor-client-core:$ktorVersion")
	implementation("io.ktor:ktor-client-logging:$ktorVersion")
	implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")

	implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.3")
	implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")

	implementation(kotlin("reflect"))
	implementation(kotlin("test"))
}

repositories {
	mavenCentral()
}

kotlin {
	compilerOptions {
		freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
	}
}

ktlint {
	version = libs.versions.ktlint
	outputToConsole = true
	coloredOutput = true
	ignoreFailures = true
}

godot {
	languages.set(setOf(GodotLanguage.KOTLIN))
	toolchain.kotlinVersion.set(libs.versions.kotlin)
	isGodotCoroutinesEnabled.set(true)
}

sourceSets.main {
	kotlin.srcDirs("app/src", "test/src")
}

idea.module.settings {
	packagePrefix["app/src"] = "app"
	packagePrefix["test/src"] = "test"
}

tasks.test {
	enabled = false
}

tasks.register<Exec>("godotTests") {
	description = "Run app tests in Godot"
	commandLine(
		providers.gradleProperty("godotExecutable").getOrElse("godot"),
		"--scene",
		"res://test/src/AppTests.tscn",
		"--headless",
	)
	dependsOn(tasks.build)
}
