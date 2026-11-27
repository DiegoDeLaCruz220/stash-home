package com.stash.feature.settings.homeserver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.stash.core.ui.components.GlassCard
import com.stash.data.download.homeserver.HomeServerClient
import com.stash.data.download.homeserver.HomeServerConfig
import com.stash.data.download.homeserver.HomeServerStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeServerViewModel @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
    private val backup: com.stash.data.download.homeserver.backup.HomeServerBackup,
    private val restarter: AppRestarter,
) : ViewModel() {

    val lastBackupAt: StateFlow<Long?> = store.lastBackupAt.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** After sign-in on a phone with an empty library: the server holds this person's backup. */
    private val _offerRestore = MutableStateFlow<com.stash.data.download.homeserver.backup.ServerBackupInfo?>(null)
    val offerRestore: StateFlow<com.stash.data.download.homeserver.backup.ServerBackupInfo?> = _offerRestore.asStateFlow()

    fun backupNow() = viewModelScope.launch {
        _busy.value = true
        _message.value = "Backing up…"
        _message.value = backup.upload() ?: "Backed up to your server"
        _busy.value = false
    }

    /** Replaces this phone's Stash with the server's copy, then restarts the app. */
    fun restore() = restore(merge = false)

    /** [merge]: add the server's library to this phone's (no restart); else replace this phone's. */
    fun restore(merge: Boolean) = viewModelScope.launch {
        _busy.value = true
        _message.value = if (merge) "Merging your library…" else "Restoring your library…"
        val problem = backup.restore(merge)
        _busy.value = false
        _offerRestore.value = null
        when {
            problem != null -> _message.value = problem
            merge -> { _message.value = "Merged your server library into this phone"; store.settleSignIn() }
            else -> restarter.restart()
        }
    }

    fun skipRestore() { _offerRestore.value = null; viewModelScope.launch { store.settleSignIn() } }
    val config: StateFlow<HomeServerConfig?> =
        store.config.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Saves the server only when it answers the login; otherwise says why. */
    fun connect(url: String, username: String, password: String) = viewModelScope.launch {
        _busy.value = true
        _message.value = null
        val trial = HomeServerConfig(url.trim().trimEnd('/'), username.trim(), password, downloadToServer = true, streamFromServer = true)
        val problem = client.ping(trial)
        if (problem == null) {
            // Signing in on a phone that already has a backup on the server: offer it before saving
            // the sign-in, so the sign-in screen stays up to ask.
            val existing = backup.info(trial)
            store.connect(url, username, password)
            if (existing?.exists == true) _offerRestore.value = existing
            _message.value = "Connected"
        } else {
            _message.value = problem
        }
        _busy.value = false
    }

    fun test() = viewModelScope.launch {
        _busy.value = true
        _message.value = client.ping() ?: "The server answered"
        _busy.value = false
    }

    fun disconnect() = viewModelScope.launch { store.disconnect(); _message.value = null }
    fun setDownloadToServer(on: Boolean) = viewModelScope.launch { store.setDownloadToServer(on) }
    fun setStreamFromServer(on: Boolean) = viewModelScope.launch { store.setStreamFromServer(on) }
}

/** Stash Home: the user's own server (octo-fiesta in front of Navidrome). */
@Composable
fun HomeServerCard(viewModel: HomeServerViewModel = hiltViewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val cfg = config ?: return

    GlassCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("Home server", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            if (cfg.isConnected) {
                Text(
                    "${cfg.username} on ${cfg.url}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Download to server",
                    detail = "Download saves the song in your server's library from Qobuz, not on this phone.",
                    checked = cfg.downloadToServer,
                    onChange = viewModel::setDownloadToServer,
                )
                ToggleRow(
                    title = "Stream through server",
                    detail = "Songs on your server play from it; others are fetched from Qobuz by your server. " +
                        "Without the server, Stash's usual sources take over.",
                    checked = cfg.streamFromServer,
                    onChange = viewModel::setStreamFromServer,
                )
                val lastBackup by viewModel.lastBackupAt.collectAsStateWithLifecycle()
                Text(
                    lastBackup?.let {
                        "Your library, history, playlists, settings and logins are kept on your server. Last backup " +
                            android.text.format.DateUtils.getRelativeTimeSpanString(it)
                    } ?: "Your library, history, playlists, settings and logins are kept on your server. No backup yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = viewModel::backupNow, enabled = !busy) { Text("Back up now") }
                    TextButton(onClick = viewModel::restore, enabled = !busy) { Text("Restore") }
                    TextButton(onClick = viewModel::test, enabled = !busy) { Text("Test") }
                }
                TextButton(onClick = viewModel::disconnect) { Text("Sign out") }
            } else {
                Text(
                    "Your own Subsonic server. Point it at octo-fiesta, for example http://100.95.181.104:5274.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var url by remember { mutableStateOf("") }
                var user by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Server address") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = user, onValueChange = { user = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Username") }, singleLine = true,
                )
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = { viewModel.connect(url, user, password) }, enabled = !busy) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Connecting")
                    } else {
                        Text("Connect")
                    }
                }
            }
            message?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
    Spacer(Modifier.height(6.dp))
}
