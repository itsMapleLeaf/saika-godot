package app.archipelago

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JSONMessagePart(
    val type: Type? = null,
    val text: String = "",
    val color: Color? = null,
    val flags: Int? = null,
    val player: Int? = null,
    val hintStatus: Int? = null,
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
        Color,
    }

    @Serializable
    enum class Color {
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
        ;

        val fromBackgroundColor
            get() = if (name.endsWith("Bg")) {
                valueOf(name.dropLast(2))
            } else {
                null
            }
    }
}
