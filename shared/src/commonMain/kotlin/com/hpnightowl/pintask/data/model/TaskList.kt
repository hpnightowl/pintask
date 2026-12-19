package com.hpnightowl.pintask.data.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

@Serializable
data class TaskList(
    val id: String,
    val name: String,
    @Serializable(with = ImmutableListSerializer::class)
    val tasks: ImmutableList<Task> = persistentListOf(),
    val isPinned: Boolean = false,
    val isQuickList: Boolean = false,
    val notificationPage: Int = 0,
    val lastModifiedAt: Long = 0L
)
