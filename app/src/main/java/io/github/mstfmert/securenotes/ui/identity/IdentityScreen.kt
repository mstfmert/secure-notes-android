package io.github.mstfmert.securenotes.ui.identity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mstfmert.securenotes.core.hexToBytes
import io.github.mstfmert.securenotes.core.shortFingerprint
import io.github.mstfmert.securenotes.data.Peer

@Composable
fun IdentityRoute(onBack: () -> Unit, viewModel: IdentityViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    IdentityScreen(
        state = state,
        onBack = onBack,
        onNameChange = viewModel::setDisplayName,
        onScreenSecurityChange = viewModel::setScreenSecurity,
        onToggleVerified = { peer -> viewModel.setVerified(peer, !peer.verified) },
        onForget = viewModel::forget,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentityScreen(
    state: IdentityUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onScreenSecurityChange: (Boolean) -> Unit,
    onToggleVerified: (Peer) -> Unit,
    onForget: (Peer) -> Unit,
) {
    var nameDraft by remember(state.displayName) { mutableStateOf(state.displayName) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Identity & devices") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Name shown to nearby devices") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onNameChange(nameDraft) }, enabled = nameDraft.isNotBlank() && nameDraft != state.displayName) {
                    Text("Save")
                }
            }

            Text("Your identity key", style = MaterialTheme.typography.titleMedium)
            OutlinedCard(Modifier.fillMaxWidth()) {
                Text(
                    text = state.identityFingerprint,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp).testTag(IdentityTestTags.FINGERPRINT),
                )
            }
            Text(
                "X25519 public key. The private half is generated on this device and stored encrypted " +
                    "with a hardware-backed Android Keystore key.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Card(Modifier.fillMaxWidth()) {
                ListItem(
                    supportingContent = { Text("Block screenshots and hide content in Recents") },
                    trailingContent = {
                        Switch(
                            checked = state.screenSecurity,
                            onCheckedChange = onScreenSecurityChange,
                            modifier = Modifier.testTag(IdentityTestTags.SCREEN_SECURITY),
                        )
                    },
                ) { Text("Screen security") }
            }

            Text("Devices you exchanged keys with", style = MaterialTheme.typography.titleMedium)
            if (state.peers.isEmpty()) {
                Text(
                    "None yet. Use Nearby share to connect to another phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.peers.forEach { peer ->
                Card(Modifier.fillMaxWidth()) {
                    ListItem(
                        leadingContent = {
                            Icon(
                                if (peer.verified) Icons.Outlined.GppGood else Icons.Outlined.GppMaybe,
                                contentDescription = if (peer.verified) "Verified" else "Not verified",
                                tint = if (peer.verified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            )
                        },
                        supportingContent = {
                            Text(peer.identityKeyHex.hexToBytes().shortFingerprint(), fontFamily = FontFamily.Monospace)
                        },
                        trailingContent = {
                            Row {
                                TextButton(onClick = { onToggleVerified(peer) }) { Text(if (peer.verified) "Unverify" else "Verify") }
                                IconButton(onClick = { onForget(peer) }) { Icon(Icons.Outlined.Delete, "Forget device") }
                            }
                        },
                    ) { Text(peer.displayName) }
                }
            }
        }
    }
}

object IdentityTestTags {
    const val FINGERPRINT = "identity_fingerprint"
    const val SCREEN_SECURITY = "identity_screen_security"
}
