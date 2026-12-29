package main.helpers

import godot.api.FileAccess
import godot.core.Error

data class FileAccessException(
	val path: String,
	val modeFlags: FileAccess.ModeFlags,
	val error: Error,
) : Exception(error.name)

fun Exception.isFileAccessExceptionOf(expectedError: Error) =
	this is FileAccessException && error == expectedError

@Suppress("UnusedReceiverParameter", "RemoveRedundantQualifierName")
companion fun <Result> FileAccess.withFile(
	path: String,
	modeFlags: FileAccess.ModeFlags,
	block: (file: FileAccess) -> Result,
): Result {
	val file =
		FileAccess.open(path, modeFlags)
			?: throw FileAccessException(
				path,
				modeFlags,
				FileAccess.getOpenError(),
			)

	return try {
		block(file)
	} finally {
		file.close()
	}
}

@Suppress("UnusedReceiverParameter")
companion fun FileAccess.saveTextToFile(
	filePath: String,
	content: String,
) {
	withFile(filePath, ModeFlags.WRITE) { file ->
		file.storeString(content)
	}
}

@Suppress("UnusedReceiverParameter")
companion fun FileAccess.loadTextFromFile(filePath: String): String =
	withFile(filePath, ModeFlags.READ) { file ->
		file.getAsText()
	}
