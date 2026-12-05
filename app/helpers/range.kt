package app.helpers

fun <T : Comparable<T>> ClosedRange<T>.ends() =
    start to endInclusive
