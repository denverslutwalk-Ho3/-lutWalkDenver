package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "posts")
data class PostEntity(
    @PrimaryKey val id: String,
    val title: String,
    val text: String,
    val category: String = ForumCategory.GENERAL.key,
    val imageUri: String? = null,
    val pinned: Boolean = false,
    val replyCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastActivityAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "post_replies",
    foreignKeys = [
        ForeignKey(
            entity = PostEntity::class,
            parentColumns = ["id"],
            childColumns = ["postId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("postId"), Index("createdAt")],
)
data class ReplyEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val sender: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "messages", indices = [Index("createdAt")])
data class MessageEntity(
    @PrimaryKey val id: String,
    val sender: String,
    val text: String,
    val encrypted: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "events", indices = [Index("date")])
data class EventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val date: String, // YYYY-MM-DD
    val time: String = "",
    val location: String = "",
    val description: String = "",
    val archived: Boolean = false,
    val memberRsvp: Boolean = false,
    val adminRsvp: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val priceCents: Long = 0L,
    val imageUri: String? = null,
    val category: String = "zines",
    val stock: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "gallery_assets")
data class GalleryAssetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val collection: String = "archive", // "archive" or "community"
    val category: String = "photos",
    val fileUri: String,
    val contentType: String = "image/jpeg",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "ai_agents")
data class AiAgentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val systemPrompt: String,
    val builtIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reports", indices = [Index("createdAt")])
data class ReportEntity(
    @PrimaryKey val id: String,
    val targetType: String, // "post" or "reply"
    val targetId: String,
    val parentPostId: String? = null,
    val reason: String,
    val details: String = "",
    val status: String = ReportStatus.OPEN.key,
    val resolutionNotes: String = "",
    val reporterRole: String = UserRole.MEMBER.key,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long? = null,
    val resolvedAt: Long? = null,
)

@Entity(
    tableName = "report_audit",
    foreignKeys = [
        ForeignKey(
            entity = ReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reportId")],
)
data class ReportAuditEntity(
    @PrimaryKey val id: String,
    val reportId: String,
    val action: String,
    val fromStatus: String,
    val toStatus: String,
    val resolutionNotes: String,
    val actorRole: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "community_agreement_acceptances")
data class AgreementAcceptanceEntity(
    @PrimaryKey val id: String,
    val role: String,
    val accepted: Boolean,
    val acceptedAt: Long,
    val agreementVersion: String,
)
