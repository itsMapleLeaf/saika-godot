import godot.gradle.GodotLanguage
import org.jetbrains.gradle.ext.packagePrefix
import org.jetbrains.gradle.ext.settings

plugins {
	kotlin("jvm") version libs.versions.kotlin
	id("org.jetbrains.gradle.plugin.idea-ext") version "1.4.1"
	id("com.utopia-rise.godot-jvm") version "1.0.1"
	kotlin("plugin.serialization") version "2.4.21"
}

dependencies {
	implementation("io.ktor:ktor-client-cio-jvm:3.6.1")
	implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
	implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.3")
	implementation("io.ktor:ktor-client-core:3.6.1")
	implementation("io.ktor:ktor-client-cio:3.6.1")
	implementation("io.ktor:ktor-client-logging:3.6.1")
	implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.1")
	implementation(kotlin("reflect"))
}

repositories {
	mavenCentral()
}

godot {
	languages.set(setOf(GodotLanguage.KOTLIN, GodotLanguage.JAVA, GodotLanguage.SCALA))
	toolchain.kotlinVersion.set(libs.versions.kotlin)
	isGodotCoroutinesEnabled.set(true)
}

sourceSets.main {
	kotlin.srcDir("app")
}

idea.module.settings {
	packagePrefix["app"] = "app"
}

tasks.register<Exec>("run") {
	group = "app"
	description = "Builds the app and launches its main scene in Godot."
	dependsOn(tasks.named("build"))
	workingDir(layout.projectDirectory.asFile)
	executable = providers.gradleProperty("godotExecutable").getOrElse("godot")
	args("--path", workingDir.absolutePath)
}

tasks.register<Exec>("runDebug") {
	group = "app"
	description = "Build and launch the app with debugging."
	dependsOn(tasks.named("build"))
	workingDir(layout.projectDirectory.asFile)
	executable = providers.gradleProperty("godotExecutable").getOrElse("godot")
	args(
		"--jvm-wait-for-debugger",
		"--jvm-use-debug",
		"--jvm-debug-port=5005",
		"--path",
		workingDir.absolutePath,
	)
}
