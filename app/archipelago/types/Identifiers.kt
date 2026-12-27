package app.archipelago.types

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class TeamNumber(
	val number: Int,
)

fun Int.asTeamNumber(): TeamNumber = TeamNumber(this)

fun String.parseTeamNumber(): TeamNumber? = toIntOrNull()?.asTeamNumber()

@Serializable
@JvmInline
value class SlotNumber(
	val number: Int,
)

fun Int.asSlotNumber(): SlotNumber = SlotNumber(this)

fun String.parseSlotNumber(): SlotNumber? = toIntOrNull()?.asSlotNumber()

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
