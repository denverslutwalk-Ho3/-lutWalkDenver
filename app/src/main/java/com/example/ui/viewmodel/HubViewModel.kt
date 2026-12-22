package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AgreementAcceptanceEntity
import com.example.data.AiAgentEntity
import com.example.data.AiChatMessage
import com.example.data.AiChatResult
import com.example.data.AppConstants
import com.example.data.AuthResult
import com.example.data.DecryptedChatMessage
import com.example.data.EventEntity
import com.example.data.ForumCategory
import com.example.data.GalleryAssetEntity
import com.example.data.HubRepository
import com.example.data.PostEntity
import com.example.data.ProductEntity
import com.example.data.ReplyEntity
import com.example.data.ReportAuditEntity
import com.example.data.ReportEntity
import com.example.data.ReportReason
import com.example.data.ReportStatus
import com.example.data.SessionState
import com.example.data.UserRole
import com.example.data.ValidationResult
import com.example.data.searchDiscussions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiChatUiState(
    val selectedAgentId: String = AppConstants.DEFAULT_AGENT_ID,
    val messages: List<AiChatMessage> = emptyList(),
    val sending: Boolean = false,
    val error: String = "",
)

class HubViewModel(private val repository: HubRepository) : ViewModel() {
    val session: StateFlow<SessionState> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionState())

    val memberLoginConfigured: Boolean get() = repository.memberLoginConfigured
    val adminLoginConfigured: Boolean get() = repository.adminLoginConfigured
    val aiConfigured: Boolean get() = repository.aiConfigured

    val posts: StateFlow<List<PostEntity>> = repository.postsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _bulletinQuery = MutableStateFlow("")
    val bulletinQuery: StateFlow<String> = _bulletinQuery.asStateFlow()

    private val _bulletinCategory = MutableStateFlow("all")
    val bulletinCategory: StateFlow<String> = _bulletinCategory.asStateFlow()

    val filteredPosts: StateFlow<List<PostEntity>> = combine(
        posts,
        _bulletinQuery,
        _bulletinCategory,
    ) { allPosts, query, category ->
        searchDiscussions(allPosts, query, category)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val events: StateFlow<List<EventEntity>> = repository.eventsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val visibleEvents: StateFlow<List<EventEntity>> = combine(events, session) { all, s ->
        if (s.isAdmin) all else all.filterNot { it.archived }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val chatMessages: StateFlow<List<DecryptedChatMessage>> = repository.chatMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val products: StateFlow<List<ProductEntity>> = repository.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allGallery: StateFlow<List<GalleryAssetEntity>> = repository.allGalleryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val archiveGallery: StateFlow<List<GalleryAssetEntity>> = repository.archiveGalleryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val communityGallery: StateFlow<List<GalleryAssetEntity>> = repository.communityGalleryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val agents: StateFlow<List<AiAgentEntity>> = repository.agentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reports: StateFlow<List<ReportEntity>> = repository.reportsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val latestAgreement: StateFlow<AgreementAcceptanceEntity?> = repository.latestAgreementFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Ephemeral AI chat conversation — kept strictly in memory, never saved to Room
    private val _aiChat = MutableStateFlow(AiChatUiState())
    val aiChat: StateFlow<AiChatUiState> = _aiChat.asStateFlow()

    fun observePost(id: String): Flow<PostEntity?> = repository.observePost(id)
    fun observeReplies(postId: String): Flow<List<ReplyEntity>> = repository.observeReplies(postId)
    fun observeReportAudit(reportId: String): Flow<List<ReportAuditEntity>> = repository.observeReportAudit(reportId)

    // ── Auth ────────────────────────────────────────────────────────────────

    fun signInMember(password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            onResult(repository.signInMember(password))
        }
    }

    fun signInAdmin(password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            onResult(repository.signInAdmin(password))
        }
    }

    fun enterPreviewSession(role: UserRole, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.enterPreviewSession(role)
            onDone()
        }
    }

    fun signOut(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.signOut()
            clearAiConversation()
            onDone()
        }
    }

    // ── Bulletin ────────────────────────────────────────────────────────────

    fun setBulletinQuery(query: String) {
        _bulletinQuery.value = query
    }

    fun setBulletinCategory(category: String) {
        _bulletinCategory.value = category
    }

    fun createPost(
        title: String,
        text: String,
        category: ForumCategory,
        imageUri: Uri?,
        onResult: (ValidationResult<String>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.createPost(title, text, category, imageUri))
        }
    }

    fun togglePin(post: PostEntity) {
        viewModelScope.launch { repository.togglePin(post) }
    }

    fun deletePost(postId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePost(postId)
            onDone()
        }
    }

    fun addReply(postId: String, text: String, onResult: (ValidationResult<Unit>) -> Unit) {
        val role = session.value.role ?: return
        viewModelScope.launch {
            onResult(repository.addReply(postId, text, role))
        }
    }

    fun deleteReply(postId: String, replyId: String) {
        viewModelScope.launch { repository.deleteReply(postId, replyId) }
    }

    // ── Reports ─────────────────────────────────────────────────────────────

    fun submitReport(
        targetType: String,
        targetId: String,
        parentPostId: String?,
        reason: ReportReason,
        details: String,
        onResult: (ValidationResult<Unit>) -> Unit,
    ) {
        val role = session.value.role ?: return
        viewModelScope.launch {
            onResult(repository.submitReport(targetType, targetId, parentPostId, reason, details, role))
        }
    }

    fun updateReportStatus(
        reportId: String,
        nextStatus: ReportStatus,
        notes: String,
        onResult: (ValidationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.updateReportStatus(reportId, nextStatus, notes))
        }
    }

    // ── Community Agreement ─────────────────────────────────────────────────

    fun acceptAgreement(onDone: () -> Unit) {
        val role = session.value.role ?: UserRole.MEMBER
        viewModelScope.launch {
            repository.acceptAgreement(role)
            onDone()
        }
    }

    // ── Calendar Events ─────────────────────────────────────────────────────

    fun saveEvent(
        editingId: String?,
        title: String,
        date: String,
        time: String,
        location: String,
        description: String,
        onResult: (ValidationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.saveEvent(editingId, title, date, time, location, description))
        }
    }

    fun toggleArchiveEvent(event: EventEntity) {
        viewModelScope.launch { repository.toggleArchiveEvent(event) }
    }

    fun deleteEvent(id: String) {
        viewModelScope.launch { repository.deleteEvent(id) }
    }

    fun rsvpEvent(eventId: String, onDone: () -> Unit) {
        val role = session.value.role ?: return
        viewModelScope.launch {
            repository.rsvpEvent(eventId, role)
            onDone()
        }
    }

    suspend fun getShareableIcsUri(event: EventEntity): Uri = repository.createShareableIcsUri(event)

    // ── Member Chat ─────────────────────────────────────────────────────────

    fun sendChatMessage(text: String, onResult: (ValidationResult<Unit>) -> Unit) {
        val role = session.value.role ?: return
        viewModelScope.launch {
            onResult(repository.sendChatMessage(text, role))
        }
    }

    // ── AI Assistant ────────────────────────────────────────────────────────

    fun selectAiAgent(agentId: String) {
        if (_aiChat.value.selectedAgentId == agentId) return
        // Switching assistants starts a fresh conversation (matches app/ai-chat/page.tsx)
        _aiChat.value = AiChatUiState(selectedAgentId = agentId)
    }

    fun clearAiConversation() {
        _aiChat.update { it.copy(messages = emptyList(), error = "", sending = false) }
    }

    fun sendAiMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _aiChat.value.sending) return
        val currentAgent = agents.value.firstOrNull { it.id == _aiChat.value.selectedAgentId }
            ?: agents.value.firstOrNull()
            ?: AiAgentEntity(
                id = AppConstants.DEFAULT_AGENT_ID,
                name = AppConstants.DEFAULT_AGENT_NAME,
                description = AppConstants.DEFAULT_AGENT_DESCRIPTION,
                systemPrompt = AppConstants.AGENT_GUARDRAILS,
                builtIn = true,
            )
        val nextHistory = _aiChat.value.messages + AiChatMessage("user", clean)
        _aiChat.update { it.copy(messages = nextHistory, sending = true, error = "") }

        viewModelScope.launch {
            when (val result = repository.sendAiMessage(nextHistory, currentAgent)) {
                is AiChatResult.Reply -> _aiChat.update {
                    it.copy(
                        messages = nextHistory + AiChatMessage("assistant", result.text),
                        sending = false,
                        error = "",
                    )
                }
                is AiChatResult.Error -> _aiChat.update {
                    it.copy(sending = false, error = result.message)
                }
            }
        }
    }

    fun saveAgent(
        editingId: String?,
        name: String,
        description: String,
        systemPrompt: String,
        onResult: (ValidationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.saveAgent(editingId, name, description, systemPrompt))
        }
    }

    fun deleteCustomAgent(agent: AiAgentEntity) {
        viewModelScope.launch { repository.deleteCustomAgent(agent) }
    }

    // ── Products ────────────────────────────────────────────────────────────

    fun saveProduct(
        editingId: String?,
        name: String,
        description: String,
        priceInput: String,
        category: String,
        stockInput: String,
        imageUri: Uri?,
        onResult: (ValidationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.saveProduct(editingId, name, description, priceInput, category, stockInput, imageUri))
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch { repository.deleteProduct(product) }
    }

    // ── Archive / Gallery ───────────────────────────────────────────────────

    fun uploadGalleryAsset(
        title: String,
        description: String,
        collection: String,
        category: String,
        uri: Uri,
        onResult: (ValidationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.uploadGalleryAsset(title, description, collection, category, uri))
        }
    }

    fun deleteGalleryAsset(asset: GalleryAssetEntity) {
        viewModelScope.launch { repository.deleteGalleryAsset(asset) }
    }

    suspend fun getShareableBundledZineUri(assetFileName: String): Uri =
        repository.createShareableBundledZineUri(assetFileName)

    fun getShareableLocalFileUri(fileUri: String): Uri? =
        repository.createShareableLocalFileUri(fileUri)

    class Factory(private val repository: HubRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HubViewModel(repository) as T
        }
    }
}
