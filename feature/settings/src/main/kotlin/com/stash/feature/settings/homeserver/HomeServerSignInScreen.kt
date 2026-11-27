package com.stash.feature.settings.homeserver

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Stash Home's sign-in: shown before the app until this phone is signed in to a home server, or
 * the listener chooses to go without one. Each person in the family signs in with their own
 * account on the server (a Navidrome user), so their library, likes and history stay theirs.
 */
@Composable
fun HomeServerSignInScreen(
    onDone: () -> Unit,
    onSkip: () -> Unit,
    viewModel: HomeServerViewModel = hiltViewModel(),
) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val offerRestore by viewModel.offerRestore.collectAsStateWithLifecycle()
    // Signed in: straight in, unless the server holds a backup to offer first.
    LaunchedEffect(config?.isConnected, offerRestore, busy) {
        if (config?.isConnected == true && offerRestore == null && !busy) onDone()
    }
    offerRestore?.let { info ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("Restore your library?") },
            text = {
                Text(
                    "Your server has your Stash from " +
                        (info.updatedAtMs?.let { android.text.format.DateUtils.getRelativeTimeSpanString(it).toString() } ?: "before") +
                        ": library, playlists, history, settings and logins.\n\nReplace puts this phone back exactly as it was " +
                        "(Stash restarts). Merge adds your server library and logins to what's already here.",
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { viewModel.restore(merge = false) }, enabled = !busy) { Text("Replace") }
                    TextButton(onClick = { viewModel.restore(merge = true) }, enabled = !busy) { Text("Merge") }
                    TextButton(onClick = viewModel::skipRestore, enabled = !busy) { Text("Start fresh") }
                }
            },
        )
    }

    var url by rememberSaveable { mutableStateOf(DEFAULT_URL) }
    var user by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.22f), colors.background, colors.background))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Stash Home", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Text(
                "Sign in to your family's music server. Your downloads go to its library, and songs on it play from it.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = user, onValueChange = { user = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Username") }, singleLine = true, shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Password") }, singleLine = true, shape = RoundedCornerShape(14.dp),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (!busy) viewModel.connect(url, user, password) }),
            )
            OutlinedTextField(
                value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Server address") }, singleLine = true, shape = RoundedCornerShape(14.dp),
                supportingText = { Text("Your server over Tailscale") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            AnimatedVisibility(visible = message != null && config?.isConnected != true, enter = fadeIn(), exit = fadeOut()) {
                Text(message.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = colors.error)
            }
            Button(
                onClick = { viewModel.connect(url, user, password) },
                enabled = !busy && user.isNotBlank() && password.isNotBlank() && url.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(),
            ) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                else Text("Sign in", style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Use Stash without a server")
            }
        }
    }
}

private const val DEFAULT_URL = "http://100.95.181.104:5274"
