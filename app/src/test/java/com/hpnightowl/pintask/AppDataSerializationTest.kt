package com.hpnightowl.pintask

import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * `AppData` moved from `List` to `ImmutableList` so Compose can infer the model as stable. That
 * type is persisted to DataStore and is the plaintext inside `.ptbk` backups, so the encoding
 * must not have changed at all — these tests pin the wire format against the exact JSON the
 * previous `List`-based model produced.
 *
 * The expected-JSON vectors are kept verbatim on one line each: they are the contract being
 * pinned, and wrapping them would make a mismatch harder to read in a diff.
 */
@Suppress("ktlint:standard:max-line-length")
class AppDataSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val sample = AppData(
        version = 3,
        lists = persistentListOf(
            TaskList(
                id = "list-1",
                name = "Groceries",
                tasks = persistentListOf(
                    Task(id = "t1", text = "Milk"),
                    Task(id = "t2", text = "Bread", isDone = true, dueDate = 1735689600000L)
                ),
                isPinned = true,
                lastModifiedAt = 1735689600000L
            )
        ),
        customLabels = persistentListOf("Work", "Home")
    )

    /** ImmutableList must encode as a plain JSON array, not as an object or a wrapper. */
    @Test
    fun `encodes exactly as the previous List-based model did`() {
        val expected = """
            {"version":3,"lists":[{"id":"list-1","name":"Groceries","tasks":[
            {"id":"t1","text":"Milk","isDone":false,"priority":"MEDIUM","label":"","dueDate":null,"repeat":"NONE","repeatDays":0},
            {"id":"t2","text":"Bread","isDone":true,"priority":"MEDIUM","label":"","dueDate":1735689600000,"repeat":"NONE","repeatDays":0}
            ],"isPinned":true,"isQuickList":false,"notificationPage":0,"lastModifiedAt":1735689600000}],
            "customLabels":["Work","Home"]}
        """.trimIndent().replace("\n", "")

        assertEquals(expected, json.encodeToString(sample))
    }

    @Test
    fun `round trips`() {
        assertEquals(sample, json.decodeFromString<AppData>(json.encodeToString(sample)))
    }

    /** A backup written by an older version decodes into the immutable model unchanged. */
    @Test
    fun `decodes JSON written by the List-based model`() {
        val legacy = """
            {"version":3,"lists":[{"id":"list-1","name":"Groceries",
            "tasks":[{"id":"t1","text":"Milk","isDone":false,"priority":"MEDIUM","label":"",
            "dueDate":null,"repeat":"NONE","repeatDays":0}],
            "isPinned":true,"isQuickList":false,"notificationPage":0,"lastModifiedAt":1735689600000}],
            "customLabels":["Work","Home"]}
        """.trimIndent().replace("\n", "")

        val decoded = json.decodeFromString<AppData>(legacy)

        assertEquals(1, decoded.lists.size)
        assertEquals("Groceries", decoded.lists[0].name)
        assertEquals(1, decoded.lists[0].tasks.size)
        assertEquals("Milk", decoded.lists[0].tasks[0].text)
        assertEquals(listOf("Work", "Home"), decoded.customLabels.toList())
    }

    /** Defaults must still be empty collections, not nulls, for a v2 backup missing fields. */
    @Test
    fun `decodes a minimal document using defaults`() {
        val decoded = json.decodeFromString<AppData>("""{"version":2}""")

        assertEquals(2, decoded.version)
        assertEquals(0, decoded.lists.size)
        assertEquals(0, decoded.customLabels.size)
    }
}
