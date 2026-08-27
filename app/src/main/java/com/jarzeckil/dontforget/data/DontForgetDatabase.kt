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

@Database(entities = [TaskEntity::class], version = 1, exportSchema = false)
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
                ).build().also { INSTANCE = it }
            }
    }
}
