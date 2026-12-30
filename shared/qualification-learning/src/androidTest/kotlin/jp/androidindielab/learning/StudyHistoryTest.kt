package jp.androidindielab.learning

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyHistoryTest {
    private val ids = setOf("first", "second", "five", "blank") + (0..5).map { "broken-$it" }
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val legacyName = "history-test-legacy-${UUID.randomUUID()}.db"
    private val freshName = "history-test-fresh-${UUID.randomUUID()}.db"
    private val legacyAttempts = listOf(
        LegacyRow(3, Attempt("water", "first", true, 300L)),
        LegacyRow(10, Attempt("energy", "first", true, 200L)),
        LegacyRow(24, Attempt("water", "second", false, 100L)),
        LegacyRow(51, Attempt("energy", "second", false, 50L)),
    )

    @After
    fun deleteTestDatabases() {
        context.deleteDatabase(legacyName)
        context.deleteDatabase(freshName)
    }

    @Test
    fun migratesRealVersionOneRowsAndKeepsIdsOrderAndIndex() {
        createVersionOne()
        val originalIndex = openLegacy().use { indexSchema(it) }

        StudyHistory(context, legacyName).withHistory { history ->
            assertEquals(legacyAttemptsFor("water"), history.forQualification("water"))
            assertEquals(legacyAttemptsFor("energy"), history.forQualification("energy"))
            val migrated = history.readableDatabase
            assertEquals(2, migrated.version)
            assertEquals(legacyAttempts, storedRows(migrated))
            assertEquals(originalIndex, indexSchema(migrated))
            assertEquals(
                listOf(listOf("blank_result", "TEXT", "0", null, "0")),
                schemaRows(migrated, "PRAGMA table_info(attempts)").filter { it[1] == "blank_result" }.map { it.drop(1) },
            )
            migrated.rawQuery("SELECT count(*) FROM attempts WHERE blank_result IS NOT NULL", null).use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }

            StudyHistory(context, freshName).withHistory { fresh ->
                val created = fresh.readableDatabase
                assertEquals(2, created.version)
                assertEquals(schemaRows(created, "PRAGMA table_info(attempts)"), schemaRows(migrated, "PRAGMA table_info(attempts)"))
                assertEquals(indexSchema(created), indexSchema(migrated))
            }
        }
    }

    @Test
    fun rollsBackColumnAdditionAndRetainsVersionOneAndHistoryWhenUpgradeFails() {
        createVersionOne()
        val originalSchema = openLegacy().use { schemaRows(it, "PRAGMA table_info(attempts)") }
        val failingHistory = object : StudyHistory(context, legacyName) {
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
                super.onUpgrade(db, oldVersion, newVersion)
                throw SQLiteException("Simulated failure after adding blank_result")
            }
        }
        failingHistory.withHistory {
            val failure = assertThrows(SQLiteException::class.java) { it.writableDatabase }
            assertEquals("Simulated failure after adding blank_result", failure.message)
        }

        openLegacy().use { db ->
            assertEquals(1, db.version)
            assertEquals(legacyAttempts, storedRows(db))
            assertEquals(originalSchema, schemaRows(db, "PRAGMA table_info(attempts)"))
        }
        StudyHistory(context, legacyName).withHistory { history ->
            assertEquals(legacyAttemptsFor("water"), history.forQualification("water"))
        }
    }

    @Test
    fun refusesUnsupportedVersionWithoutRecreatingHistory() {
        createVersionOne()
        openLegacy().use { it.version = 3 }

        StudyHistory(context, legacyName).withHistory { history ->
            assertThrows(SQLiteException::class.java) { history.writableDatabase }
        }
        openLegacy().use { db ->
            assertEquals(3, db.version)
            assertEquals(legacyAttempts, storedRows(db))
        }
    }

    @Test
    fun storesFiveChoiceAndBlankAttemptsAndReadsThemBackAfterReopening() {
        val fiveChoice = Attempt("water", "five", true, 123L)
        val max = Long.MAX_VALUE
        val partial = BlankResult.Scored(listOf(BlankAnswer(1, "a", "a"), BlankAnswer(max, null, "b")))
        val full = BlankResult.Scored(listOf(BlankAnswer(1, "a", "a"), BlankAnswer(max, "b", "b")))
        val partialAttempt = Attempt("water", "blank", false, 124L, partial)
        val fullAttempt = Attempt("water", "blank", true, 125L, full)
        StudyHistory(context, freshName).withHistory { history ->
            history.save(fiveChoice)
            history.save(partialAttempt)
            history.save(fullAttempt)
            history.readableDatabase.rawQuery("SELECT blank_result FROM attempts ORDER BY id", null).use {
                assertEquals(3, it.count)
                assertTrue(it.moveToFirst())
                assertNull(it.getString(0))
                assertTrue(it.moveToNext())
                val json = JSONObject(it.getString(0))
                assertEquals(1, json.getInt("correctCount"))
                assertEquals(2, json.getInt("totalCount"))
                val unanswered = json.getJSONArray("answers").getJSONObject(1)
                assertEquals(max, unanswered.getLong("number"))
                assertEquals(JSONObject.NULL, unanswered.get("selectedOptionId"))
                assertEquals("b", unanswered.getString("correctOptionId"))
                assertEquals(false, unanswered.getBoolean("isCorrect"))
            }
        }
        StudyHistory(context, freshName).withHistory { history ->
            val attempts = history.forQualification("water")
            assertEquals(listOf(fullAttempt, partialAttempt, fiveChoice), attempts)
            assertEquals(HistorySummary(4, 5, 0), history.summarize("water", ids).scores)
        }
    }

    @Test
    fun keepsUnreadableRowsInHistoryAndExcludesTheirScores() {
        val fiveChoice = Attempt("water", "five", false, 123L)
        val score = BlankResult.Scored(listOf(BlankAnswer(1, "a", "a")))
        val blank = Attempt("water", "blank", true, 124L, score)
        StudyHistory(context, freshName).withHistory { history ->
            history.save(fiveChoice)
            history.save(blank)
            val corrupt = listOf(
                "{broken",
                JSONObject(score.toJson()).put("totalCount", 3).toString(),
                JSONObject(score.toJson()).put("correctCount", "1").toString(),
                score.toJson() + "{}",
                score.toJson().replace('"', '\''),
                byteArrayOf(1, 2, 3),
            )
            val db = history.writableDatabase
            for ((index, value) in corrupt.withIndex()) {
                db.execSQL(
                    "INSERT INTO attempts (qualification_id, question_id, is_correct, answered_at, blank_result) VALUES (?, ?, ?, ?, ?)",
                    arrayOf("water", "broken-$index", 1, 125L, value),
                )
            }

            val attempts = history.forQualification("water")
            assertEquals(
                corrupt.indices.reversed().map { Attempt("water", "broken-$it", true, 125L, BlankResult.Unreadable) } +
                    listOf(blank, fiveChoice),
                attempts,
            )
            assertEquals(HistorySummary(1, 2, corrupt.size), history.summarize("water", ids).scores)
        }
    }

    private fun StudyHistory.forQualification(id: String) = page(id, ids, Long.MAX_VALUE).map { it.attempt }

    @Test
    fun pagesByIdAndKeepsOriginalScoresAcrossNewInserts() {
        StudyHistory(context, freshName).withHistory { history ->
            val expected = (1L..103L).map { Attempt("water", "five", it % 2 == 0L, it) }
            expected.forEach(history::save)
            val snapshot = history.summarize("water", ids)
            assertEquals(103, snapshot.count)
            assertEquals(HistorySummary(51, 103, 0), snapshot.scores)
            val first = history.page("water", ids, snapshot.newest)
            history.save(Attempt("water", "five", true, 104))
            val second = history.page("water", ids, first.last().id - 1)
            val third = history.page("water", ids, second.last().id - 1)
            assertEquals(listOf(50, 50, 3), listOf(first.size, second.size, third.size))
            assertEquals(expected.reversed(), (first + second + third).map { it.attempt })
            assertEquals(snapshot, history.summarize("water", ids, snapshot.newest))
        }
    }

    @Test
    fun skipsMissingQuestionsAcrossPagesWithoutDeletingTheirAttempts() {
        StudyHistory(context, freshName).withHistory { history ->
            val included = (1..1200).map { "q$it" }.toSet()
            val expected = (1L..51L).map { Attempt("energy", "q1200", true, it) }
            expected.forEach {
                history.save(it)
                history.save(Attempt("energy", "preview", false, it.answeredAt))
            }
            val snapshot = history.summarize("energy", included)
            assertEquals(51, snapshot.count)
            assertEquals(HistorySummary(51, 51, 0), snapshot.scores)
            val first = history.page("energy", included, snapshot.newest)
            assertEquals(50, first.size)
            val last = history.page("energy", included, first.last().id - 1)
            assertEquals(expected.reversed(), (first + last).map { it.attempt })
            assertEquals(0, history.summarize("energy", ids).count)
            assertTrue(history.page("energy", ids, Long.MAX_VALUE).isEmpty())
            assertEquals(102, history.summarize("energy", included + "preview").count)
        }
    }

    private inline fun StudyHistory.withHistory(block: (StudyHistory) -> Unit) {
        try {
            block(this)
        } finally {
            close()
        }
    }

    private fun legacyAttemptsFor(qualification: String): List<Attempt> =
        legacyAttempts.asReversed().map { it.attempt }.filter { it.qualificationId == qualification }

    private fun createVersionOne() {
        context.openOrCreateDatabase(legacyName, 0, null).use { db ->
            db.execSQL(
                """
                CREATE TABLE attempts (
                    id INTEGER PRIMARY KEY,
                    qualification_id TEXT NOT NULL,
                    question_id TEXT NOT NULL,
                    is_correct INTEGER NOT NULL,
                    answered_at INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX attempts_qualification ON attempts (qualification_id, id)")
            for ((id, attempt) in legacyAttempts) {
                db.execSQL(
                    "INSERT INTO attempts (id, qualification_id, question_id, is_correct, answered_at) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(id, attempt.qualificationId, attempt.questionId, if (attempt.isCorrect) 1 else 0, attempt.answeredAt),
                )
            }
            db.version = 1
        }
    }

    private fun openLegacy(): SQLiteDatabase =
        SQLiteDatabase.openDatabase(context.getDatabasePath(legacyName).path, null, SQLiteDatabase.OPEN_READWRITE)

    private fun storedRows(db: SQLiteDatabase): List<LegacyRow> =
        db.rawQuery("SELECT id, qualification_id, question_id, is_correct, answered_at FROM attempts ORDER BY id", null).use {
            buildList {
                while (it.moveToNext()) {
                    add(LegacyRow(it.getLong(0), Attempt(it.getString(1), it.getString(2), it.getInt(3) == 1, it.getLong(4))))
                }
            }
        }

    private fun indexSchema(db: SQLiteDatabase) = listOf(
        schemaRows(db, "PRAGMA index_list(attempts)"),
        schemaRows(db, "PRAGMA index_xinfo(attempts_qualification)"),
    )

    private fun schemaRows(db: SQLiteDatabase, sql: String): List<List<String?>> = db.rawQuery(sql, null).use {
        buildList {
            while (it.moveToNext()) add(List(it.columnCount) { column -> it.getString(column) })
        }
    }

    private data class LegacyRow(val id: Long, val attempt: Attempt)
}
