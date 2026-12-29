package main.archipelago

import godot.common.extensions.convertToTitleCase
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NetworkPlayer(
	val name: String,
	val alias: String,
	val slot: Int,
	val team: Int,
)

@Serializable
data class NetworkSlot(
	val name: String,
	val game: GameName,
	val type: NetworkSlotType,
	val groupMembers: List<Int>,
)

@Serializable
@JvmInline
value class NetworkSlotType(
	val id: Int,
) {
	companion object {
		val Spectator = NetworkSlotType(0)
		val Player = NetworkSlotType(1)
		val Group = NetworkSlotType(2)
	}
}

@Serializable
data class NetworkItem(
	@SerialName("item") val itemId: ItemId,
	val location: Int,
	val player: Int,
	val flags: Int,
)

@Serializable
data class Version(
	val major: Int,
	val minor: Int,
	val build: Int,
) {
	// declared here so the AP server can correctly parse this as a `Version` object
	val `class` = "Version"
}

@Serializable
@JvmInline
value class ClientStatus private constructor(
	val value: Int,
) {
	companion object {
		val Unknown = ClientStatus(0)
		val Connected = ClientStatus(5)
		val Ready = ClientStatus(10)
		val Playing = ClientStatus(20)
		val Goal = ClientStatus(30)
	}
}

@Serializable
@JvmInline
value class ClientTag(
	val string: String,
) {
	companion object {
		// Signifies that this client is a reference client, its usefulness is mostly in debugging
		// to compare client behaviours more easily.
		val AP = ClientTag("AP")

		// Client participates in the DeathLink mechanic, therefore will send and receive DeathLink
		// bounce packets.
		val DeathLink = ClientTag("DeathLink")

		// Indicates the client is a hint game, made to send hints instead of locations. Special
		// join/leave message, game is optional.
		val HintGame = ClientTag("HintGame")

		// Indicates the client is a tracker, made to track instead of sending locations. Special
		// join/leave message, game is optional.
		val Tracker = ClientTag("Tracker")

		// Indicates the client is a basic client, made to chat instead of sending locations.
		// Special join/leave message, game is optional.
		val TextOnly = ClientTag("TextOnly")

		// Indicates the client does not want to receive text messages, improving performance if not
		// needed.
		val NoText = ClientTag("NoText")
	}
}

@Serializable
@JvmInline
value class HintStatus(
	val value: Int,
) {
	init {
		requireConstant()
	}

	val displayName
		get() = constant.name.convertToTitleCase()

	val constant
		get() = requireConstant()

	private fun requireConstant() =
		requireNotNull(constantsByValue[value]) {
			"Invalid value $value for ${HintStatus::class.simpleName}"
		}

	companion object {
		private val constantsByValue = Constant.entries.associateBy { it.value }
	}

	enum class Constant(
		val value: Int,
	) {
		Unspecified(0),
		NoPriority(10),
		Avoid(20),
		Priority(30),
		Found(40),
	}
}

@Serializable
@JvmInline
value class ItemsHandling private constructor(
	val bits: Int,
) {
	companion object {
		/** No ReceivedItems is sent to you, ever. */
		val None = ItemsHandling(0)

		/** Indicates you get items sent from other worlds. */
		val FromOtherWorlds = ItemsHandling(0b001)

		/**
		 * Indicates you get items sent from your own world. Requires
		 * [FromOtherWorlds].
		 */
		val FromOwnWorld = ItemsHandling(0b010 and FromOtherWorlds.bits)

		/**
		 * Indicates you get your starting inventory sent. Requires
		 * [FromOtherWorlds].
		 */
		val StartingInventory = ItemsHandling(0b100 and FromOtherWorlds.bits)

		val All = ItemsHandling(0b111)
	}
}
