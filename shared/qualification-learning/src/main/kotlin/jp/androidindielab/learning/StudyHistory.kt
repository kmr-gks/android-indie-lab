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

    override fun forQualification(qualificationId: String): List<Attempt> =
        readableDatabase.query(
            "attempts",
            arrayOf("question_id", "is_correct", "answered_at", "blank_result"),
            "qualification_id = ?",
            arrayOf(qualificationId),
            null,
            null,
            "id DESC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val isCorrect = cursor.getInt(1) == 1
                    val result = when (cursor.getType(3)) {
                        Cursor.FIELD_TYPE_NULL -> null
                        Cursor.FIELD_TYPE_STRING -> parseBlankResult(cursor.getString(3), isCorrect)
                        else -> BlankResult.Unreadable
                    }
                    add(Attempt(qualificationId, cursor.getString(0), isCorrect, cursor.getLong(2), result))
                }
            }
        }
}
