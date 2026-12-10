package app.archipelago

import godot.common.extensions.convertToTitleCase
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class HintStatus(val value: Int) {
    init {
        requireConstant()
    }

    val displayName
        get() = constant.name.convertToTitleCase()

    val constant
        get() = requireConstant()

    private fun requireConstant() =
        requireNotNull(constantsByValue[value]) {
            "Invalid value $value for ${HintStatus::class.simpleName}"
        }

    companion object {
        private val constantsByValue = Constant.entries.associateBy { it.value }
    }

    enum class Constant(val value: Int) {
        Unspecified(0),
        NoPriority(10),
        Avoid(20),
        Priority(30),
        Found(40),
    }
}
