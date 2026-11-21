package com.mydrop.vpn.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mydrop.vpn.shared.R
import com.mydrop.vpn.ui.theme.AvacaPalette

/**
 * What the VPN does and what leaves the phone, shown once before the first connection in the
 * Google Play build. Play's VpnService policy wants this in the app itself, separate from the
 * privacy policy, and accepted by a tap; until it is, the tunnel does not start.
 */
@Composable
fun VpnDisclosureDialog(onAccept: () -> Unit, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vpn_disclosure_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.vpn_disclosure_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(
                    onClick = { runCatching { uri.openUri(PRIVACY_POLICY_URL) } },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.vpn_disclosure_privacy), color = AvacaPalette.Sand)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAccept) { Text(stringResource(R.string.vpn_disclosure_accept)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

private const val PRIVACY_POLICY_URL = "https://github.com/QJEqq/avaca/blob/main/PRIVACY.md"
