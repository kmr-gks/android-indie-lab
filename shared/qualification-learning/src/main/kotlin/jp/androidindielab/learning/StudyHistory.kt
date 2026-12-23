package jp.androidindielab.learning

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class StudyHistory(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "study.db", null, 1), History {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE attempts (
                id INTEGER PRIMARY KEY,
                qualification_id TEXT NOT NULL,
                question_id TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                answered_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX attempts_qualification ON attempts (qualification_id, id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing history migration from $oldVersion to $newVersion")
    }

    override fun save(attempt: Attempt) {
        val values = ContentValues().apply {
            put("qualification_id", attempt.qualificationId)
            put("question_id", attempt.questionId)
            put("is_correct", if (attempt.isCorrect) 1 else 0)
            put("answered_at", attempt.answeredAt)
        }
        writableDatabase.insertOrThrow("attempts", null, values)
    }

    override fun forQualification(qualificationId: String): List<Attempt> =
        readableDatabase.query(
            "attempts",
            arrayOf("question_id", "is_correct", "answered_at"),
            "qualification_id = ?",
            arrayOf(qualificationId),
            null,
            null,
            "id DESC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Attempt(qualificationId, cursor.getString(0), cursor.getInt(1) == 1, cursor.getLong(2)))
                }
            }
        }
}
