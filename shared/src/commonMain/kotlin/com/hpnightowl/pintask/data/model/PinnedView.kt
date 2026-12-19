package com.hpnightowl.pintask.data.model

import kotlin.math.ceil

/**
 * What a pinned list shows outside the app (the Android notification): open tasks only, most
 * urgent first. Ticking a task off there removes it; it stays in the list inside the app.
 */
fun TaskList.pinnedTasks(): List<Task> = tasks.filter { !it.isDone }.sortedBy { it.urgency().rank() }

/** Pages of [pinnedTasks] at [perPage] each; at least one, so an all-done list still renders. */
fun TaskList.pinnedPageCount(perPage: Int): Int = maxOf(1, ceil(pinnedTasks().size.toFloat() / perPage).toInt())
