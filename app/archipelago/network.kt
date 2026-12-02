package app.archipelago

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

object Archipelago {

    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
    @JsonClassDiscriminator("cmd")
    sealed class IncomingCommand {

        @Serializable
        @SerialName("RoomInfo")
        data class RoomInfo(
            val password: Boolean,
            val games: List<String>,
            val tags: List<String>,
            val version: Version,
            val generatorVersion: Version,
            val permissions: Map<String, Int>,
            val hintCost: Int,
            val locationCheckPoints: Int,
            val datapackageChecksums: Map<String, String>,
            val seedName: String,
            val time: Double,
        ) : IncomingCommand()

    }

    @Serializable
    data class Version(
        val major: Int,
        val minor: Int,
        val build: Int,
    )
}
