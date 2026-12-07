package app.archipelago

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class HintStatus private constructor(val value: Int) {
	val name
		get() = when (value) {
			10 -> ::NoPriority.name
			20 -> ::Avoid.name
			30 -> ::Priority.name
			40 -> ::Found.name
			else -> ::Unspecified.name
		}

	companion object {
		val Unspecified = HintStatus(0)
		val NoPriority = HintStatus(10)
		val Avoid = HintStatus(20)
		val Priority = HintStatus(30)
		val Found = HintStatus(40)
	}
}

val HintStatus?.name
	get() = this?.name ?: HintStatus.Unspecified.name
