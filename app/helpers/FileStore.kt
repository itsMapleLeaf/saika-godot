package app.helpers

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

class FileStore<Data>(
    val path: String,
    val json: Json = Json,
    private val serializer: KSerializer<Data>,
) {
    fun load(): Data = json.decodeFromString(serializer, loadTextFromFile(path))

    fun save(data: Data) {
        saveTextToFile(path, json.encodeToString(serializer, data))
    }
}
