package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.SlutWalkAppShell
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AccessibilityScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.BulletinScreen
import com.example.ui.screens.BulletinThreadScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CareScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CommunityAgreementScreen
import com.example.ui.screens.CommunityGalleryScreen
import com.example.ui.screens.DonateScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemberLoginScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.screens.TermsScreen
import com.example.ui.viewmodel.HubViewModel

@Composable
fun SlutWalkNavHost(viewModel: HubViewModel) {
    val navController = rememberNavController()
    val session by viewModel.session.collectAsState()
    val posts by viewModel.posts.collectAsState()
    val filteredPosts by viewModel.filteredPosts.collectAsState()
    val bulletinQuery by viewModel.bulletinQuery.collectAsState()
    val bulletinCategory by viewModel.bulletinCategory.collectAsState()
    val events by viewModel.visibleEvents.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val products by viewModel.products.collectAsState()
    val allGallery by viewModel.allGallery.collectAsState()
    val archiveGallery by viewModel.archiveGallery.collectAsState()
    val communityGallery by viewModel.communityGallery.collectAsState()
    val agents by viewModel.agents.collectAsState()
    val reports by viewModel.reports.collectAsState()
    val latestAgreement by viewModel.latestAgreement.collectAsState()
    val aiChat by viewModel.aiChat.collectAsState()

    var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    var pendingAfterLogin by remember { mutableStateOf<AppRoute?>(null) }

    fun navigate(route: AppRoute) {
        val requiresAuth = route in setOf(
            AppRoute.AiChat,
            AppRoute.Archive,
            AppRoute.Bulletin,
            AppRoute.Calendar,
            AppRoute.Care,
            AppRoute.Chat,
            AppRoute.Community,
            AppRoute.Agreement,
            AppRoute.Shop,
        ) || route is AppRoute.BulletinThread

        val target = when {
            route == AppRoute.Admin && !session.isAdmin -> {
                pendingAfterLogin = AppRoute.Admin
                AppRoute.AdminLogin
            }
            requiresAuth && !session.isAuthenticated -> {
                pendingAfterLogin = route
                AppRoute.Login
            }
            else -> route
        }
        currentRoute = target
        navController.navigate(target) {
            launchSingleTop = true
        }
    }

    SlutWalkAppShell(
        currentRoute = currentRoute,
        session = session,
        onNavigate = { navigate(it) },
        onSignOut = {
            viewModel.signOut {
                currentRoute = AppRoute.Home
                navController.navigate(AppRoute.Home) {
                    popUpTo(0) { inclusive = true }
                }
            }
        },
    ) {
        NavHost(
            navController = navController,
            startDestination = AppRoute.Home,
        ) {
            composable<AppRoute.Home> {
                currentRoute = AppRoute.Home
                HomeScreen(session = session, onNavigate = { navigate(it) })
            }
            composable<AppRoute.About> {
                currentRoute = AppRoute.About
                AboutScreen(onNavigate = { navigate(it) })
            }
            composable<AppRoute.Donate> {
                currentRoute = AppRoute.Donate
                DonateScreen(onNavigate = { navigate(it) })
            }
            composable<AppRoute.Privacy> {
                currentRoute = AppRoute.Privacy
                PrivacyScreen()
            }
            composable<AppRoute.Terms> {
                currentRoute = AppRoute.Terms
                TermsScreen()
            }
            composable<AppRoute.Accessibility> {
                currentRoute = AppRoute.Accessibility
                AccessibilityScreen()
            }
            composable<AppRoute.Login> {
                currentRoute = AppRoute.Login
                MemberLoginScreen(
                    session = session,
                    configured = viewModel.memberLoginConfigured,
                    onSignIn = viewModel::signInMember,
                    onEnterPreview = viewModel::enterPreviewSession,
                    onSignOut = { viewModel.signOut() },
                    onNavigate = { navigate(it) },
                    onAuthSuccess = {
                        val dest = pendingAfterLogin ?: AppRoute.Community
                        pendingAfterLogin = null
                        currentRoute = dest
                        navController.navigate(dest) {
                            popUpTo(AppRoute.Login) { inclusive = true }
                        }
                    },
                )
            }
            composable<AppRoute.AdminLogin> {
                currentRoute = AppRoute.AdminLogin
                AdminLoginScreen(
                    session = session,
                    configured = viewModel.adminLoginConfigured,
                    onSignIn = viewModel::signInAdmin,
                    onEnterPreview = viewModel::enterPreviewSession,
                    onSignOut = { viewModel.signOut() },
                    onNavigate = { navigate(it) },
                    onAuthSuccess = {
                        pendingAfterLogin = null
                        currentRoute = AppRoute.Admin
                        navController.navigate(AppRoute.Admin) {
                            popUpTo(AppRoute.AdminLogin) { inclusive = true }
                        }
                    },
                )
            }
            composable<AppRoute.Care> {
                currentRoute = AppRoute.Care
                CareScreen(onNavigate = { navigate(it) })
            }
            composable<AppRoute.Community> {
                currentRoute = AppRoute.Community
                CommunityGalleryScreen(assets = communityGallery, onNavigate = { navigate(it) })
            }
            composable<AppRoute.Bulletin> {
                currentRoute = AppRoute.Bulletin
                BulletinScreen(
                    session = session,
                    posts = filteredPosts,
                    query = bulletinQuery,
                    selectedCategory = bulletinCategory,
                    onQueryChange = viewModel::setBulletinQuery,
                    onCategoryChange = viewModel::setBulletinCategory,
                    onOpenThread = { postId -> navigate(AppRoute.BulletinThread(postId)) },
                    onCreatePost = viewModel::createPost,
                    onTogglePin = viewModel::togglePin,
                    onDeletePost = { id -> viewModel.deletePost(id) },
                    onSubmitReport = viewModel::submitReport,
                )
            }
            composable<AppRoute.BulletinThread> { backStackEntry ->
                val args = backStackEntry.toRoute<AppRoute.BulletinThread>()
                currentRoute = args
                val post by viewModel.observePost(args.postId).collectAsState(initial = null)
                val replies by viewModel.observeReplies(args.postId).collectAsState(initial = emptyList())
                BulletinThreadScreen(
                    post = post,
                    replies = replies,
                    session = session,
                    onBack = { navController.popBackStack() },
                    onAddReply = { text, cb -> viewModel.addReply(args.postId, text, cb) },
                    onDeleteReply = { replyId -> viewModel.deleteReply(args.postId, replyId) },
                    onDeletePost = { viewModel.deletePost(args.postId) { navController.popBackStack() } },
                    onSubmitReport = viewModel::submitReport,
                )
            }
            composable<AppRoute.Agreement> {
                currentRoute = AppRoute.Agreement
                CommunityAgreementScreen(
                    latestAcceptance = latestAgreement,
                    onAccept = viewModel::acceptAgreement,
                )
            }
            composable<AppRoute.Calendar> {
                currentRoute = AppRoute.Calendar
                CalendarScreen(
                    events = events,
                    session = session,
                    onRsvp = viewModel::rsvpEvent,
                    getShareableIcsUri = viewModel::getShareableIcsUri,
                )
            }
            composable<AppRoute.Chat> {
                currentRoute = AppRoute.Chat
                ChatScreen(
                    messages = chatMessages,
                    onSendMessage = viewModel::sendChatMessage,
                )
            }
            composable<AppRoute.AiChat> {
                currentRoute = AppRoute.AiChat
                AiChatScreen(
                    uiState = aiChat,
                    agents = agents,
                    aiConfigured = viewModel.aiConfigured,
                    onSelectAgent = viewModel::selectAiAgent,
                    onSendMessage = viewModel::sendAiMessage,
                    onClear = viewModel::clearAiConversation,
                )
            }
            composable<AppRoute.Archive> {
                currentRoute = AppRoute.Archive
                ArchiveScreen(
                    uploadedAssets = archiveGallery,
                    getBundledZineUri = viewModel::getShareableBundledZineUri,
                    getLocalFileUri = viewModel::getShareableLocalFileUri,
                )
            }
            composable<AppRoute.Shop> {
                currentRoute = AppRoute.Shop
                ShopScreen(products = products, onNavigate = { navigate(it) })
            }
            composable<AppRoute.Admin> {
                currentRoute = AppRoute.Admin
                AdminDashboardScreen(
                    posts = posts,
                    events = events,
                    products = products,
                    agents = agents,
                    galleryAssets = allGallery,
                    reports = reports,
                    observeAudit = viewModel::observeReportAudit,
                    onTogglePin = viewModel::togglePin,
                    onDeletePost = { id -> viewModel.deletePost(id) },
                    onUpdateReport = viewModel::updateReportStatus,
                    onSaveEvent = viewModel::saveEvent,
                    onToggleArchiveEvent = viewModel::toggleArchiveEvent,
                    onDeleteEvent = viewModel::deleteEvent,
                    onSaveProduct = viewModel::saveProduct,
                    onDeleteProduct = viewModel::deleteProduct,
                    onSaveAgent = viewModel::saveAgent,
                    onDeleteAgent = viewModel::deleteCustomAgent,
                    onUploadGallery = viewModel::uploadGalleryAsset,
                    onDeleteGallery = viewModel::deleteGalleryAsset,
                )
            }
        }
    }
}
