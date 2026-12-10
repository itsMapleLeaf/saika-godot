package app.archipelago

import godot.global.GD
import kotlinx.io.files.Path
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File
import kotlin.uuid.Uuid

private val cachedId by lazy { resolvePlayerUuid() }

fun getArchipelagoCachedPlayerId() = cachedId

@OptIn(ExperimentalSerializationApi::class)
private fun resolvePlayerUuid(): String {
    val filePath = Path(getArchipelagoCacheFolder(), "common.json")
    val file = File(filePath.toString())

    @Serializable data class CommonData(val uuid: String)

    return if (file.exists()) {
        val data = Json.decodeFromStream<CommonData>(file.inputStream())
        data.uuid
    } else {
        val newUuid = Uuid.random().toString()
        try {
            Json.encodeToStream(CommonData(newUuid), file.outputStream())
        } catch (e: Exception) {
            GD.pushWarning("(non-fatal) Failed to save new UUID: $e")
        }
        newUuid
    }
}

private fun getArchipelagoCacheFolder(): String {
    val systemName = System.getProperty("os.name").lowercase()
    val env = System.getenv()

    return when {
        systemName.contains("windows") -> {
            "${env["LOCALAPPDATA"]}/Archipelago/Cache"
        }

        systemName.contains("mac") -> {
            "${env["HOME"]}/Library/Caches/Archipelago"
        }

        else -> {
            "${env["HOME"]}/.cache/Archipelago"
        }
    }
}
