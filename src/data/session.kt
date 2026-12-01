package app.data

import app.randomId
import godot.api.FileAccess
import godot.global.GD
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json


private const val SAVE_FILE_PATH = "user://session.json"

private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    prettyPrintIndent = "\t"
}


@Serializable
class Session(
    val servers: MutableList<Server> = mutableListOf()
) {
    fun addServer(server: Server) {
        servers.add(server)
    }

    fun removeServer(server: Server) {
        servers.remove(server)
    }

    fun save() {
        val file = FileAccess.open(SAVE_FILE_PATH, FileAccess.ModeFlags.WRITE)
            ?: return GD.printErr("Failed to open file: ${FileAccess.getOpenError()}")

        file.storeString(json.encodeToString(this))
        file.close()
    }

    companion object {
        fun fromFile(): Session {
            if (!FileAccess.fileExists(SAVE_FILE_PATH)) {
                return Session()
            }

            val file = FileAccess.open(SAVE_FILE_PATH, FileAccess.ModeFlags.READ)
            if (file == null) {
                GD.printErr("Failed to open file: ${FileAccess.getOpenError()}")
                return Session()
            }

            val content = file.getAsText()
            file.close()

            return json.decodeFromString(content)
        }
    }
}


@Serializable
class Server(
    val id: Int = randomId(),
    val name: String,
    val host: String,
    val port: Int,
    val password: String = "",
    val slots: MutableList<Slot> = mutableListOf(),
)

@Serializable
class Slot(
    val id: Int = randomId(),
    val name: String,
    val game: String,
    val items: MutableMap<Item, Int> = mutableMapOf(),
    val locations: MutableList<Location> = mutableListOf(),
    val hints: MutableList<Hint> = mutableListOf(),
    val messages: MutableList<Message> = mutableListOf(),
)

@Serializable
class Item(
    val id: Int = randomId(),
    val name: String,
    val categories: MutableSet<ItemCategory> = mutableSetOf(),
)

enum class ItemCategory {
    Progression, Useful, Filler,
}

@Serializable
class Location(
    val id: Int = randomId(),
    val name: String,
)

@Serializable
class Hint(
    val id: Int = randomId(),
    val name: String,
)

@Serializable
class Message(
    val id: Int = randomId(),
    val sender: String,
    val text: String,
)
