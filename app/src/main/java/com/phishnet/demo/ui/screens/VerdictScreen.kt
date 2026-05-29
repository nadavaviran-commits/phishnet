package com.phishnet.demo.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phishnet.demo.data.SmsMessage
import com.phishnet.demo.ui.theme.*
import com.phishnet.sdk.Action
import com.phishnet.sdk.Verdict

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerdictScreen(
    message: SmsMessage,
    verdict: Verdict,
    onBack: () -> Unit,
    onFamilyAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUnsafe = verdict.isUnsafe
    val primaryColor = when (verdict.action) {
        Action.BLOCK -> DangerRed
        Action.WARN -> WarnAmber
        Action.ALLOW -> SafeGreen
    }
    val bgGradient = Brush.verticalGradient(
        colors = if (isUnsafe)
            listOf(primaryColor, primaryColor.copy(alpha = 0.85f))
        else
            listOf(SafeGreen, SafeGreen.copy(alpha = 0.85f))
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PhishNet", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = primaryColor)
            )
        },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgGradient)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isUnsafe) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        when (verdict.action) {
                            Action.BLOCK -> "PhishNet חסם הודעה מסוכנת"
                            Action.WARN -> "PhishNet זיהה סימנים חשודים"
                            Action.ALLOW -> "ההודעה נראית בטוחה"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "הודעה מ: ${message.sender}",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        Text(
                            message.body,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDirection = TextDirection.Rtl,
                                lineHeight = 26.sp
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (verdict.action == Action.BLOCK) {
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onFamilyAlert,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PhishNetBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.People, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("שלח התראה למשפחה", fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
