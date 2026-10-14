package com.hpnightowl.pintask.wear.data

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
data class WearTask(
    val id: String,
    val text: String,
    val isDone: Boolean = false,
    val priority: String = "MEDIUM",
    val label: String = "",
    val dueDate: Long? = null
)

@Serializable
data class WearList(
    val id: String,
    val name: String,
    @Serializable(with = ImmutableListSerializer::class)
    val tasks: ImmutableList<WearTask> = persistentListOf(),
    val isPinned: Boolean = false
)

@Serializable
data class WearAppData(
    @Serializable(with = ImmutableListSerializer::class)
    val lists: ImmutableList<WearList> = persistentListOf()
)

fun WearTask.isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
    val due = dueDate ?: return false
    return !isDone && due < nowMillis
}

/**
 * Encodes [ImmutableList] exactly as a plain JSON array, so the wire format the phone sends is
 * unchanged. The model uses ImmutableList so Compose can infer these classes as stable.
 */
class ImmutableListSerializer<T>(elementSerializer: KSerializer<T>) : KSerializer<ImmutableList<T>> {
    private val delegate = ListSerializer(elementSerializer)

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: ImmutableList<T>) = delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): ImmutableList<T> = delegate.deserialize(decoder).toImmutableList()
}
