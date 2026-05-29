package com.phishnet.demo.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.phishnet.demo.data.SmsMessage
import com.phishnet.demo.ui.theme.*
import com.phishnet.sdk.Action
import com.phishnet.sdk.Verdict

data class MessageWithVerdict(
    val message: SmsMessage,
    val verdict: Verdict
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    messages: List<MessageWithVerdict>,
    onMessageTap: (MessageWithVerdict) -> Unit,
    onReceiveNext: () -> Unit,
    onCustomScan: (String) -> Unit,
    hasMoreMessages: Boolean,
    showScanButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Track which BLOCK messages have been "revealed" (blur removed) by first tap.
    val revealedIds = remember { mutableStateMapOf<Int, Boolean>() }
    var showScanSheet by remember { mutableStateOf(false) }

    if (showScanSheet) {
        ScanMessageSheet(
            onDismiss = { showScanSheet = false },
            onScan = { text ->
                onCustomScan(text)
                showScanSheet = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("PhishNet", color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PhishNetBlue
                )
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showScanButton) {
                    ExtendedFloatingActionButton(
                        onClick = { showScanSheet = true },
                        containerColor = SafeGreen,
                        contentColor = Color.White,
                        icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        text = { Text("בדוק הודעה", fontSize = 16.sp) }
                    )
                }
                if (hasMoreMessages) {
                    ExtendedFloatingActionButton(
                        onClick = onReceiveNext,
                        containerColor = PhishNetBlue,
                        contentColor = Color.White,
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text("הודעה חדשה", fontSize = 16.sp) }
                    )
                }
            }
        },
        modifier = modifier
    ) { padding ->
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Filled.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = PhishNetBlue.copy(alpha = 0.3f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "PhishNet מגן עליך",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PhishNetBlue.copy(alpha = 0.5f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "לחץ על + כדי לקבל הודעה",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.Gray
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.message.id }) { item ->
                    AnimatedVisibility(
                        visible = true,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn()
                    ) {
                        val isRevealed = revealedIds.containsKey(item.message.id)
                        MessageCard(
                            item = item,
                            isRevealed = isRevealed,
                            onTap = {
                                if (item.verdict.action == Action.BLOCK && !isRevealed) {
                                    revealedIds[item.message.id] = true
                                } else {
                                    onMessageTap(item)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// ---- Detection-method helpers -----------------------------------------------

private data class DetectionTag(val label: String, val icon: ImageVector)

private fun extractDetectionTags(verdict: Verdict): List<DetectionTag> {
    val tags = mutableListOf<DetectionTag>()
    val reasons = verdict.reasons.map { it.lowercase() }

    if (reasons.any { "machine-translated" in it || "mt" in it || "מתורגמת" in it }) {
        tags.add(DetectionTag("עברית מתורגמת ממכונה", Icons.Filled.Translate))
    }
    if (reasons.any { "link" in it || "url" in it || "shortener" in it || "tld" in it ||
                "ip" in it || "mimic" in it || "קישור" in it }) {
        tags.add(DetectionTag("קישור חשוד", Icons.Filled.Link))
    }
    return tags
}

// ---- MessageCard ------------------------------------------------------------

@Composable
private fun MessageCard(
    item: MessageWithVerdict,
    isRevealed: Boolean,
    onTap: () -> Unit
) {
    val isUnsafe = item.verdict.isUnsafe
    val borderColor = when (item.verdict.action) {
        Action.BLOCK -> DangerRed
        Action.WARN -> WarnAmber
        Action.ALLOW -> SafeGreen
    }
    val bgColor = when (item.verdict.action) {
        Action.BLOCK -> DangerRedLight
        Action.WARN -> WarnAmberLight
        Action.ALLOW -> CardBackground
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = if (isUnsafe) CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(borderColor),
            width = 2.dp
        ) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(borderColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                if (isUnsafe) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = borderColor,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    Text(
                        item.message.sender.take(1),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                        color = borderColor
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.message.sender,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                        color = if (isUnsafe) borderColor else OnSurfaceLight
                    )
                    Text(
                        item.message.timestamp,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                        color = Color.Gray
                    )
                }

                Spacer(Modifier.height(6.dp))

                val shouldBlur = item.verdict.action == Action.BLOCK && !isRevealed
                val tags = if (isUnsafe) extractDetectionTags(item.verdict) else emptyList()

                if (shouldBlur) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            item.message.body,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDirection = TextDirection.Rtl,
                                fontSize = 18.sp
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.blur(8.dp),
                            color = OnSurfaceLight
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            tags.forEach { tag ->
                                Surface(
                                    color = borderColor.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            tag.label,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = borderColor
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            tag.icon,
                                            contentDescription = null,
                                            tint = borderColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "לחץ לחשוף את ההודעה",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp
                                ),
                                color = Color.DarkGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Text(
                        item.message.body,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDirection = TextDirection.Rtl,
                            fontSize = 18.sp
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        color = OnSurfaceLight
                    )

                    if (isUnsafe) {
                        Spacer(Modifier.height(8.dp))

                        if (tags.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                            ) {
                                tags.forEach { tag ->
                                    Surface(
                                        color = borderColor.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                tag.label,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 15.sp
                                                ),
                                                color = borderColor
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                tag.icon,
                                                contentDescription = null,
                                                tint = borderColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (item.verdict.action == Action.BLOCK && isRevealed) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "לחץ שוב לפרטים",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp
                                ),
                                color = Color.DarkGray,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---- Scan-your-own-message bottom sheet -------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanMessageSheet(
    onDismiss: () -> Unit,
    onScan: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                "בדוק הודעה",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "הדבק או כתוב הודעה לבדיקה",
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                color = Color.Gray,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    textDirection = TextDirection.Content
                ),
                placeholder = {
                    Text(
                        "...הכנס הודעת SMS כאן",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
                        color = Color.Gray
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PhishNetBlue,
                    unfocusedBorderColor = Color.LightGray
                )
            )

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = { if (text.isNotBlank()) onScan(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PhishNetBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text("סרוק עכשיו", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
