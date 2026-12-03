package app.helpers

import godot.api.FileAccess
import godot.core.Error
import godot.global.GD


fun withFile(
    path: String,
    modeFlags: FileAccess.ModeFlags,
    suppressNotFound: Boolean = true,
    block: (file: FileAccess) -> Unit,
) {
    val file = FileAccess.open(path, modeFlags)
    if (file != null) {
        block(file)
        file.close()
        return
    }

    val error = FileAccess.getOpenError()
    if (error == Error.FILE_NOT_FOUND && suppressNotFound) {
        return
    }

    GD.printErr("Failed to open $path with flags $modeFlags: $error")
}

fun saveTextToFile(
    @Suppress("SameParameterValue") filePath: String,
    content: String
) {
    withFile(filePath, FileAccess.ModeFlags.WRITE) { file ->
        file.storeString(content)
    }
}

fun loadTextFromFile(filePath: String): String {
    var content = ""
    withFileContent(filePath) { loadedContent ->
        content = loadedContent
    }
    return content
}

fun withFileContent(
    @Suppress("SameParameterValue") filePath: String,
    block: (content: String) -> Unit
) {
    withFile(filePath, FileAccess.ModeFlags.READ) { file ->
        block(file.getAsText())
    }
}

fun copyFile(sourcePath: String, destinationPath: String) {
    withFileContent(sourcePath) { sourceContent ->
        saveTextToFile(destinationPath, sourceContent)
    }
}
