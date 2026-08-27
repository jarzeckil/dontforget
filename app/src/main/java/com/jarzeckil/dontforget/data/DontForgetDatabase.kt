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

@Database(entities = [TaskEntity::class], version = 2, exportSchema = false)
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
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceSourceId INTEGER")
            }
        }
    }
}
