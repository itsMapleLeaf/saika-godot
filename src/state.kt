package app

import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.random.nextUInt

typealias EntityId = UInt

private fun randomId(): EntityId = Random.nextUInt()


@Serializable
class Server(
    val id: EntityId = randomId(),
    val name: String,
    val host: String,
    val port: Int,
    val password: String = "",
    val slots: MutableList<Slot> = mutableListOf(),
    var games: List<String> = listOf(),
)

@Serializable
class Slot(
    val id: EntityId = randomId(),
    val name: String,
    val game: String,
    val items: MutableMap<Item, Int> = mutableMapOf(),
    val locations: MutableList<Location> = mutableListOf(),
    val hints: MutableList<Hint> = mutableListOf(),
    val messages: MutableList<Message> = mutableListOf(),
)

@Serializable
class Item(
    val id: EntityId = randomId(),
    val name: String,
    val categories: MutableSet<ItemCategory> = mutableSetOf(),
)

enum class ItemCategory {
    Progression, Useful, Filler,
}

@Serializable
class Location(
    val id: EntityId = randomId(),
    val name: String,
)

@Serializable
class Hint(
    val id: EntityId = randomId(),
    val name: String,
)

@Serializable
class Message(
    val id: EntityId = randomId(),
    val sender: String,
    val text: String,
)
