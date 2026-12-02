package app.archipelago

import app.Server
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonNamingStrategy

object Network {

    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
    @JsonClassDiscriminator("cmd")
    sealed class IncomingCommand {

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
        ) : IncomingCommand()

    }

    @Serializable
    data class Version(
        val major: Int,
        val minor: Int,
        val build: Int,
    )
}


private val json = Json {
    namingStrategy = JsonNamingStrategy.SnakeCase
    ignoreUnknownKeys = true
}

private val client = HttpClient(CIO) {
    install(WebSockets) {
        pingIntervalMillis = 20_000
        contentConverter = KotlinxWebsocketSerializationConverter(json)
    }
}

private val Server.url
    get(): String {
        val protocol = when (host) {
            "localhost", "127.0.0.1", "::1" -> "ws"
            else -> "wss"
        }
        return "$protocol://${host}:${port}"
    }

//suspend fun startServerConnection(session: Session, server: Server) {
//    client.webSocket(server.url) {
//        GD.print("Connected")
//
//        while (true) {
//            val commands = receiveDeserialized<List<Network.IncomingCommand>>()
//            for (command in commands) {
//                GD.print("Received command: $command")
//                when (command) {
//                    is Network.IncomingCommand.RoomInfo -> {
//                        server.games = command.games
//                        session.save()
//                    }
//                }
//            }
//        }
//    }
//    client.close()
//}
