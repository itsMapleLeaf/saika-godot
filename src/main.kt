@file:OptIn(ExperimentalSerializationApi::class)

package app

import app.components.NewServerButton
import app.components.ServerTab
import app.data.Server
import app.data.Session
import app.shared.ensureNodeAs
import app.shared.lazyNode
import app.shared.loadSceneAs
import app.shared.mapToChildren
import godot.annotation.Script
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonNamingStrategy
import kotlin.random.Random

fun randomId() = Random.nextInt()

@Script
class Main : Node() {
    val session = Session.fromFile()

    val serverTabScene = loadSceneAs<ServerTab>("res://src/components/server_tab.tscn")

    val serverListNode by lazy { ensureNodeAs<Control>("%ServerList") }
    val newServerButton by lazyNode<NewServerButton>("%NewServerButton")

    override fun _ready() {
        newServerButton.submit.connectLambda { submission ->
            addServer(
                Server(
                    name = submission.alias,
                    host = submission.host,
                    port = submission.port,
                    password = submission.password,
                )
            )
        }

        render()
    }

    fun addServer(server: Server) {
        session.addServer(server)
        session.save()
        render()
    }

    fun render() {
        serverListNode.mapToChildren(session.servers) { server ->
            serverTabScene.instantiate().also { it.render(server) }
        }
    }

    fun connect() {
        val client = HttpClient(CIO) {
            install(WebSockets) {
                pingIntervalMillis = 20_000
            }
        }

        val json = Json {
            namingStrategy = JsonNamingStrategy.SnakeCase
            ignoreUnknownKeys = true
        }

        launch {
            client.webSocket("ws://localhost:38281") {
                GD.print("Connected")

                while (true) {
                    val frame = incoming.receive() as? Frame.Text ?: continue
                    val data = frame.readText()
                    GD.print("Message data: $data")

                    val commands = try {
                        json.decodeFromString<List<AP.IncomingCommand>>(data)
                    } catch (e: Exception) {
                        GD.printErr("Decode failure: ", e)
                        continue
                    }

                    for (command in commands) {
                        GD.print(command)
                    }
                }
            }
            client.close()
        }
    }
}


object AP {

    @Serializable
    @JsonClassDiscriminator("cmd")
    sealed class IncomingCommand(val cmd: String) {

        @Serializable
        @SerialName("RoomInfo")
        data class RoomInfo(
            val password: Boolean,
            val games: List<String>,
            val tags: List<String>,
            val version: Version,
            val generatorVersion: Version,
            val permissions: Map<String, Int>,
            val hintCost: Int,
            val locationCheckPoints: Int,
            val datapackageChecksums: Map<String, String>,
            val seedName: String,
            val time: Double,
        ) : IncomingCommand("RoomInfo")

    }

    @Serializable
    data class Version(
        val major: Int,
        val minor: Int,
        val build: Int,
    )
}
