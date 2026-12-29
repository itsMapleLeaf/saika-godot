package main.slots

import kotlinx.serialization.Serializable
import main.archipelago.GameName

@Serializable
data class SlotConfigV1(
	val name: String,
	val game: GameName,
)
