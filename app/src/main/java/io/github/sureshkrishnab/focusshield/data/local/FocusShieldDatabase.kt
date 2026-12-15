package io.github.sureshkrishnab.focusshield.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskEntity::class,
        BlockedAppEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FocusShieldDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun blockedAppDao(): BlockedAppDao

    companion object {
        private const val DATABASE_NAME = "focusshield.db"

        @Volatile
        private var instance: FocusShieldDatabase? = null

        @Volatile
        private var cachedContext: Context? = null

        fun getInstance(context: Context): FocusShieldDatabase {
            val appContext = context.applicationContext
            val existing = instance
            if (existing != null && cachedContext === appContext) {
                return existing
            }
            return synchronized(this) {
                val doubleChecked = instance
                if (doubleChecked != null && cachedContext === appContext) {
                    doubleChecked
                } else {
                    Room.databaseBuilder(
                        appContext,
                        FocusShieldDatabase::class.java,
                        DATABASE_NAME
                    ).build().also { created ->
                        instance = created
                        cachedContext = appContext
                    }
                }
            }
        }
    }
}