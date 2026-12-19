package com.hpnightowl.pintask.data.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Serializes [ImmutableList] exactly as a plain JSON array.
 *
 * The model uses `ImmutableList` so the Compose compiler can prove the data classes holding it
 * are stable — `kotlin.collections.List` is an interface that could be a `MutableList`, so it is
 * inferred unstable, and that propagates to every type containing one.
 *
 * Everything here delegates to [ListSerializer], so the encoded form is identical to what a
 * plain `List` produced. That matters: `AppData` is persisted to DataStore and is the plaintext
 * inside the `.ptbk` backup format, and old backups must keep restoring. `BackupCryptoTest` and
 * `AppDataSerializationTest` pin that.
 */
class ImmutableListSerializer<T>(elementSerializer: KSerializer<T>) : KSerializer<ImmutableList<T>> {
    private val delegate = ListSerializer(elementSerializer)

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: ImmutableList<T>) = delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): ImmutableList<T> = delegate.deserialize(decoder).toImmutableList()
}
