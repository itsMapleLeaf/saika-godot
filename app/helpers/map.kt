package app.helpers


fun <K, V> Map<K, V>.invert(): Map<V, K> =
    map { (k, v) -> v to k }.toMap()
