package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SessionState
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.Cream
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.Magenta
import com.example.ui.theme.MutedCream
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SurfaceCard
import kotlinx.coroutines.launch

data class PrimaryNavItem(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val PRIMARY_TABS = listOf(
    PrimaryNavItem(AppRoute.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    PrimaryNavItem(AppRoute.Bulletin, "Bulletin", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_bulletin"),
    PrimaryNavItem(AppRoute.Calendar, "Calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
    PrimaryNavItem(AppRoute.Care, "Care", Icons.Filled.VolunteerActivism, Icons.Outlined.VolunteerActivism, "nav_care"),
    PrimaryNavItem(AppRoute.Chat, "Chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Filled.Chat, "nav_chat"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlutWalkAppShell(
    currentRoute: AppRoute,
    session: SessionState,
    onNavigate: (AppRoute) -> Unit,
    onSignOut: () -> Unit,
    content: @Composable () -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateAndClose(route: AppRoute) {
        scope.launch { drawerState.close() }
        onNavigate(route)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SurfaceCard,
                drawerContentColor = Cream,
                windowInsets = WindowInsets.safeDrawing,
                modifier = Modifier.width(300.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = "\$LUTWALK DENVER",
                        style = MaterialTheme.typography.titleLarge,
                        color = Cream,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    Text(
                        text = if (session.isAuthenticated) {
                            "${session.role?.displayLabel ?: "Member"}${if (session.isLocalPreview) " (local preview)" else ""}"
                        } else {
                            "Public visitor"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Gold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    HorizontalDivider(color = LineSubtle, modifier = Modifier.padding(vertical = 12.dp))

                    val itemColors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = Magenta.copy(alpha = 0.25f),
                        selectedTextColor = Cream,
                        selectedIconColor = Gold,
                        unselectedTextColor = MutedCream,
                        unselectedIconColor = MutedCream,
                    )

                    DrawerLink("About", Icons.Filled.Info, currentRoute == AppRoute.About, itemColors) {
                        navigateAndClose(AppRoute.About)
                    }
                    DrawerLink("Care & Organizing", Icons.Filled.VolunteerActivism, currentRoute == AppRoute.Care, itemColors) {
                        navigateAndClose(AppRoute.Care)
                    }
                    DrawerLink("Shared Gallery", Icons.Filled.Collections, currentRoute == AppRoute.Community, itemColors) {
                        navigateAndClose(AppRoute.Community)
                    }
                    DrawerLink("Bulletin", Icons.Filled.Forum, currentRoute == AppRoute.Bulletin, itemColors) {
                        navigateAndClose(AppRoute.Bulletin)
                    }
                    DrawerLink("Community Agreement", Icons.Filled.Gavel, currentRoute == AppRoute.Agreement, itemColors) {
                        navigateAndClose(AppRoute.Agreement)
                    }
                    DrawerLink("Calendar", Icons.Filled.CalendarMonth, currentRoute == AppRoute.Calendar, itemColors) {
                        navigateAndClose(AppRoute.Calendar)
                    }
                    DrawerLink("Member Chat", Icons.AutoMirrored.Filled.Chat, currentRoute == AppRoute.Chat, itemColors) {
                        navigateAndClose(AppRoute.Chat)
                    }
                    DrawerLink("AI Assistant", Icons.Filled.AutoAwesome, currentRoute == AppRoute.AiChat, itemColors) {
                        navigateAndClose(AppRoute.AiChat)
                    }
                    DrawerLink("Archive & Zines", Icons.Filled.Collections, currentRoute == AppRoute.Archive, itemColors) {
                        navigateAndClose(AppRoute.Archive)
                    }
                    DrawerLink("Store / Zines", Icons.Filled.Storefront, currentRoute == AppRoute.Shop, itemColors) {
                        navigateAndClose(AppRoute.Shop)
                    }
                    DrawerLink("Donate", Icons.Filled.VolunteerActivism, currentRoute == AppRoute.Donate, itemColors) {
                        navigateAndClose(AppRoute.Donate)
                    }

                    HorizontalDivider(color = LineSubtle, modifier = Modifier.padding(vertical = 10.dp))

                    if (session.isAdmin) {
                        DrawerLink("Admin Dashboard", Icons.Filled.AdminPanelSettings, currentRoute == AppRoute.Admin, itemColors) {
                            navigateAndClose(AppRoute.Admin)
                        }
                    } else {
                        DrawerLink("Organizer Sign In", Icons.Filled.AdminPanelSettings, currentRoute == AppRoute.AdminLogin, itemColors) {
                            navigateAndClose(AppRoute.AdminLogin)
                        }
                    }

                    HorizontalDivider(color = LineSubtle, modifier = Modifier.padding(vertical = 10.dp))
                    Text(
                        text = "LEGAL & ACCESS",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    DrawerLink("Privacy Policy", Icons.Filled.Policy, currentRoute == AppRoute.Privacy, itemColors) {
                        navigateAndClose(AppRoute.Privacy)
                    }
                    DrawerLink("Terms of Service", Icons.Outlined.Lock, currentRoute == AppRoute.Terms, itemColors) {
                        navigateAndClose(AppRoute.Terms)
                    }
                    DrawerLink("Accessibility", Icons.Outlined.AccessibilityNew, currentRoute == AppRoute.Accessibility, itemColors) {
                        navigateAndClose(AppRoute.Accessibility)
                    }

                    if (session.isAuthenticated) {
                        Spacer(Modifier.height(12.dp))
                        NavigationDrawerItem(
                            label = { Text("Sign out") },
                            selected = false,
                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                            colors = itemColors,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onSignOut()
                            },
                        )
                    }
                }
            }
        },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            PosterBackground {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Obsidian.copy(alpha = 0.94f),
                                titleContentColor = Cream,
                                navigationIconContentColor = Cream,
                                actionIconContentColor = Gold,
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_menu_button"),
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                                }
                            },
                            title = {
                                Text(
                                    text = "\$LUTWALK DENVER",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Cream,
                                )
                            },
                            actions = {
                                if (session.isAuthenticated) {
                                    if (session.isAdmin) {
                                        IconButton(
                                            onClick = { onNavigate(AppRoute.Admin) },
                                            modifier = Modifier.testTag("topbar_admin_button"),
                                        ) {
                                            Icon(
                                                Icons.Filled.AdminPanelSettings,
                                                contentDescription = "Admin dashboard",
                                                tint = Gold,
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.testTag("topbar_signout_button"),
                                    ) {
                                        Text("Sign out", color = Cream)
                                    }
                                } else {
                                    TextButton(
                                        onClick = { onNavigate(AppRoute.Login) },
                                        modifier = Modifier.testTag("topbar_signin_button"),
                                    ) {
                                        Text("Sign in", color = Gold)
                                    }
                                }
                            },
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            Surface(
                                color = Obsidian.copy(alpha = 0.96f),
                                border = BorderStroke(1.dp, LineSubtle),
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                ) {
                                    PRIMARY_TABS.forEach { item ->
                                        val selected = currentRoute == item.route ||
                                            (item.route == AppRoute.Bulletin && currentRoute is AppRoute.BulletinThread)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { onNavigate(item.route) },
                                            icon = {
                                                Icon(
                                                    if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label,
                                                )
                                            },
                                            label = { Text(item.label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Cream,
                                                selectedTextColor = Gold,
                                                indicatorColor = Magenta,
                                                unselectedIconColor = MutedCream,
                                                unselectedTextColor = MutedCream,
                                            ),
                                            modifier = Modifier.testTag(item.tag),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = Obsidian.copy(alpha = 0.94f),
                                contentColor = Cream,
                            ) {
                                Spacer(Modifier.height(8.dp))
                                PRIMARY_TABS.forEach { item ->
                                    val selected = currentRoute == item.route ||
                                        (item.route == AppRoute.Bulletin && currentRoute is AppRoute.BulletinThread)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { onNavigate(item.route) },
                                        icon = {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                            )
                                        },
                                        label = { Text(item.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = Cream,
                                            selectedTextColor = Gold,
                                            indicatorColor = Magenta,
                                            unselectedIconColor = MutedCream,
                                            unselectedTextColor = MutedCream,
                                        ),
                                        modifier = Modifier.testTag(item.tag),
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerLink(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    colors: androidx.compose.material3.NavigationDrawerItemColors,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Icon(icon, contentDescription = null) },
        selected = selected,
        colors = colors,
        onClick = onClick,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}
