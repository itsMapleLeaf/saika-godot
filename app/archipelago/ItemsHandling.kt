package app.archipelago

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(ItemsHandling.Serializer::class)
enum class ItemsHandling(
    val fromOtherWorlds: Boolean,
    val fromOwnWorld: Boolean,
    val startingInventory: Boolean,
) {
    None(false, false, false),
    FromOtherWorlds(true, false, false),
    FromOwnWorld(true, true, false),
    StartingInventory(true, false, true),
    All(true, true, true);

    val bits: Int
        get() {
            var result = 0
            if (fromOtherWorlds) result = result or 0b001
            if (fromOwnWorld) result = result or 0b010
            if (startingInventory) result = result or 0b100
            return result
        }

    companion object {
        fun fromBits(bits: Int): ItemsHandling {
            return entries.find { it.bits == bits }
                ?: error("Invalid ItemsHandling bits: 0b${bits.toString(2)}")
        }
    }

    object Serializer : KSerializer<ItemsHandling> {
        override val descriptor =
            PrimitiveSerialDescriptor(
                "archipelago.ItemsHandling",
                PrimitiveKind.INT,
            )

        override fun serialize(encoder: Encoder, value: ItemsHandling) {
            encoder.encodeInt(value.bits)
        }

        override fun deserialize(decoder: Decoder): ItemsHandling {
            return ItemsHandling.fromBits(decoder.decodeInt())
        }
    }
}
