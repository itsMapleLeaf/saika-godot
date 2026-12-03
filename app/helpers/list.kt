package app.helpers

fun <T> List<T>.getClamped(index: Int): T =
    get(index.clamp(0, lastIndex))
