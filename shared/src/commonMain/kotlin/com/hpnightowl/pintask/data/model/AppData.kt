package com.hpnightowl.pintask.data.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

@Serializable
data class AppData(
    val version: Int = 3,
    @Serializable(with = ImmutableListSerializer::class)
    val lists: ImmutableList<TaskList> = persistentListOf(),
    @Serializable(with = ImmutableListSerializer::class)
    val customLabels: ImmutableList<String> = persistentListOf()
)
