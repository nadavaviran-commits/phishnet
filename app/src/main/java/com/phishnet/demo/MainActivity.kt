package com.phishnet.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.phishnet.demo.data.DemoMessages
import com.phishnet.demo.data.SmsMessage
import com.phishnet.demo.ui.components.FamilyAlertSheet
import com.phishnet.demo.ui.screens.InboxScreen
import com.phishnet.demo.ui.screens.MessageWithVerdict
import com.phishnet.demo.ui.screens.VerdictScreen
import com.phishnet.demo.ui.theme.PhishNetTheme
import com.phishnet.sdk.Action
import com.phishnet.sdk.PhishNet

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PhishNet.init(context = this)
        PhishNet.useModel = true

        setContent {
            PhishNetTheme {
                PhishNetApp()
            }
        }
    }
}

@Composable
fun PhishNetApp() {
    // ── Recording mode: pre-populate all 3 curated messages ──
    val preloaded = remember {
        DemoMessages.curated.map { msg ->
            MessageWithVerdict(msg, PhishNet.scan(msg.body))
        }
    }

    var receivedMessages by remember { mutableStateOf(preloaded) }
    var selectedMessage by remember { mutableStateOf<MessageWithVerdict?>(null) }
    var showFamilyAlert by remember { mutableStateOf(false) }
    var familyAlertMessage by remember { mutableStateOf<MessageWithVerdict?>(null) }

    if (showFamilyAlert && familyAlertMessage != null) {
        FamilyAlertSheet(
            parentName = "אמא",
            scamSummary = familyAlertMessage!!.verdict.reasons.take(3).joinToString(" • "),
            onDismiss = { showFamilyAlert = false }
        )
    }

    AnimatedContent(
        targetState = selectedMessage,
        transitionSpec = {
            slideInHorizontally { -it } + fadeIn() togetherWith
                    slideOutHorizontally { it } + fadeOut()
        },
        label = "screen"
    ) { selected ->
        if (selected != null) {
            VerdictScreen(
                message = selected.message,
                verdict = selected.verdict,
                onBack = { selectedMessage = null },
                onFamilyAlert = {
                    familyAlertMessage = selected
                    showFamilyAlert = true
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            InboxScreen(
                messages = receivedMessages,
                onMessageTap = { selectedMessage = it },
                onReceiveNext = { },
                onCustomScan = { },
                hasMoreMessages = false,
                showScanButton = false,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
