package com.kvmusic.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kvmusic.app.data.api.InnerTubeMusicClient
import com.kvmusic.app.data.api.RetrofitClient
import com.kvmusic.app.data.repository.AuthRepository
import com.kvmusic.app.data.update.AppUpdateInfo
import com.kvmusic.app.data.update.UpdateChecker
import com.kvmusic.app.ui.components.AppleGroupCard
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.LocalAdaptiveLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val tag: String, val checkedAt: String) : UpdateUiState
    data class Available(val info: AppUpdateInfo, val checkedAt: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

private fun nowStamp(): String =
    SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()).format(Date())

@Composable
fun SettingsScreen(
    authRepo: AuthRepository,
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val layout = LocalAdaptiveLayout.current

    var serverUrl by remember { mutableStateOf(RetrofitClient.getBaseUrl()) }
    var saveSuccess by remember { mutableStateOf(false) }

    var warpBypassEnabled by remember { mutableStateOf(RetrofitClient.isWarpBypassEnabled()) }
    var warpProxyInput by remember { mutableStateOf(RetrofitClient.getWarpProxyUrl()) }
    var warpProxySaved by remember { mutableStateOf(false) }
    var serverWarpStatus by remember { mutableStateOf<String?>(null) }
    var isCheckingWarp by remember { mutableStateOf(false) }

    var pairCodeInput by remember { mutableStateOf("") }
    var pairStatusMessage by remember { mutableStateOf<String?>(null) }

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val currentUser by authRepo.currentUser.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val installedVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (_: Exception) {
            "?"
        }
    }
    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var notesExpanded by remember { mutableStateOf(false) }

    fun checkForUpdates() {
        coroutineScope.launch {
            updateState = UpdateUiState.Checking
            notesExpanded = false
            val latest = UpdateChecker.fetchLatest()
            updateState = when {
                latest == null || latest.tag.isBlank() ->
                    UpdateUiState.Error("Couldn't reach the update server. Check your connection and try again.")
                UpdateChecker.isNewer(latest.tag, installedVersion) ->
                    UpdateUiState.Available(latest, nowStamp())
                else ->
                    UpdateUiState.UpToDate(latest.tag, nowStamp())
            }
        }
    }

    val appleTextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.separator,
        focusedContainerColor = colors.bgTertiary,
        unfocusedContainerColor = colors.bgTertiary,
        focusedTextColor = colors.labelPrimary,
        unfocusedTextColor = colors.labelPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.labelSecondary,
        cursorColor = colors.accent
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                .padding(top = topContentPadding)
                .padding(
                    start = layout.horizontalPadding,
                    end = layout.horizontalPadding,
                    top = 12.dp,
                    bottom = layout.bottomContentOverlayPadding
                )
        ) {
            Text(
                text = "Settings",
                style = type.largeTitle,
                color = colors.labelPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Server host, playback routing, account & updates",
                style = type.subhead,
                color = colors.labelSecondary
            )

            Spacer(modifier = Modifier.height(22.dp))
            SettingsGroupHeader("Server & Network")

            // 1. Server URL Card
            AppleGroupCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = "Server",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "KV Music Server Host",
                            style = type.headline,
                            color = colors.labelPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Connect to your self-hosted Docker or NAS backend server",
                        style = type.subhead,
                        color = colors.labelSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it; saveSuccess = false },
                        label = { Text("Server URL (e.g. http://192.168.1.50:8080)") },
                        singleLine = true,
                        colors = appleTextFieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            RetrofitClient.setBaseUrl(serverUrl)
                            saveSuccess = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentButtonBg,
                            contentColor = colors.accentButtonText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.End)
                            .heightIn(min = 44.dp)
                    ) {
                        if (saveSuccess) {
                            Icon(
                                imageVector = YtmIcons.Check24,
                                contentDescription = "Saved",
                                tint = colors.accentButtonText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saved & Connected", fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Save & Connect", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1B. YouTube IP Block Bypass
            AppleGroupCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VpnLock,
                            contentDescription = "YouTube IP Bypass",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "YouTube IP Block Bypass",
                            style = type.headline,
                            color = colors.labelPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = if (warpBypassEnabled || warpProxyInput.isNotBlank()) {
                                colors.signalGreen.copy(alpha = 0.16f)
                            } else {
                                colors.bgTertiary
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = when {
                                    warpProxyInput.isNotBlank() -> "WARP PROXY"
                                    warpBypassEnabled -> "BYPASS ON"
                                    else -> "SERVER ONLY"
                                },
                                color = if (warpBypassEnabled || warpProxyInput.isNotBlank()) colors.signalGreen else colors.labelSecondary,
                                style = type.caption2,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Matches KV-Tube's WARP MASQUE & InnerTube IP-symmetry architecture so playback works even if the NAS IPv4 is blocked.",
                        style = type.subhead,
                        color = colors.labelSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Direct InnerTube + Failover",
                                style = type.callout,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.labelPrimary
                            )
                            Text(
                                text = "Uses server WARP & local cache first, then fails over to Direct InnerTube.",
                                style = type.footnote,
                                color = colors.labelSecondary
                            )
                        }
                        Switch(
                            checked = warpBypassEnabled,
                            onCheckedChange = { enabled ->
                                warpBypassEnabled = enabled
                                RetrofitClient.setWarpBypassEnabled(enabled)
                                InnerTubeMusicClient.clearCache()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.accentButtonText,
                                checkedTrackColor = colors.signalGreen,
                                uncheckedThumbColor = colors.labelSecondary,
                                uncheckedTrackColor = colors.bgTertiary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = warpProxyInput,
                        onValueChange = { warpProxyInput = it; warpProxySaved = false },
                        label = { Text("Optional WARP / HTTP Proxy (e.g. http://192.168.1.50:29083)") },
                        singleLine = true,
                        colors = appleTextFieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (serverWarpStatus != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = serverWarpStatus!!,
                            color = if (serverWarpStatus!!.contains("WARP active")) colors.signalGreen else colors.labelSecondary,
                            style = type.footnote
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    isCheckingWarp = true
                                    serverWarpStatus = withContext(Dispatchers.IO) {
                                        try {
                                            val client = OkHttpClient.Builder()
                                                .connectTimeout(5, TimeUnit.SECONDS)
                                                .readTimeout(5, TimeUnit.SECONDS)
                                                .build()
                                            val req = Request.Builder()
                                                .url("${RetrofitClient.getBaseUrl()}/api/settings/cookies")
                                                .build()
                                            client.newCall(req).execute().use { resp ->
                                                if (!resp.isSuccessful) {
                                                    return@withContext "Server check HTTP ${resp.code}"
                                                }
                                                val json = JSONObject(resp.body?.string().orEmpty())
                                                val warpOn = json.optBoolean("warp_active", false)
                                                val ipv6On = json.optBoolean("ipv6_routable", false)
                                                val cookiesOn = json.optBoolean("is_authenticated", false)
                                                when {
                                                    warpOn -> "Server: WARP active (${json.optString("warp_proxy", "29083")})"
                                                    ipv6On -> "Server: Native IPv6 routable"
                                                    cookiesOn -> "Server: Authenticated cookies loaded (no WARP detected)"
                                                    else -> "Server: No WARP/IPv6 reported — Android Direct InnerTube bypass handles playback"
                                                }
                                            }
                                        } catch (e: Exception) {
                                            "Could not query server WARP status: ${e.message ?: "offline"}"
                                        }
                                    }
                                    isCheckingWarp = false
                                }
                            },
                            enabled = !isCheckingWarp,
                            border = BorderStroke(0.5.dp, colors.separator),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.bgTertiary,
                                contentColor = colors.labelPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        ) {
                            Text(
                                text = if (isCheckingWarp) "Checking..." else "Check Server WARP",
                                fontWeight = FontWeight.Medium,
                                style = type.footnote
                            )
                        }

                        Button(
                            onClick = {
                                RetrofitClient.setWarpProxyUrl(warpProxyInput)
                                warpProxyInput = RetrofitClient.getWarpProxyUrl()
                                InnerTubeMusicClient.clearCache()
                                warpProxySaved = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentButtonBg,
                                contentColor = colors.accentButtonText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(
                                text = if (warpProxySaved) "Saved" else "Save Proxy",
                                fontWeight = FontWeight.SemiBold,
                                style = type.subhead
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            SettingsGroupHeader("Account & Pairing")

            // 2. Account Card
            AppleGroupCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = YtmIcons.PersonAudio24,
                            contentDescription = "Account",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Account",
                            style = type.headline,
                            color = colors.labelPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val user = currentUser
                    if (user != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentButtonBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = user.name.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                    style = type.headline,
                                    color = colors.accentButtonText
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = user.name,
                                    style = type.headline,
                                    color = colors.labelPrimary
                                )
                                Text(
                                    text = user.email,
                                    style = type.footnote,
                                    color = colors.labelSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { authRepo.logout() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.signalRed,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text("Sign Out", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        if (isRegisterMode) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                colors = appleTextFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Email Address") },
                            singleLine = true,
                            colors = appleTextFieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            colors = appleTextFieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (authError != null) {
                            Text(text = authError!!, color = colors.signalRed, style = type.footnote)
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(onClick = { isRegisterMode = !isRegisterMode }) {
                                Text(
                                    text = if (isRegisterMode) "Already have an account? Sign In" else "Create Account",
                                    color = colors.accent,
                                    style = type.subhead,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        authError = null
                                        if (isRegisterMode) {
                                            val res = authRepo.register(nameInput, emailInput, passwordInput)
                                            if (res.isFailure) {
                                                authError = res.exceptionOrNull()?.message ?: "Registration failed"
                                            } else {
                                                passwordInput = ""
                                            }
                                        } else {
                                            val res = authRepo.login(emailInput, passwordInput)
                                            if (res.isFailure) {
                                                authError = res.exceptionOrNull()?.message ?: "Login failed"
                                            } else {
                                                passwordInput = ""
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentButtonBg,
                                    contentColor = colors.accentButtonText
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Text(
                                    text = if (isRegisterMode) "Register" else "Sign In",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Cross-Device Pairing Card
            AppleGroupCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.QrCode,
                            contentDescription = "Pairing",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Cross-Device Pairing",
                            style = type.headline,
                            color = colors.labelPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Link your account across devices using a 6-digit pair code",
                        style = type.subhead,
                        color = colors.labelSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = pairCodeInput,
                            onValueChange = { pairCodeInput = it },
                            label = { Text("Enter 6-digit Pair Code") },
                            singleLine = true,
                            colors = appleTextFieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val res = authRepo.linkPairCode(pairCodeInput)
                                    pairStatusMessage = if (res.isSuccess) {
                                        "Device paired successfully!"
                                    } else {
                                        res.exceptionOrNull()?.message ?: "Invalid pair code"
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentButtonBg,
                                contentColor = colors.accentButtonText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Text("Link", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (pairStatusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = pairStatusMessage!!,
                            color = if (pairStatusMessage!!.contains("successfully")) colors.signalGreen else colors.signalRed,
                            style = type.footnote
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            SettingsGroupHeader("Software Update")

            // 4. App Updates Card
            AppleGroupCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "App updates",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "App Updates",
                            style = type.headline,
                            color = colors.labelPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = if (updateState is UpdateUiState.Available) colors.accentButtonBg else colors.bgTertiary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (updateState is UpdateUiState.Available) "NEW" else "v$installedVersion",
                                color = if (updateState is UpdateUiState.Available) colors.accentButtonText else colors.labelSecondary,
                                style = type.caption2,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val available = updateState as? UpdateUiState.Available
                    val statusText = when (val s = updateState) {
                        is UpdateUiState.Idle -> "Check whether a newer release is available"
                        is UpdateUiState.Checking -> "Checking GitHub and Forgejo releases…"
                        is UpdateUiState.UpToDate -> "You're up to date (${s.tag}) · checked ${s.checkedAt}"
                        is UpdateUiState.Available -> "${s.info.name} is available · checked ${s.checkedAt}"
                        is UpdateUiState.Error -> s.message
                    }
                    Text(
                        text = statusText,
                        style = type.subhead,
                        color = if (updateState is UpdateUiState.Error) colors.signalRed else colors.labelSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { checkForUpdates() },
                            enabled = updateState !is UpdateUiState.Checking,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentButtonBg,
                                contentColor = colors.accentButtonText,
                                disabledContainerColor = colors.bgTertiary,
                                disabledContentColor = colors.labelTertiary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        ) {
                            if (updateState is UpdateUiState.Checking) {
                                CircularProgressIndicator(
                                    color = colors.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking…", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Check",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Check for Updates", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        val pending = updateState as? UpdateUiState.Available
                        if (pending != null) {
                            OutlinedButton(
                                onClick = {
                                    val url = pending.info.apkUrl ?: pending.info.pageUrl
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                border = BorderStroke(0.5.dp, colors.separator),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.bgTertiary,
                                    contentColor = colors.labelPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            ) {
                                Icon(
                                    imageVector = YtmIcons.Download24,
                                    contentDescription = "Download",
                                    tint = colors.labelPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (available != null && available.info.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { notesExpanded = !notesExpanded }) {
                            Text(
                                text = if (notesExpanded) "Hide What's New" else "See What's New",
                                color = colors.accent,
                                style = type.subhead,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (notesExpanded) {
                            Surface(
                                color = colors.bgTertiary,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, colors.separator),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = available.info.notes,
                                    color = colors.labelPrimary,
                                    style = type.footnote,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = AppleTheme.typography.caption2,
        color = AppleTheme.colors.labelTertiary,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}
