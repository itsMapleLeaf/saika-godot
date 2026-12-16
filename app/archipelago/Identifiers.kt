package app.archipelago

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class Team(
	val int: Int,
)

fun Int.asTeam(): Team = Team(this)

fun String.parseTeam(): Team? = toIntOrNull()?.asTeam()

@Serializable
@JvmInline
value class Slot(
	val int: Int,
)

fun Int.asSlot(): Slot = Slot(this)

fun String.parseSlot(): Slot? = toIntOrNull()?.asSlot()

@Serializable
@JvmInline
value class GameName(
	val string: String,
) : CharSequence by string,
	Comparable<GameName> {
	override fun compareTo(other: GameName): Int = string.compareTo(other.string)
}

@Serializable
@JvmInline
value class ItemId(
	val int: Int,
)

fun Int.asItemId(): ItemId = ItemId(this)

fun String.parseItemId(): ItemId? = toIntOrNull()?.asItemId()

@Serializable
@JvmInline
value class LocationId(
	val int: Int,
)

fun Int.asLocationId(): LocationId = LocationId(this)

fun String.parseLocationId(): LocationId? = toIntOrNull()?.asLocationId()
