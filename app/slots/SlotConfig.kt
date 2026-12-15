package app.slots

import app.archipelago.GameName
import kotlinx.serialization.Serializable

@Serializable
data class SlotConfig(
	val name: String,
	val game: GameName,
)
