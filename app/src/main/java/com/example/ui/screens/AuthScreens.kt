package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AuthResult
import com.example.data.SessionState
import com.example.data.UserRole
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeaturedCard
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.Gold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberLoginScreen(
    session: SessionState,
    configured: Boolean,
    onSignIn: (String, (AuthResult) -> Unit) -> Unit,
    onEnterPreview: (UserRole, () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onAuthSuccess: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }

    fun submit() {
        if (password.isEmpty() || pending) return
        pending = true
        error = ""
        onSignIn(password) { result ->
            pending = false
            when (result) {
                is AuthResult.Success -> onAuthSuccess()
                is AuthResult.Failure -> error = result.message
                is AuthResult.RateLimited ->
                    error = "Too many sign-in attempts. Please wait ${result.retryAfterSeconds}s before trying again."
            }
        }
    }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            FeaturedCard {
                EyebrowText("Member access")
                Text(
                    text = "SIGN IN TO THE COMMUNITY HUB",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Member pages are protected by one shared password. Ask an organizer if you do not have it.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                if (session.isAuthenticated) {
                    NoticeBanner(
                        "You are signed in as ${if (session.isAdmin) "an administrator" else "a member"}" +
                            if (session.isLocalPreview) " (local preview session)." else ".",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryPillButton(
                            text = "Go to community hub",
                            onClick = { onNavigate(AppRoute.Community) },
                            tag = "goto_community_button",
                        )
                        SecondaryPillButton(
                            text = "Sign out",
                            onClick = onSignOut,
                            tag = "login_signout_button",
                        )
                    }
                } else if (configured) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; error = "" },
                        label = { Text("Member password") },
                        singleLine = true,
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { visible = !visible }) {
                                Icon(
                                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (visible) "Hide password" else "Show password",
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_password_input"),
                    )
                    if (error.isNotEmpty()) {
                        NoticeBanner(error, tone = NoticeTone.ERROR)
                    }
                    PrimaryPillButton(
                        text = if (pending) "Signing in…" else "Sign in",
                        enabled = !pending && password.isNotEmpty(),
                        icon = Icons.Filled.Lock,
                        onClick = { submit() },
                        tag = "member_signin_submit",
                    )
                } else {
                    NoticeBanner(
                        "No MEMBER_PASSWORD is configured in this build's .env secrets. For a gated build, set MEMBER_PASSWORD via the Secrets panel. This standalone Android rewrite stores data locally on your device.",
                    )
                    PrimaryPillButton(
                        text = "Enter local member preview",
                        icon = Icons.Filled.Lock,
                        onClick = { onEnterPreview(UserRole.MEMBER, onAuthSuccess) },
                        tag = "member_preview_button",
                    )
                }

                TextButton(
                    onClick = { onNavigate(AppRoute.AdminLogin) },
                    modifier = Modifier.testTag("goto_admin_login_link"),
                ) {
                    Text("Organizers sign in on the administrator page", color = Gold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminLoginScreen(
    session: SessionState,
    configured: Boolean,
    onSignIn: (String, (AuthResult) -> Unit) -> Unit,
    onEnterPreview: (UserRole, () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onAuthSuccess: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }

    fun submit() {
        if (password.isEmpty() || pending) return
        pending = true
        error = ""
        onSignIn(password) { result ->
            pending = false
            when (result) {
                is AuthResult.Success -> onAuthSuccess()
                is AuthResult.Failure -> error = result.message
                is AuthResult.RateLimited ->
                    error = "Too many sign-in attempts. Please wait ${result.retryAfterSeconds}s before trying again."
            }
        }
    }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            FeaturedCard {
                EyebrowText("Administrator access")
                Text(
                    text = "ORGANIZER SIGN IN",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Administrators can moderate the bulletin, manage events and the store, and upload archive material. This is a separate session from member access.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                if (session.isAdmin) {
                    NoticeBanner(
                        "You are signed in as an administrator" +
                            if (session.isLocalPreview) " (local preview session)." else ".",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryPillButton(
                            text = "Open admin dashboard",
                            onClick = { onNavigate(AppRoute.Admin) },
                            tag = "open_admin_dashboard_button",
                        )
                        SecondaryPillButton(
                            text = "Sign out",
                            onClick = onSignOut,
                            tag = "admin_signout_button",
                        )
                    }
                } else {
                    if (session.isAuthenticated) {
                        NoticeBanner("You are currently signed in as a member. Signing in here replaces that session with an administrator session.")
                    }
                    if (configured) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; error = "" },
                            label = { Text("Administrator password") },
                            singleLine = true,
                            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { visible = !visible }) {
                                    Icon(
                                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (visible) "Hide password" else "Show password",
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_password_input"),
                        )
                        if (error.isNotEmpty()) {
                            NoticeBanner(error, tone = NoticeTone.ERROR)
                        }
                        PrimaryPillButton(
                            text = if (pending) "Signing in…" else "Sign in",
                            enabled = !pending && password.isNotEmpty(),
                            icon = Icons.Filled.AdminPanelSettings,
                            onClick = { submit() },
                            tag = "admin_signin_submit",
                        )
                    } else {
                        NoticeBanner(
                            "No ADMIN_PASSWORD is configured in this build's .env secrets. For a gated build, set ADMIN_PASSWORD via the Secrets panel.",
                        )
                        PrimaryPillButton(
                            text = "Enter local organizer preview",
                            icon = Icons.Filled.AdminPanelSettings,
                            onClick = { onEnterPreview(UserRole.ADMIN, onAuthSuccess) },
                            tag = "admin_preview_button",
                        )
                    }
                }

                TextButton(onClick = { onNavigate(AppRoute.Login) }) {
                    Text("Looking for member access? Go to member sign in", color = Gold)
                }
            }
        }
    }
}
