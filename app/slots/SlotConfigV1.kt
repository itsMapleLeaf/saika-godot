package app.slots

import app.archipelago.types.GameName
import kotlinx.serialization.Serializable

@Serializable
data class SlotConfigV1(
	val name: String,
	val game: GameName,
)
