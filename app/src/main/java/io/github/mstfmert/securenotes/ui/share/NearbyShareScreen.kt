package io.github.mstfmert.securenotes.ui.share

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mstfmert.securenotes.share.NearbyEndpoint
import io.github.mstfmert.securenotes.share.PeerSession
import io.github.mstfmert.securenotes.share.PeerTrust
import io.github.mstfmert.securenotes.share.SessionStatus
import io.github.mstfmert.securenotes.share.ShareEvent
import io.github.mstfmert.securenotes.share.ShareMode
import io.github.mstfmert.securenotes.ui.components.SafetyNumberCard

@Composable
fun NearbyShareRoute(onBack: () -> Unit, viewModel: NearbyShareViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pendingAction = remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        if (results.values.all { it }) pendingAction.value?.invoke()
        pendingAction.value = null
    }
    fun withPermissions(action: () -> Unit) {
        val missing = nearbyPermissions().filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) action() else {
            pendingAction.value = action
            launcher.launch(missing.toTypedArray())
        }
    }
    NearbyShareScreen(
        state = state,
        onBack = onBack,
        onAdvertise = { withPermissions { viewModel.startAdvertising() } },
        onDiscover = { withPermissions { viewModel.startDiscovery() } },
        onConnect = viewModel::connect,
        onVerify = viewModel::markVerified,
        onSendNote = viewModel::sendNote,
        onDisconnect = viewModel::disconnect,
        onEventShown = viewModel::consumeEvent,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyShareScreen(
    state: NearbyShareUiState,
    onBack: () -> Unit,
    onAdvertise: () -> Unit,
    onDiscover: () -> Unit,
    onConnect: (NearbyEndpoint) -> Unit,
    onVerify: () -> Unit,
    onSendNote: () -> Unit,
    onDisconnect: () -> Unit,
    onEventShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val event = state.share.lastEvent
    LaunchedEffect(event) {
        if (event != null) {
            snackbar.showSnackbar(event.toMessage())
            onEventShown()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nearby share") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Share notes with a phone next to you, without the internet. Notes are encrypted end to end " +
                    "with keys only the two devices have.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.noteToShare?.let { note ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    ListItem(
                        overlineContent = { Text("Ready to share") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    ) { Text(note.title.ifBlank { "Untitled" }) }
                }
            }

            val session = state.share.session
            if (session == null) {
                DiscoverySection(state, onAdvertise, onDiscover, onConnect)
            } else {
                SessionSection(
                    session = session,
                    canSend = state.noteToShare != null,
                    onVerify = onVerify,
                    onSendNote = onSendNote,
                    onDisconnect = onDisconnect,
                )
            }
        }
    }
}

@Composable
private fun DiscoverySection(
    state: NearbyShareUiState,
    onAdvertise: () -> Unit,
    onDiscover: () -> Unit,
    onConnect: (NearbyEndpoint) -> Unit,
) {
    Text("You appear as \"${state.localName}\"", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = onAdvertise, modifier = Modifier.weight(1f).testTag(ShareTestTags.ADVERTISE)) {
            Icon(Icons.Outlined.Visibility, null)
            Spacer(Modifier.size(8.dp))
            Text("Be visible")
        }
        Button(onClick = onDiscover, modifier = Modifier.weight(1f).testTag(ShareTestTags.DISCOVER)) {
            Icon(Icons.Outlined.WifiFind, null)
            Spacer(Modifier.size(8.dp))
            Text("Find devices")
        }
    }
    when (state.share.mode) {
        ShareMode.Idle -> Unit
        ShareMode.Advertising -> StatusLine("Waiting for a nearby device to connect…")
        ShareMode.Discovering -> StatusLine("Looking for devices…")
    }
    state.share.endpoints.forEach { endpoint ->
        Card(Modifier.fillMaxWidth().testTag(ShareTestTags.endpoint(endpoint.endpointId))) {
            ListItem(
                leadingContent = { Icon(Icons.Outlined.PhoneAndroid, null) },
                trailingContent = { TextButton(onClick = { onConnect(endpoint) }) { Text("Connect") } },
            ) { Text(endpoint.name) }
        }
    }
}

@Composable
private fun StatusLine(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun SessionSection(
    session: PeerSession,
    canSend: Boolean,
    onVerify: () -> Unit,
    onSendNote: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Text(session.peerName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    when (session.status) {
        SessionStatus.Connecting -> StatusLine("Connecting…")
        SessionStatus.Handshaking -> StatusLine("Exchanging keys…")
        SessionStatus.Secure -> {
            TrustBanner(session.trust ?: PeerTrust.New)
            Text(
                "Compare this safety number with the screen of the other phone. If every digit matches, " +
                    "nobody can read or change what you send.",
                style = MaterialTheme.typography.bodyMedium,
            )
            session.safetyNumber?.let { SafetyNumberCard(it.groups) }
            if (session.trust != PeerTrust.Verified) {
                OutlinedButton(onClick = onVerify, modifier = Modifier.fillMaxWidth().testTag(ShareTestTags.VERIFY)) {
                    Icon(Icons.Outlined.GppGood, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Numbers match, mark as verified")
                }
            }
            Button(
                onClick = onSendNote,
                enabled = canSend,
                modifier = Modifier.fillMaxWidth().testTag(ShareTestTags.SEND),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, null)
                Spacer(Modifier.size(8.dp))
                Text(if (canSend) "Send encrypted note" else "Open a note and tap share to send it")
            }
        }
    }
    TextButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) { Text("Disconnect") }
}

@Composable
private fun TrustBanner(trust: PeerTrust) {
    val (icon, text, color) = when (trust) {
        PeerTrust.Verified -> Triple(Icons.Outlined.GppGood, "Verified device", MaterialTheme.colorScheme.primary)
        PeerTrust.Unverified -> Triple(Icons.Outlined.GppMaybe, "Known device, not verified yet", MaterialTheme.colorScheme.tertiary)
        PeerTrust.New -> Triple(Icons.Outlined.GppMaybe, "New device, not verified", MaterialTheme.colorScheme.tertiary)
        PeerTrust.KeyChanged -> Triple(
            Icons.Outlined.WarningAmber,
            "Warning: this name was verified before with a different key",
            MaterialTheme.colorScheme.error,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag(ShareTestTags.TRUST)) {
        Icon(icon, null, tint = color)
        Spacer(Modifier.size(8.dp))
        Text(text, color = color, style = MaterialTheme.typography.titleSmall)
    }
}

private fun ShareEvent.toMessage(): String = when (this) {
    is ShareEvent.NoteSent -> "Sent \"$title\""
    is ShareEvent.NoteDelivered -> "\"$title\" delivered and decrypted"
    is ShareEvent.NoteReceived -> "Received \"$title\" from $from"
    is ShareEvent.SecurityError -> "Security check failed: $reason. Session closed."
    is ShareEvent.Error -> reason
}

object ShareTestTags {
    const val ADVERTISE = "share_advertise"
    const val DISCOVER = "share_discover"
    const val VERIFY = "share_verify"
    const val SEND = "share_send"
    const val TRUST = "share_trust"
    fun endpoint(id: String) = "share_endpoint_$id"
}
