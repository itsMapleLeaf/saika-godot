package app.archipelago

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("PrintJSON")
data class PrintJSONPacket(
	val data: List<PrintJSONPart>,
	val type: PrintJSONType = PrintJSONType.Chat,
	val receiving: SlotNumber? = null,
	val item: NetworkItem? = null,
	val found: Boolean? = null,
	val team: TeamNumber? = null,
	val slot: SlotNumber? = null,
	val message: String? = null,
	val tags: List<ClientTag>? = null,
	val countdown: Int? = null,
) : IncomingPacket

enum class PrintJSONType {
	// A player received an item.
	ItemSend,

	// A player used the !getitem command.
	ItemCheat,

	// A player hinted.
	Hint,

	// A player connected.
	Join,

	// A player disconnected.
	Part,

	// A player sent a chat message.
	Chat,

	// The server broadcasted a message.
	ServerChat,

	// The client has triggered a tutorial message, such as when first connecting.
	Tutorial,

	// A player changed their tags.
	TagsChanged,

	// Someone (usually the client) entered an ! command.
	CommandResult,

	// The client entered an !admin command.
	AdminCommandResult,

	// A player reached their goal.
	Goal,

	// A player released the remaining items in their world.
	Release,

	// A player collected the remaining items for their world.
	Collect,

	// The current server countdown has progressed.
	Countdown,
}

@Serializable
data class PrintJSONPart(
	val text: String = "",
	val type: Type = Type.Text,
	@SerialName("color") val style: Style? = null,
	val flags: Int? = null,
	val player: Int? = null,
	val hintStatus: HintStatus? = null,
) {
	@Serializable
	enum class Type {
		@SerialName("text")
		Text,

		@SerialName("player_id")
		PlayerId,

		@SerialName("player_name")
		PlayerName,

		@SerialName("item_id")
		ItemId,

		@SerialName("item_name")
		ItemName,

		@SerialName("location_id")
		LocationId,

		@SerialName("location_name")
		LocationName,

		@SerialName("entrance_name")
		EntranceName,

		@SerialName("hint_status")
		HintStatus,

		@SerialName("color")
		Style,
	}

	@Serializable
	enum class Style {
		@SerialName("bold")
		Bold,

		@SerialName("underline")
		Underline,

		@SerialName("black")
		Black,

		@SerialName("red")
		Red,

		@SerialName("green")
		Green,

		@SerialName("yellow")
		Yellow,

		@SerialName("blue")
		Blue,

		@SerialName("magenta")
		Magenta,

		@SerialName("cyan")
		Cyan,

		@SerialName("white")
		White,

		@SerialName("black_bg")
		BlackBg,

		@SerialName("red_bg")
		RedBg,

		@SerialName("green_bg")
		GreenBg,

		@SerialName("yellow_bg")
		YellowBg,

		@SerialName("blue_bg")
		BlueBg,

		@SerialName("magenta_bg")
		MagentaBg,

		@SerialName("cyan_bg")
		CyanBg,

		@SerialName("white_bg")
		WhiteBg,
	}
}
