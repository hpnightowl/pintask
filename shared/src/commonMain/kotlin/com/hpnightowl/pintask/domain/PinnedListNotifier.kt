package com.hpnightowl.pintask.domain

import com.hpnightowl.pintask.data.model.TaskList

/**
 * Mirrors pinned lists somewhere outside the app: the notification shade on Android. Platforms
 * with no such surface use [None].
 */
interface PinnedListNotifier {
    fun pin(list: TaskList)

    fun update(list: TaskList)

    fun unpin(listId: String)

    object None : PinnedListNotifier {
        override fun pin(list: TaskList) = Unit

        override fun update(list: TaskList) = Unit

        override fun unpin(listId: String) = Unit
    }
}
