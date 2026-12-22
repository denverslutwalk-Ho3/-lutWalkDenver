package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PostDao {
    @Query("SELECT * FROM posts ORDER BY pinned DESC, createdAt DESC")
    fun observePosts(): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE id = :id")
    fun observePost(id: String): Flow<PostEntity?>

    @Query("SELECT * FROM posts WHERE id = :id")
    suspend fun getPost(id: String): PostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: PostEntity)

    @Query("UPDATE posts SET pinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: String, pinned: Boolean)

    @Query("UPDATE posts SET replyCount = replyCount + 1, lastActivityAt = :now WHERE id = :id")
    suspend fun incrementReplyCount(id: String, now: Long)

    @Query("UPDATE posts SET replyCount = CASE WHEN replyCount > 0 THEN replyCount - 1 ELSE 0 END WHERE id = :id")
    suspend fun decrementReplyCount(id: String)

    @Query("DELETE FROM posts WHERE id = :id")
    suspend fun deletePost(id: String)

    @Query("SELECT * FROM post_replies WHERE postId = :postId ORDER BY createdAt ASC")
    fun observeReplies(postId: String): Flow<List<ReplyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReply(reply: ReplyEntity)

    @Query("DELETE FROM post_replies WHERE id = :replyId")
    suspend fun deleteReply(replyId: String): Int

    @Transaction
    suspend fun addReplyTransaction(reply: ReplyEntity) {
        insertReply(reply)
        incrementReplyCount(reply.postId, reply.createdAt)
    }

    @Transaction
    suspend fun deleteReplyTransaction(postId: String, replyId: String) {
        val deleted = deleteReply(replyId)
        if (deleted > 0) {
            decrementReplyCount(postId)
        }
    }
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY createdAt ASC")
    fun observeMessages(): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY date ASC, createdAt ASC")
    fun observeEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getEvent(id: String): EventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity)

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: String)
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY createdAt DESC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProduct(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProduct(id: String)
}

@Dao
interface GalleryDao {
    @Query("SELECT * FROM gallery_assets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GalleryAssetEntity>>

    @Query("SELECT * FROM gallery_assets WHERE collection = :collection ORDER BY createdAt DESC")
    fun observeByCollection(collection: String): Flow<List<GalleryAssetEntity>>

    @Query("SELECT * FROM gallery_assets WHERE id = :id")
    suspend fun getAsset(id: String): GalleryAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: GalleryAssetEntity)

    @Query("DELETE FROM gallery_assets WHERE id = :id")
    suspend fun deleteAsset(id: String)
}

@Dao
interface AiAgentDao {
    @Query("SELECT * FROM ai_agents ORDER BY builtIn DESC, createdAt ASC")
    fun observeAgents(): Flow<List<AiAgentEntity>>

    @Query("SELECT * FROM ai_agents WHERE id = :id")
    suspend fun getAgent(id: String): AiAgentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgent(agent: AiAgentEntity)

    @Query("DELETE FROM ai_agents WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustomAgent(id: String)
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun observeReports(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE id = :id")
    suspend fun getReport(id: String): ReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: ReportEntity)

    @Update
    suspend fun updateReport(report: ReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudit(entry: ReportAuditEntity)

    @Query("SELECT * FROM report_audit WHERE reportId = :reportId ORDER BY createdAt ASC")
    fun observeAudit(reportId: String): Flow<List<ReportAuditEntity>>
}

@Dao
interface AgreementDao {
    @Query("SELECT * FROM community_agreement_acceptances ORDER BY acceptedAt DESC LIMIT 1")
    fun observeLatest(): Flow<AgreementAcceptanceEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(acceptance: AgreementAcceptanceEntity)
}
