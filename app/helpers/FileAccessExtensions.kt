package app.helpers

import godot.api.FileAccess
import godot.core.Error

data class FileAccessException(
    val path: String,
    val modeFlags: FileAccess.ModeFlags,
    val error: Error,
) : Exception(error.name)

fun Exception.isFileAccessExceptionOf(expectedError: Error) =
    this is FileAccessException && error == expectedError

fun <Result> withFile(
    path: String,
    modeFlags: FileAccess.ModeFlags,
    block: (file: FileAccess) -> Result,
): Result {
    val file =
        FileAccess.open(path, modeFlags)
            ?: throw FileAccessException(path, modeFlags, FileAccess.getOpenError())

    return try {
        block(file)
    } finally {
        file.close()
    }
}

fun saveTextToFile(filePath: String, content: String) {
    withFile(filePath, FileAccess.ModeFlags.WRITE) { file ->
        file.storeString(content)
    }
}

fun loadTextFromFile(filePath: String): String =
    withFile(filePath, FileAccess.ModeFlags.READ) { file ->
        val content = file.getAsText()

        //		val error = FileAccess.getOpenError()
        //		if (error != Error.OK) {
        //			throw FileAccessException(filePath, FileAccess.ModeFlags.READ,
        // FileAccess.getOpenError())
        //		}

        content
    }
