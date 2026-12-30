package jp.androidindielab.learning

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal open class StudyHistory(context: Context, databaseName: String = "study.db") :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, 2), History {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE attempts (
                id INTEGER PRIMARY KEY,
                qualification_id TEXT NOT NULL,
                question_id TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                answered_at INTEGER NOT NULL,
                blank_result TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX attempts_qualification ON attempts (qualification_id, id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion != 1 || newVersion != 2) {
            error("Missing history migration from $oldVersion to $newVersion")
        }
        db.execSQL("ALTER TABLE attempts ADD COLUMN blank_result TEXT")
    }

    override fun save(attempt: Attempt) {
        val values = ContentValues().apply {
            put("qualification_id", attempt.qualificationId)
            put("question_id", attempt.questionId)
            put("is_correct", if (attempt.isCorrect) 1 else 0)
            put("answered_at", attempt.answeredAt)
            when (val result = attempt.blankResult) {
                null -> Unit
                is BlankResult.Scored -> {
                    require(attempt.isCorrect == result.isFullyCorrect)
                    put("blank_result", result.toJson())
                }
                BlankResult.Unreadable -> error("Cannot save an unreadable result")
            }
        }
        writableDatabase.insertOrThrow("attempts", null, values)
    }

    fun summarize(qualificationId: String, through: Long = Long.MAX_VALUE): HistorySnapshot {
        val scores = ScoreCounter()
        var count = 0
        var newest = 0L
        readableDatabase.rawQuery(
            "SELECT id, is_correct, blank_result FROM attempts WHERE qualification_id = ? AND id <= ? ORDER BY id DESC",
            arrayOf(qualificationId, through.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                if (count == 0) newest = cursor.getLong(0)
                count++
                val correct = cursor.getInt(1) == 1
                scores.add(correct, cursor.blankResult(correct))
            }
        }
        return HistorySnapshot(newest, count, scores.summary())
    }

    fun page(qualificationId: String, through: Long): List<HistoryRow> = buildList {
        readableDatabase.rawQuery(
            """SELECT id, is_correct, blank_result, question_id, answered_at FROM attempts
               WHERE qualification_id = ? AND id <= ? ORDER BY id DESC LIMIT 50""",
            arrayOf(qualificationId, through.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val correct = cursor.getInt(1) == 1
                val attempt = Attempt(qualificationId, cursor.getString(3), correct, cursor.getLong(4), cursor.blankResult(correct))
                add(HistoryRow(cursor.getLong(0), attempt))
            }
        }
    }

    private fun Cursor.blankResult(correct: Boolean) = when (getType(2)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_STRING -> parseBlankResult(getString(2), correct)
        else -> BlankResult.Unreadable
    }
}

internal data class HistorySnapshot(val newest: Long, val count: Int, val scores: HistorySummary)
internal data class HistoryRow(val id: Long, val attempt: Attempt)
