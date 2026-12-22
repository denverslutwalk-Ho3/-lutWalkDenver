package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        PostEntity::class,
        ReplyEntity::class,
        MessageEntity::class,
        EventEntity::class,
        ProductEntity::class,
        GalleryAssetEntity::class,
        AiAgentEntity::class,
        ReportEntity::class,
        ReportAuditEntity::class,
        AgreementAcceptanceEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun postDao(): PostDao
    abstract fun messageDao(): MessageDao
    abstract fun eventDao(): EventDao
    abstract fun productDao(): ProductDao
    abstract fun galleryDao(): GalleryDao
    abstract fun aiAgentDao(): AiAgentDao
    abstract fun reportDao(): ReportDao
    abstract fun agreementDao(): AgreementDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            lateinit var db: AppDatabase
            db = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "slutwalk_denver_hub.db",
            )
                .addCallback(object : Callback() {
                    override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                        super.onCreate(sqliteDb)
                        CoroutineScope(Dispatchers.IO).launch {
                            db.aiAgentDao().insertAgent(
                                AiAgentEntity(
                                    id = AppConstants.DEFAULT_AGENT_ID,
                                    name = AppConstants.DEFAULT_AGENT_NAME,
                                    description = AppConstants.DEFAULT_AGENT_DESCRIPTION,
                                    systemPrompt = AppConstants.AGENT_GUARDRAILS,
                                    builtIn = true,
                                    createdAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                })
                .build()
            return db
        }
    }
}
