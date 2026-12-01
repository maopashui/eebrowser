package com.ee.browser.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.ee.browser.data.db.dao.BookmarkDao
import com.ee.browser.data.db.dao.DownloadDao
import com.ee.browser.data.db.dao.HistoryDao
import com.ee.browser.data.db.entity.BookmarkEntity
import com.ee.browser.data.db.entity.DownloadEntity
import com.ee.browser.data.db.entity.DownloadStatus
import com.ee.browser.data.db.entity.HistoryEntity

class EeConverters {
    @TypeConverter
    fun fromDownloadStatus(value: DownloadStatus): String = value.name

    @TypeConverter
    fun toDownloadStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.Failed)
}

@Database(
    entities = [BookmarkEntity::class, HistoryEntity::class, DownloadEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(EeConverters::class)
abstract class EeDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var instance: EeDatabase? = null

        fun get(context: Context): EeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EeDatabase::class.java,
                    "ee_browser.db",
                ).build().also { instance = it }
            }
        }
    }
}
