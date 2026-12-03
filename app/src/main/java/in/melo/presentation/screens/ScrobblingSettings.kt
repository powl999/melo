/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.scrobbling.LastFm
import `in`.melo.data.scrobbling.ListenBrainz
import `in`.melo.data.scrobbling.ScrobbleAccount
import `in`.melo.data.scrobbling.ScrobbleAccounts
import `in`.melo.data.scrobbling.ScrobbleRetry
import `in`.melo.data.scrobbling.ScrobbleService
import `in`.melo.data.scrobbling.lastFm
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import `in`.melo.presentation.components.MeloTextField

/** Scrobbling: the connected services, and when a play counts as a listen. */
@Composable
internal fun ScrobblingSettings(model: MeloModel, navController: NavHostController) {
    val context = LocalContext.current
    val store = remember { ScrobbleAccounts.get(context) }
    val accounts by store.accounts.collectAsStateWithLifecycle()
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    var signingIn by remember { mutableStateOf<ScrobbleService?>(null) }
    var disconnecting by remember { mutableStateOf<ScrobbleService?>(null) }
    val pending = remember(accounts) { ScrobbleRetry.pendingCount() }

    SettingsScaffold(stringResource(R.string.scrobbling_title), navController) {
        SettingsSection(
            stringResource(R.string.scrobbling_services),
            footer = if (pending > 0) stringResource(R.string.scrobbling_pending, pending) else stringResource(R.string.scrobbling_services_footer),
        ) {
            ScrobbleService.entries.forEach { service ->
                val account = accounts[service]
                if (account == null) {
                    ActionSettingsItem(
                        title = service.label,
                        subtitle = stringResource(R.string.scrobbling_not_connected),
                        icon = { Icon(MeloIcons.ShowChart, null, tint = MaterialTheme.colorScheme.secondary) },
                        primaryActionLabel = stringResource(R.string.scrobbling_connect),
                        onPrimaryAction = { signingIn = service },
                    )
                } else {
                    SwitchSettingItem(
                        title = service.label,
                        subtitle = stringResource(R.string.scrobbling_connected_as, account.username),
                        checked = account.enabled,
                        onCheckedChange = { store.setEnabled(service, it); if (it) ScrobbleRetry.flushAsync() },
                        leadingIcon = { Icon(MeloIcons.ShowChart, null, tint = MaterialTheme.colorScheme.secondary) },
                    )
                }
            }
        }

        if (accounts.isNotEmpty()) SettingsSection(null) {
            accounts.keys.forEach { service ->
                SettingsDestructiveRow(stringResource(R.string.scrobbling_disconnect, service.label)) { disconnecting = service }
            }
        }

        val secondsFormat = stringResource(R.string.scrobbling_seconds)
        SettingsSection(stringResource(R.string.scrobbling_rules), footer = stringResource(R.string.scrobbling_rules_footer)) {
            var minDuration by remember(settings.scrobbleMinDuration) { mutableFloatStateOf(settings.scrobbleMinDuration.toFloat()) }
            SliderSettingsItem(
                label = stringResource(R.string.scrobbling_min_duration),
                value = minDuration, valueRange = 0f..120f, steps = 11,
                onValueChange = { minDuration = it },
                onValueChangeFinished = { model.ui.updateSettings { it.copy(scrobbleMinDuration = minDuration.roundToInt()) } },
                valueText = { secondsFormat.format(it.roundToInt()) },
            )
            var percent by remember(settings.scrobbleDelayPercent) { mutableFloatStateOf(settings.scrobbleDelayPercent) }
            SliderSettingsItem(
                label = stringResource(R.string.scrobbling_percent),
                value = percent, valueRange = 0.1f..1f, steps = 8,
                onValueChange = { percent = it },
                onValueChangeFinished = { model.ui.updateSettings { it.copy(scrobbleDelayPercent = percent) } },
                valueText = { "${(it * 100).roundToInt()}%" },
            )
            var delaySeconds by remember(settings.scrobbleDelaySeconds) { mutableFloatStateOf(settings.scrobbleDelaySeconds.toFloat()) }
            SliderSettingsItem(
                label = stringResource(R.string.scrobbling_delay),
                value = delaySeconds, valueRange = 30f..600f, steps = 18,
                onValueChange = { delaySeconds = it },
                onValueChangeFinished = { model.ui.updateSettings { it.copy(scrobbleDelaySeconds = delaySeconds.roundToInt()) } },
                valueText = { secondsFormat.format(it.roundToInt()) },
            )
        }

        SettingsSection(null) {
            SwitchSettingItem(
                title = stringResource(R.string.scrobbling_now_playing),
                subtitle = stringResource(R.string.scrobbling_now_playing_subtitle),
                checked = settings.scrobbleNowPlaying,
                onCheckedChange = { on -> model.ui.updateSettings { it.copy(scrobbleNowPlaying = on) } },
            )
            SwitchSettingItem(
                title = stringResource(R.string.scrobbling_primary_artist),
                subtitle = stringResource(R.string.scrobbling_primary_artist_subtitle),
                checked = settings.scrobblePrimaryArtistOnly,
                onCheckedChange = { on -> model.ui.updateSettings { it.copy(scrobblePrimaryArtistOnly = on) } },
            )
        }
    }

    signingIn?.let { service ->
        SignInDialog(service, onDismiss = { signingIn = null }, onSignedIn = { account ->
            store.save(account)
            signingIn = null
        })
    }
    disconnecting?.let { service ->
        SettingsConfirmDialog(
            title = stringResource(R.string.scrobbling_disconnect, service.label),
            text = stringResource(R.string.scrobbling_disconnect_message),
            confirm = stringResource(R.string.scrobbling_disconnect_confirm),
            onConfirm = {
                ScrobbleRetry.clear(service)
                store.remove(service)
            },
            onDismiss = { disconnecting = null },
        )
    }
}

/**
 * Signs in to one service. Last.fm-protocol services take a username and password, exchanged for
 * a session key at once; the password is never stored. ListenBrainz takes the user's token.
 */
@Composable
private fun SignInDialog(service: ScrobbleService, onDismiss: () -> Unit, onSignedIn: (ScrobbleAccount) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var apiSecret by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val needsKey = service.usesLastFmProtocol && service.builtInCredentials() == null
    var showKey by remember { mutableStateOf(needsKey) }
    val genericError = stringResource(R.string.scrobbling_sign_in_failed)
    val noKeyError = stringResource(R.string.scrobbling_key_required)
    val wrongLogin = stringResource(R.string.scrobbling_wrong_login)

    MeloAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scrobbling_sign_in_title, service.label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3)) {
                if (service.signsInWithPassword) {
                    MeloTextField(
                        value = username, onValueChange = { username = it; error = null },
                        label = { Text(stringResource(R.string.scrobbling_username)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    MeloTextField(
                        value = password, onValueChange = { password = it; error = null },
                        label = { Text(stringResource(R.string.scrobbling_password)) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (showKey) {
                        Text(
                            stringResource(if (needsKey) R.string.scrobbling_key_needed else R.string.scrobbling_key_optional, service.label),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MeloTextField(
                            value = apiKey, onValueChange = { apiKey = it; error = null },
                            label = { Text(stringResource(R.string.scrobbling_api_key)) },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                        MeloTextField(
                            value = apiSecret, onValueChange = { apiSecret = it; error = null },
                            label = { Text(stringResource(R.string.scrobbling_api_secret)) },
                            singleLine = true, visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        service.apiKeyUrl?.let { url ->
                            MeloButton(
                                text = stringResource(R.string.scrobbling_get_key),
                                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
                                size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                            )
                        }
                    } else {
                        MeloButton(
                            text = stringResource(R.string.scrobbling_use_own_key),
                            onClick = { showKey = true },
                            size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                        )
                    }
                } else {
                    Text(stringResource(R.string.scrobbling_token_message), style = MaterialTheme.typography.bodyMedium)
                    MeloTextField(
                        value = password, onValueChange = { password = it; error = null },
                        label = { Text(stringResource(R.string.scrobbling_token)) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MeloButton(
                        text = stringResource(R.string.scrobbling_get_token),
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://listenbrainz.org/settings/"))) },
                        size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                    )
                }
                MeloButton(
                    text = stringResource(R.string.scrobbling_create_account),
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(service.signUpUrl))) },
                    size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
            }
        },
        confirmButton = {
            MeloButton(
                text = stringResource(if (checking) R.string.scrobbling_signing_in else R.string.scrobbling_sign_in),
                enabled = !checking,
                onClick = {
                    if (checking) return@MeloButton
                    checking = true
                    scope.launch {
                        if (service.signsInWithPassword) {
                            val client = service.lastFm(apiKey, apiSecret)
                            if (client == null) {
                                error = noKeyError
                            } else client.getMobileSession(username.trim(), password, asAuthToken = service == ScrobbleService.LIBREFM).onSuccess { auth ->
                                password = ""
                                onSignedIn(ScrobbleAccount(service, auth.session.name, auth.session.key, apiKey = apiKey.trim(), apiSecret = apiSecret.trim()))
                            }.onFailure { failure ->
                                val code = (failure as? LastFm.LastFmException)?.code
                                error = when (code) {
                                    4 -> wrongLogin
                                    10, 26 -> noKeyError
                                    null -> genericError
                                    else -> failure.message?.takeIf { it.isNotBlank() } ?: genericError
                                }
                            }
                        } else {
                            val token = password.trim()
                            ListenBrainz.validate(token).onSuccess { name ->
                                onSignedIn(ScrobbleAccount(service, name, token))
                            }.onFailure { failure -> error = failure.message?.takeIf { it.isNotBlank() } ?: genericError }
                        }
                        checking = false
                    }
                },
                size = MeloButtonSize.Medium,
            )
        },
        dismissButton = {
            MeloButton(
                text = stringResource(R.string.common_cancel), onClick = onDismiss,
                size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
            )
        },
    )
}
