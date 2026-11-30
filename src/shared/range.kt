package app.shared

fun <T : Comparable<T>> ClosedRange<T>.ends() =
    start to endInclusive
