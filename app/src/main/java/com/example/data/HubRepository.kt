package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class DecryptedChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val createdAt: Long,
    val readable: Boolean,
)

class HubRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val sessionStore: SessionStore,
    private val mistralClient: MistralClient,
) {
    private val memberPassword: String get() = resolveSecret(BuildConfig.MEMBER_PASSWORD, "MEMBER_PASSWORD_UNSET")
    private val adminPassword: String get() = resolveSecret(BuildConfig.ADMIN_PASSWORD, "ADMIN_PASSWORD_UNSET")
    private val roomKey = ChatCrypto.deriveRoomKey(resolveSecret(BuildConfig.AUTH_SECRET, "AUTH_SECRET_UNSET"))

    val sessionFlow: Flow<SessionState> = sessionStore.sessionFlow
    val postsFlow: Flow<List<PostEntity>> = database.postDao().observePosts()
    val eventsFlow: Flow<List<EventEntity>> = database.eventDao().observeEvents()
    val productsFlow: Flow<List<ProductEntity>> = database.productDao().observeProducts()
    val allGalleryFlow: Flow<List<GalleryAssetEntity>> = database.galleryDao().observeAll()
    val archiveGalleryFlow: Flow<List<GalleryAssetEntity>> = database.galleryDao().observeByCollection("archive")
    val communityGalleryFlow: Flow<List<GalleryAssetEntity>> = database.galleryDao().observeByCollection("community")
    val agentsFlow: Flow<List<AiAgentEntity>> = database.aiAgentDao().observeAgents()
    val reportsFlow: Flow<List<ReportEntity>> = database.reportDao().observeReports()
    val latestAgreementFlow: Flow<AgreementAcceptanceEntity?> = database.agreementDao().observeLatest()

    val memberLoginConfigured: Boolean get() = memberPassword.isNotEmpty()
    val adminLoginConfigured: Boolean get() = adminPassword.isNotEmpty()
    val aiConfigured: Boolean get() = mistralClient.isConfigured

    val chatMessagesFlow: Flow<List<DecryptedChatMessage>> = database.messageDao().observeMessages().map { list ->
        list.map { msg ->
            if (!msg.encrypted) {
                DecryptedChatMessage(msg.id, msg.sender, msg.text, msg.createdAt, readable = true)
            } else {
                val plaintext = ChatCrypto.decryptOrNull(msg.text, roomKey)
                DecryptedChatMessage(
                    id = msg.id,
                    sender = msg.sender,
                    text = plaintext ?: "This message was encrypted with an older key and cannot be read here.",
                    createdAt = msg.createdAt,
                    readable = plaintext != null,
                )
            }
        }
    }

    fun observePost(id: String): Flow<PostEntity?> = database.postDao().observePost(id)
    fun observeReplies(postId: String): Flow<List<ReplyEntity>> = database.postDao().observeReplies(postId)
    fun observeReportAudit(reportId: String): Flow<List<ReportAuditEntity>> = database.reportDao().observeAudit(reportId)

    // ── Auth ────────────────────────────────────────────────────────────────

    suspend fun signInMember(password: String): AuthResult =
        sessionStore.verifyWithRateLimit(UserRole.MEMBER, password, memberPassword)

    suspend fun signInAdmin(password: String): AuthResult =
        sessionStore.verifyWithRateLimit(UserRole.ADMIN, password, adminPassword)

    suspend fun enterPreviewSession(role: UserRole) {
        sessionStore.setSession(role, isLocalPreview = true)
    }

    suspend fun signOut() {
        sessionStore.signOut()
    }

    // ── Bulletin & Replies ──────────────────────────────────────────────────

    suspend fun createPost(
        title: String,
        text: String,
        category: ForumCategory,
        pickedImageUri: Uri?,
    ): ValidationResult<String> {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        if (cleanTitle.isEmpty() || cleanText.isEmpty()) {
            return ValidationResult.Error("Title and message are required.")
        }
        if (cleanTitle.length > AppConstants.MAX_POST_TITLE_LENGTH ||
            cleanText.length > AppConstants.MAX_POST_BODY_LENGTH
        ) {
            return ValidationResult.Error("Post is too long.")
        }
        val postId = UUID.randomUUID().toString()
        val copied = if (pickedImageUri != null) {
            copyPickedUriToInternal(pickedImageUri, "posts/$postId")
        } else {
            null
        }
        val now = System.currentTimeMillis()
        database.postDao().insertPost(
            PostEntity(
                id = postId,
                title = cleanTitle,
                text = cleanText,
                category = category.key,
                imageUri = copied?.first,
                pinned = false,
                replyCount = 0,
                createdAt = now,
                lastActivityAt = now,
            ),
        )
        return ValidationResult.Ok(postId)
    }

    suspend fun togglePin(post: PostEntity) {
        database.postDao().updatePinned(post.id, !post.pinned)
    }

    suspend fun deletePost(postId: String) {
        val post = database.postDao().getPost(postId)
        database.postDao().deletePost(postId)
        deleteLocalFile(post?.imageUri)
    }

    suspend fun addReply(postId: String, text: String, role: UserRole): ValidationResult<Unit> {
        val clean = text.trim()
        if (clean.isEmpty()) return ValidationResult.Error("Reply cannot be empty.")
        if (clean.length > AppConstants.MAX_REPLY_LENGTH) {
            return ValidationResult.Error("Reply must be ${AppConstants.MAX_REPLY_LENGTH} characters or fewer.")
        }
        val reply = ReplyEntity(
            id = UUID.randomUUID().toString(),
            postId = postId,
            sender = role.displayLabel,
            text = clean,
            createdAt = System.currentTimeMillis(),
        )
        database.postDao().addReplyTransaction(reply)
        return ValidationResult.Ok(Unit)
    }

    suspend fun deleteReply(postId: String, replyId: String) {
        database.postDao().deleteReplyTransaction(postId, replyId)
    }

    // ── Reports & Audit ─────────────────────────────────────────────────────

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        parentPostId: String?,
        reason: ReportReason,
        details: String,
        role: UserRole,
    ): ValidationResult<Unit> {
        val cleanDetails = details.trim()
        if (cleanDetails.length > AppConstants.MAX_REPORT_DETAILS_LENGTH) {
            return ValidationResult.Error("Details are too long.")
        }
        val reportId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        database.reportDao().insertReport(
            ReportEntity(
                id = reportId,
                targetType = targetType,
                targetId = targetId,
                parentPostId = parentPostId,
                reason = reason.key,
                details = cleanDetails,
                status = ReportStatus.OPEN.key,
                resolutionNotes = "",
                reporterRole = role.key,
                createdAt = now,
            ),
        )
        return ValidationResult.Ok(Unit)
    }

    suspend fun updateReportStatus(
        reportId: String,
        nextStatus: ReportStatus,
        resolutionNotes: String,
    ): ValidationResult<Unit> {
        val cleanNotes = resolutionNotes.trim()
        if ((nextStatus == ReportStatus.RESOLVED || nextStatus == ReportStatus.DISMISSED) && cleanNotes.isEmpty()) {
            return ValidationResult.Error("Resolution notes are required for a final status.")
        }
        val report = database.reportDao().getReport(reportId)
            ?: return ValidationResult.Error("Report not found.")
        val currentStatus = ReportStatus.fromKey(report.status)
        if (!isReportTransitionAllowed(currentStatus, nextStatus)) {
            return ValidationResult.Error("That status transition is not allowed.")
        }
        val now = System.currentTimeMillis()
        database.reportDao().updateReport(
            report.copy(
                status = nextStatus.key,
                resolutionNotes = cleanNotes,
                updatedAt = now,
                resolvedAt = if (nextStatus == ReportStatus.RESOLVED || nextStatus == ReportStatus.DISMISSED) now else null,
            ),
        )
        database.reportDao().insertAudit(
            ReportAuditEntity(
                id = UUID.randomUUID().toString(),
                reportId = reportId,
                action = "status_changed",
                fromStatus = currentStatus.key,
                toStatus = nextStatus.key,
                resolutionNotes = cleanNotes,
                actorRole = UserRole.ADMIN.key,
                createdAt = now,
            ),
        )
        return ValidationResult.Ok(Unit)
    }

    // ── Community Agreement ─────────────────────────────────────────────────

    suspend fun acceptAgreement(role: UserRole) {
        database.agreementDao().insert(
            AgreementAcceptanceEntity(
                id = UUID.randomUUID().toString(),
                role = role.key,
                accepted = true,
                acceptedAt = System.currentTimeMillis(),
                agreementVersion = AppConstants.AGREEMENT_VERSION,
            ),
        )
    }

    // ── Calendar Events ─────────────────────────────────────────────────────

    suspend fun saveEvent(
        editingId: String?,
        title: String,
        date: String,
        time: String,
        location: String,
        description: String,
    ): ValidationResult<Unit> {
        val cleanTitle = title.trim()
        val cleanDate = date.trim()
        if (cleanTitle.isEmpty()) return ValidationResult.Error("Event title is required.")
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) {
            return ValidationResult.Error("Enter date as YYYY-MM-DD.")
        }
        if (editingId == null) {
            database.eventDao().insertEvent(
                EventEntity(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    date = cleanDate,
                    time = time.trim(),
                    location = location.trim(),
                    description = description.trim(),
                ),
            )
        } else {
            val existing = database.eventDao().getEvent(editingId)
                ?: return ValidationResult.Error("Event not found.")
            database.eventDao().updateEvent(
                existing.copy(
                    title = cleanTitle,
                    date = cleanDate,
                    time = time.trim(),
                    location = location.trim(),
                    description = description.trim(),
                ),
            )
        }
        return ValidationResult.Ok(Unit)
    }

    suspend fun toggleArchiveEvent(event: EventEntity) {
        database.eventDao().updateEvent(event.copy(archived = !event.archived))
    }

    suspend fun deleteEvent(id: String) {
        database.eventDao().deleteEvent(id)
    }

    suspend fun rsvpEvent(eventId: String, role: UserRole) {
        val event = database.eventDao().getEvent(eventId) ?: return
        val updated = if (role == UserRole.ADMIN) event.copy(adminRsvp = true) else event.copy(memberRsvp = true)
        database.eventDao().updateEvent(updated)
    }

    // ── Encrypted Member Chat ───────────────────────────────────────────────

    suspend fun sendChatMessage(text: String, role: UserRole): ValidationResult<Unit> {
        val clean = text.trim()
        if (clean.isEmpty()) return ValidationResult.Error("Enter a message.")
        val ciphertext = ChatCrypto.encrypt(clean, roomKey)
        database.messageDao().insertMessage(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                sender = role.displayLabel,
                text = ciphertext,
                encrypted = true,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return ValidationResult.Ok(Unit)
    }

    // ── AI Assistant ────────────────────────────────────────────────────────

    suspend fun sendAiMessage(
        history: List<AiChatMessage>,
        agent: AiAgentEntity,
    ): AiChatResult = mistralClient.sendConversation(history, agent.systemPrompt)

    suspend fun saveAgent(
        editingId: String?,
        name: String,
        description: String,
        systemPrompt: String,
    ): ValidationResult<Unit> {
        val validated = sanitizeAgentInput(name, description, systemPrompt)
        if (validated is ValidationResult.Error) return validated
        val input = (validated as ValidationResult.Ok).value
        if (editingId == AppConstants.DEFAULT_AGENT_ID) {
            return ValidationResult.Error("The built-in assistant cannot be edited.")
        }
        val id = editingId ?: "agent-${UUID.randomUUID().toString().take(12)}"
        database.aiAgentDao().insertAgent(
            AiAgentEntity(
                id = id,
                name = input.name,
                description = input.description,
                systemPrompt = input.systemPrompt,
                builtIn = false,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return ValidationResult.Ok(Unit)
    }

    suspend fun deleteCustomAgent(agent: AiAgentEntity) {
        if (!agent.builtIn) {
            database.aiAgentDao().deleteCustomAgent(agent.id)
        }
    }

    // ── Products ────────────────────────────────────────────────────────────

    suspend fun saveProduct(
        editingId: String?,
        name: String,
        description: String,
        priceInput: String,
        category: String,
        stockInput: String,
        pickedImageUri: Uri?,
    ): ValidationResult<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return ValidationResult.Error("Product name is required.")
        val priceDollars = priceInput.trim().toDoubleOrNull()
            ?: return ValidationResult.Error("Enter a valid price.")
        if (priceDollars < 0.0) return ValidationResult.Error("Price cannot be negative.")
        val priceCents = Math.round(priceDollars * 100.0)
        val stock = stockInput.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
        val copied = if (pickedImageUri != null) {
            copyPickedUriToInternal(pickedImageUri, "products")
        } else {
            null
        }
        if (editingId == null) {
            database.productDao().insertProduct(
                ProductEntity(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    description = description.trim(),
                    priceCents = priceCents,
                    imageUri = copied?.first,
                    category = category,
                    stock = stock,
                ),
            )
        } else {
            val existing = database.productDao().getProduct(editingId)
                ?: return ValidationResult.Error("Product not found.")
            if (copied != null) deleteLocalFile(existing.imageUri)
            database.productDao().updateProduct(
                existing.copy(
                    name = cleanName,
                    description = description.trim(),
                    priceCents = priceCents,
                    imageUri = copied?.first ?: existing.imageUri,
                    category = category,
                    stock = stock,
                ),
            )
        }
        return ValidationResult.Ok(Unit)
    }

    suspend fun deleteProduct(product: ProductEntity) {
        database.productDao().deleteProduct(product.id)
        deleteLocalFile(product.imageUri)
    }

    // ── Archive & Gallery Uploads ───────────────────────────────────────────

    suspend fun uploadGalleryAsset(
        title: String,
        description: String,
        collection: String,
        category: String,
        pickedUri: Uri,
    ): ValidationResult<Unit> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return ValidationResult.Error("Title is required.")
        val copied = copyPickedUriToInternal(pickedUri, "$collection/$category")
            ?: return ValidationResult.Error("File could not be saved (max 10 MB).")
        database.galleryDao().insertAsset(
            GalleryAssetEntity(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                description = description.trim(),
                collection = collection,
                category = category,
                fileUri = copied.first,
                contentType = copied.second,
            ),
        )
        return ValidationResult.Ok(Unit)
    }

    suspend fun deleteGalleryAsset(asset: GalleryAssetEntity) {
        database.galleryDao().deleteAsset(asset.id)
        deleteLocalFile(asset.fileUri)
    }

    // ── FileProvider helpers for ICS exports and bundled PDF zines ──────────

    suspend fun createShareableIcsUri(event: EventEntity): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "calendar").apply { mkdirs() }
        val safeName = event.title.replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-').ifEmpty { "event" }
        val file = File(dir, "$safeName.ics")
        file.writeText(eventToIcs(event))
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun createShareableBundledZineUri(assetFileName: String): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "zines").apply { mkdirs() }
        val outFile = File(dir, assetFileName)
        if (!outFile.exists()) {
            context.assets.open("zines/$assetFileName").use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun createShareableLocalFileUri(fileUri: String): Uri? {
        val file = File(Uri.parse(fileUri).path ?: return null)
        if (!file.exists()) return null
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private suspend fun copyPickedUriToInternal(uri: Uri, folder: String): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "image/jpeg"
                val rawName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: "upload"
                val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
                val targetDir = File(context.filesDir, "uploads/$folder").apply { mkdirs() }
                val targetFile = File(targetDir, "${System.currentTimeMillis()}-$safeName")
                var totalBytes = 0L
                resolver.openInputStream(uri)?.use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalBytes += read
                            if (totalBytes > AppConstants.MAX_UPLOAD_BYTES) {
                                targetFile.delete()
                                return@withContext null
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: return@withContext null
                Uri.fromFile(targetFile).toString() to mime
            }.getOrNull()
        }

    private fun deleteLocalFile(fileUri: String?) {
        if (fileUri.isNullOrBlank()) return
        runCatching {
            val path = Uri.parse(fileUri).path ?: return
            val file = File(path)
            if (file.exists() && file.absolutePath.startsWith(context.filesDir.absolutePath)) {
                file.delete()
            }
        }
    }
}
