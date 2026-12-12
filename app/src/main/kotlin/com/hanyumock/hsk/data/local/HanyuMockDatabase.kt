package com.hanyumock.hsk.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Local Room database for HanyuMock HSK sessions and study history. */
@Database(
    entities = [ExamSessionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class HanyuMockDatabase : RoomDatabase() {
    abstract fun examSessionDao(): ExamSessionDao

    companion object {
        fun build(context: Context): HanyuMockDatabase = Room.databaseBuilder(
            context.applicationContext,
            HanyuMockDatabase::class.java,
            "HanyuMock_hsk.db"
        ).build()
    }
}
