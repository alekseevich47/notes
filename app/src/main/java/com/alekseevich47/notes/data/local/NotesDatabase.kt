package com.alekseevich47.notes.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [NoteEntity::class, ReminderEntity::class], version = 3, exportSchema = true)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao
    abstract fun reminders(): ReminderDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_createdAt ON notes(createdAt)")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN aiBody TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `noteId` INTEGER,
                      `text` TEXT NOT NULL,
                      `triggerAt` INTEGER NOT NULL,
                      `createdAt` INTEGER NOT NULL,
                      `manual` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_triggerAt` ON `reminders` (`triggerAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_noteId` ON `reminders` (`noteId`)")
            }
        }
    }
}
