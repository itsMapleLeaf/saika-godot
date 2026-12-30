package app.helpers

import godot.global.GD
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.net.URI
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract
import kotlin.math.roundToInt
import kotlin.properties.Delegates
import kotlin.random.Random

fun <T> List<T>.getClamped(index: Int): T = get(index.clamp(0, lastIndex))

fun <K, V> Map<K, V>.invert(): Map<V, K> = map { [k, v] -> v to k }.toMap()

fun Int.clamp(
	min: Int,
	max: Int,
) = when {
	this < min -> min
	this > max -> max
	else -> this
}

fun Int.weightBetween(
	min: Int,
	max: Int,
): Double = GD.inverseLerp(min.toDouble(), max.toDouble(), this.toDouble())

fun Number.asPercent() = toDouble().times(100).roundToInt()

fun ClosedFloatingPointRange<Double>.random() =
	Random.nextDouble(start, endInclusive)

fun joinLines(vararg lines: String) = lines.joinToString("\n")

fun ClosedFloatingPointRange<Double>.formatPercentRange() =
	"${start.asPercent()}-${endInclusive.asPercent()}%"

class URISerializer : KSerializer<URI> {
	override val descriptor =
		PrimitiveSerialDescriptor("java.net.URI", PrimitiveKind.STRING)

	override fun serialize(
		encoder: Encoder,
		value: URI,
	) {
		encoder.encodeString(value.toString())
	}

	override fun deserialize(decoder: Decoder): URI = URI(decoder.decodeString())
}

fun isValidUri(text: String) =
	try {
		URI(text)
		true
	} catch (_: Exception) {
		false
	}

/**
 * Extension version of [requireNotNull]
 */
@OptIn(ExperimentalContracts::class)
fun <T> T?.requireNotNull(lazyMessage: (() -> String)? = null): T {
	contract {
		returns() implies (this@requireNotNull != null)
	}

	return if (lazyMessage != null) {
		requireNotNull(this, lazyMessage)
	} else {
		requireNotNull(this)
	}
}

/**
 * Extension version of [checkNotNull]
 */
@OptIn(ExperimentalContracts::class)
fun <T> T?.checkNotNull(lazyMessage: (() -> String)? = null): T {
	contract {
		returns() implies (this@checkNotNull != null)
	}

	return if (lazyMessage != null) {
		checkNotNull(this, lazyMessage)
	} else {
		checkNotNull(this)
	}
}

/**
 * Simpler version of [Delegates.observable]
 */
fun <T> observed(
	initialValue: T,
	onChange: (newValue: T) -> Unit,
) = Delegates.observable(initialValue) { _, _, newValue -> onChange(newValue) }

fun String.removeWhiteSpace() = replace(Regex("""\s+"""), "")

fun Flow<Boolean>.mapNot() = map { !it }
