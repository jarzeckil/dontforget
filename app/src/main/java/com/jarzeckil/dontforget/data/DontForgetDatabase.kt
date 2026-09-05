package com.jarzeckil.dontforget.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class DontForgetConverters {
    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrenceType(value: String): RecurrenceType = RecurrenceType.valueOf(value)
}

@Database(entities = [TaskEntity::class], version = 4, exportSchema = false)
@TypeConverters(DontForgetConverters::class)
abstract class DontForgetDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: DontForgetDatabase? = null

        fun getInstance(context: Context): DontForgetDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DontForgetDatabase::class.java,
                    "dontforget.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceSourceId INTEGER")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceSeriesId TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceAnchorEpochDay INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceWeekdaysMask INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    WITH RECURSIVE chain(id, root) AS (
                        SELECT id, id FROM tasks WHERE recurrenceSourceId IS NULL
                        UNION ALL
                        SELECT tasks.id, chain.root
                        FROM tasks JOIN chain ON tasks.recurrenceSourceId = chain.id
                    )
                    UPDATE tasks
                    SET recurrenceSeriesId = CAST(
                        COALESCE((SELECT root FROM chain WHERE chain.id = tasks.id), tasks.id)
                        AS TEXT
                    )
                    WHERE recurrenceType != 'NONE'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE tasks
                    SET recurrenceAnchorEpochDay = COALESCE(
                        (SELECT MIN(rootTask.dateEpochDay)
                         FROM tasks rootTask
                         WHERE rootTask.recurrenceSeriesId = tasks.recurrenceSeriesId),
                        dateEpochDay
                    )
                    WHERE recurrenceType != 'NONE'
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN recurrenceStoppedFromEpochDay INTEGER"
                )
                // A malformed/legacy database can contain duplicate materialized dates in one
                // series. Keep the oldest row before installing the invariant below.
                db.execSQL(
                    """
                    DELETE FROM tasks
                    WHERE recurrenceSeriesId IS NOT NULL
                      AND id NOT IN (
                          SELECT MIN(id)
                          FROM tasks
                          WHERE recurrenceSeriesId IS NOT NULL
                          GROUP BY recurrenceSeriesId, dateEpochDay
                      )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_tasks_recurrenceSeriesId_dateEpochDay
                    ON tasks (recurrenceSeriesId, dateEpochDay)
                    """.trimIndent()
                )
            }
        }
    }
}
