package `in`.melo.auto

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.auto.car.JamPanel
import `in`.melo.data.JamController

/**
 * The Jam on the phone's player: a button in the player's top bar (styled by the caller like its
 * neighbours) and the Jam's sheet with its QR code. The same Jam as on the car screen.
 */
@Composable
fun JamPhoneButton(modifier: Modifier, tint: Color) {
    var open by remember { mutableStateOf(false) }
    val jam by JamController.state.collectAsStateWithLifecycle()
    val live = jam is JamController.State.Live
    Box(modifier.clickable { open = true }, contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Groups, stringResource(R.string.jam_start), tint = if (live) MaterialTheme.colorScheme.primary else tint)
    }
    if (open) Dialog(onDismissRequest = { open = false }) { JamSheet() }
}

@Composable
private fun JamSheet() {
    val jam by JamController.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val live = jam is JamController.State.Live
    Column(
        Modifier.width(300.dp).clip(RoundedCornerShape(28.dp)).background(colors.surfaceContainerHigh).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Jam", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        Spacer(Modifier.height(16.dp))
        if (jam !is JamController.State.Off) {
            JamPanel(jam, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        }
        // The invite as a link, through Android's share sheet (WhatsApp, messages, …).
        (jam as? JamController.State.Live)?.let { live ->
            val shareText = stringResource(R.string.jam_share_text, live.session.joinUrl)
            val shareTitle = stringResource(R.string.jam_share)
            Row(
                Modifier.height(48.dp).clip(CircleShape).background(colors.secondaryContainer).clickable {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                    context.startActivity(android.content.Intent.createChooser(send, shareTitle)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Share, null, Modifier.size(22.dp), tint = colors.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.jam_share), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.onSecondaryContainer)
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.height(48.dp).clip(CircleShape).background(if (live) colors.primary else colors.secondaryContainer)
                .clickable { if (live) JamController.end(context) else JamController.start(context) }.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val content = if (live) colors.onPrimary else colors.onSecondaryContainer
            Icon(if (live) Icons.Rounded.Close else Icons.Rounded.Groups, null, Modifier.size(22.dp), tint = content)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (live) R.string.jam_end else R.string.jam_start), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = content)
        }
    }
}
