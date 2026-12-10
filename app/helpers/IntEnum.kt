package app.helpers

interface IntEnum {
    val value: Int
}

inline fun <reified E> intEnumValueOf(value: Int): E? where E : Enum<E>, E : IntEnum =
    enumValues<E>().firstOrNull { it.value == value }
