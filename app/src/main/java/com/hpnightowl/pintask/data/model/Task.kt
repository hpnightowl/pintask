package com.hpnightowl.pintask.data.model

import kotlinx.serialization.Serializable

enum class Priority { LOW, MEDIUM, HIGH }

@Serializable
data class Task(
    val id: String,
    val text: String,
    val isDone: Boolean = false,
    val priority: String = "MEDIUM",
    val label: String = "",
    val dueDate: Long? = null,
    val repeat: String = "NONE",
    val repeatDays: Int = RepeatDays.NONE
) {
    /** [priority] is stored as a String for forward compatibility; this parses it. */
    fun priorityOrDefault(): Priority = runCatching { Priority.valueOf(priority) }.getOrDefault(Priority.MEDIUM)
}
