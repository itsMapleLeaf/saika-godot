package main.helpers

import godot.api.FileAccess
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

interface FileStore<Data> {
	fun load(): Data?

	fun save(data: Data)
}

class JsonFileAccessStore<Data>(
	val path: String,
	val json: Json = Json,
	private val serializer: KSerializer<Data>,
) : FileStore<Data> {
	override fun load(): Data? {
		if (!FileAccess.fileExists(path)) {
			return null
		}

		return json.decodeFromString(
			serializer,
			FileAccess.loadTextFromFile(path),
		)
	}

	override fun save(data: Data) {
		FileAccess.saveTextToFile(path, json.encodeToString(serializer, data))
	}
}
