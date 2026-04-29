package com.vasyl.survivalai.feature.meshchat.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vasyl.survivalai.core.data.preferences.maxMeshUsernameLength
import com.vasyl.survivalai.core.ui.components.TerraScreenBackground
import com.vasyl.survivalai.core.ui.components.TerraScreenGradient
import com.vasyl.survivalai.core.ui.theme.DmMonoFamily
import com.vasyl.survivalai.core.ui.theme.OutfitFamily
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraAccentRing
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraInfo
import com.vasyl.survivalai.core.ui.theme.TerraInfoDim
import com.vasyl.survivalai.core.ui.theme.TerraInfoRing
import com.vasyl.survivalai.core.ui.theme.TerraOnAccent
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import com.vasyl.survivalai.core.ui.theme.TerraWarn
import com.vasyl.survivalai.core.ui.theme.TerraWarnDim
import com.vasyl.survivalai.core.ui.theme.TerraWarnRing
import com.vasyl.survivalai.feature.meshchat.data.MeshConversationSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshContactSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshPeerSummary
import com.vasyl.survivalai.feature.meshchat.meshChatConversationRoute
import com.vasyl.survivalai.feature.meshchat.transport.MeshForegroundServiceStarter
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability

@Composable
fun MeshChatScreen(
    onOpenNearby: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConversation: (String) -> Unit,
    viewModel: MeshChatViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var channelInput by remember { mutableStateOf("") }
    var geohashInput by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("Conversations") }
    var usernameInput by remember { mutableStateOf("") }
    var showQrDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(uiState.availability) {
        if (uiState.availability is MeshTransportAvailability.Ready) {
            MeshForegroundServiceStarter.startIfAllowed(context)
        }
    }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationPermissionGranted = granted
    }
    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        val payload = bitmap?.let(::decodeQrBitmap).orEmpty()
        viewModel.addContactFromQr(payload)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scanLauncher.launch(null)
        } else {
            viewModel.reportCameraPermissionDenied()
        }
    }

    TerraScreenBackground(gradient = TerraScreenGradient.Mesh) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        MeshHeaderRow(
            title = "Insight Mesh",
            onOpenNearby = onOpenNearby,
            onOpenSettings = onOpenSettings,
        )
        MeshConnectionStatusRow(
            availability = uiState.availability,
            peerCount = uiState.nearbyPeers.count(MeshPeerSummary::isNearby),
            contactCount = uiState.contacts.count { !it.isPending },
        )
        if (!notificationPermissionGranted) {
            Surface(color = TerraWarnDim, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, TerraWarnRing)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Enable notifications to receive Insight Mesh messages while the app is in the background.",
                        color = TerraTextPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("Enable")
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Conversations", "Contacts").forEach { section ->
                MeshSectionChip(
                    label = section,
                    selected = selectedSection == section,
                    onClick = { selectedSection = section },
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = TerraSurface,
            border = BorderStroke(1.dp, TerraBorder),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Join a channel",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                    ),
                    color = TerraTextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MeshThreadInput(
                        value = channelInput,
                        onValueChange = { channelInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = "Channel name or #tag",
                    )
                    MeshAccentButton(
                        text = "Join",
                        onClick = {
                            viewModel.ensureChannelConversation(channelInput) { conversationId ->
                                channelInput = ""
                                onOpenConversation(conversationId)
                            }
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MeshThreadInput(
                        value = geohashInput,
                        onValueChange = { geohashInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = "Geohash (e.g. dpz84)",
                        dataFont = true,
                    )
                    MeshAccentButton(
                        text = "Open",
                        onClick = {
                            viewModel.ensureLocationConversation(geohashInput) { conversationId ->
                                geohashInput = ""
                                onOpenConversation(conversationId)
                            }
                        },
                    )
                }
            }
        }
        uiState.message?.let { message ->
            Surface(color = TerraSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, TerraBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(message, color = TerraTextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::dismissMessage) { Text("Dismiss") }
                }
            }
        }
        if (selectedSection == "Contacts") {
            MeshContactsSection(
                contacts = uiState.contacts,
                nearbyPeers = uiState.nearbyPeers,
                usernameInput = usernameInput,
                onUsernameInputChange = { usernameInput = it },
                onAddUsername = {
                    viewModel.addContactByUsername(usernameInput)
                    usernameInput = ""
                },
                onAddPeer = viewModel::addContactFromPeer,
                onShowQr = {
                    viewModel.refreshQrPayload()
                    showQrDialog = true
                },
                onScanQr = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        scanLauncher.launch(null)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onOpenContact = { peerId ->
                    viewModel.ensureConversation(peerId, onOpenConversation)
                },
            )
        } else if (uiState.conversations.isEmpty()) {
            MeshEmptyState(
                title = "No conversations yet",
                body = "Scan for nearby devices to start an offline conversation.",
                actionLabel = "Nearby devices",
                onAction = onOpenNearby,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(uiState.conversations, key = { it.conversationId }) { conversation ->
                    MeshThreadCard(conversation = conversation, onClick = { onOpenConversation(conversation.conversationId) })
                }
                item {
                    MeshActivityCard(
                        conversationCount = uiState.conversations.size,
                        contactCount = uiState.contacts.count { !it.isPending },
                        nearbyPeerCount = uiState.nearbyPeers.count(MeshPeerSummary::isNearby),
                    )
                }
            }
        }
        }
    }
    if (showQrDialog) {
        val qrBitmap = remember(uiState.localQrPayload) {
            uiState.localQrPayload.takeIf(String::isNotBlank)?.let { generateQrBitmap(it, 720) }
        }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Insight Mesh QR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (qrBitmap != null) {
                        Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "Insight Mesh contact QR", modifier = Modifier.size(240.dp))
                    }
                    Text("Scan this code from another device to add your username and mesh identity.", color = TerraTextSecondary, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showQrDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun MeshSectionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) TerraAccentDim else TerraSurface,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) TerraAccentRing else TerraBorder),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) TerraTextPrimary else TerraTextMuted,
            fontSize = 10.sp,
            fontFamily = OutfitFamily,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun MeshContactsSection(
    contacts: List<MeshContactSummary>,
    nearbyPeers: List<MeshPeerSummary>,
    usernameInput: String,
    onUsernameInputChange: (String) -> Unit,
    onAddUsername: () -> Unit,
    onAddPeer: (String) -> Unit,
    onShowQr: () -> Unit,
    onScanQr: () -> Unit,
    onOpenContact: (String) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Surface(color = TerraSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, TerraBorder)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Contact exchange", color = TerraTextMuted, fontSize = 8.sp, letterSpacing = 0.sp, fontFamily = DmMonoFamily)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MeshAccentButton(text = "Generate QR", onClick = onShowQr)
                        MeshAccentButton(text = "Scan QR", onClick = onScanQr)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MeshThreadInput(
                            value = usernameInput,
                            onValueChange = onUsernameInputChange,
                            placeholder = "Username",
                            modifier = Modifier.weight(1f),
                        )
                        MeshAccentButton(text = "Add", onClick = onAddUsername)
                    }
                }
            }
        }
        if (contacts.isEmpty()) {
            item {
                MeshEmptyState(
                    title = "No contacts saved",
                    body = "Add nearby peers, enter a username, or exchange QR codes.",
                    actionLabel = "Generate QR",
                    onAction = onShowQr,
                )
            }
        } else {
            items(contacts, key = { it.peerId }) { contact ->
                MeshContactCard(
                    contact = contact,
                    onOpenContact = { onOpenContact(contact.peerId) },
                )
            }
        }
        item { Text("In reach", color = TerraTextMuted, fontSize = 8.sp, letterSpacing = 0.sp, fontFamily = DmMonoFamily, modifier = Modifier.padding(top = 6.dp)) }
        items(nearbyPeers.filterNot { peer -> contacts.any { it.peerId == peer.peerId } }, key = { it.peerId }) { peer ->
            MeshDiscoveredPeerCard(peer = peer, onAddPeer = { onAddPeer(peer.peerId) })
        }
    }
}

@Composable
private fun MeshContactCard(contact: MeshContactSummary, onOpenContact: () -> Unit) {
    val color = remember(contact.color) { runCatching { Color(android.graphics.Color.parseColor(contact.color)) }.getOrDefault(TerraInfo) }
    Surface(color = TerraSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, TerraBorder), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(14.dp).background(color, RoundedCornerShape(999.dp)))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(contact.displayLabel, color = TerraTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = OutfitFamily)
                Text(
                    listOf(
                        if (contact.isPending) "pending" else if (contact.isNearby) "in reach" else "not nearby",
                        "signal ${contact.signalQuality}",
                        if (contact.locationSharingEnabled) "location on" else "location off",
                        if (contact.pathTrackingEnabled) "path on" else "path off",
                        contact.addedVia?.lowercase() ?: "saved",
                    ).joinToString(" | "),
                    color = if (contact.isNearby) MaterialTheme.colorScheme.primary else TerraTextMuted,
                    fontSize = 8.sp,
                    fontFamily = DmMonoFamily,
                )
                Text("ID ${contact.peerId.takeLast(12)}", color = TerraTextMuted, fontSize = 8.sp, fontFamily = DmMonoFamily)
            }
            if (contact.isPending) {
                Text("Pending", color = TerraTextMuted, fontSize = 9.sp, fontFamily = DmMonoFamily)
            } else {
                TextButton(onClick = onOpenContact) { Text("Chat") }
            }
        }
    }
}

@Composable
private fun MeshDiscoveredPeerCard(peer: MeshPeerSummary, onAddPeer: () -> Unit) {
    Surface(color = TerraSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, TerraBorder), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(peer.title, color = TerraTextPrimary, fontSize = 12.sp, fontFamily = OutfitFamily)
                Text("${peer.signalQuality} | ${peer.peerId.takeLast(8)}", color = TerraTextMuted, fontSize = 8.sp, fontFamily = DmMonoFamily)
            }
            MeshAccentButton(text = "Add", onClick = onAddPeer)
        }
    }
}

@Composable
private fun MeshConnectionStatusRow(
    availability: MeshTransportAvailability,
    peerCount: Int,
    contactCount: Int,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
        color = TerraSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TerraBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$peerCount nearby | $contactCount contacts",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 9.sp,
                fontFamily = DmMonoFamily,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MiniSignalBars(bars = peerCount.coerceIn(0, 3))
                Text(
                    if (availability is MeshTransportAvailability.Ready) "READY" else "OFF",
                    color = TerraTextMuted,
                    fontSize = 7.sp,
                    fontFamily = DmMonoFamily,
                )
            }
        }
    }
}

@Composable
private fun MeshThreadInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    dataFont: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.height(38.dp),
        singleLine = true,
        placeholder = {
            Text(
                placeholder,
                color = TerraTextMuted,
                fontSize = 10.sp,
                fontFamily = if (dataFont) DmMonoFamily else OutfitFamily,
            )
        },
        textStyle = MaterialTheme.typography.bodySmall.copy(
            color = TerraTextPrimary,
            fontFamily = if (dataFont) DmMonoFamily else OutfitFamily,
            fontSize = 10.sp,
        ),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = TerraSurface2,
            unfocusedContainerColor = TerraSurface2,
            focusedBorderColor = TerraBorder,
            unfocusedBorderColor = TerraBorder,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
private fun MeshAccentButton(text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(56.dp)
            .height(38.dp)
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(10.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, color = TerraOnAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = OutfitFamily)
        }
    }
}

@Composable
private fun MeshThreadCard(conversation: MeshConversationSummary, onClick: () -> Unit) {
    val typeLabel = when (conversation.conversationType) {
        "CHANNEL" -> "channel"
        "GEOHASH" -> "location"
        else -> "direct"
    }
    val accent = when {
        conversation.title.contains("gamma", ignoreCase = true) -> TerraInfo
        conversation.title.contains("beta", ignoreCase = true) -> TerraWarn
        conversation.conversationType == "GEOHASH" -> TerraTextMuted
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = TerraSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TerraBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(96.dp)
                    .background(accent),
            )
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = conversation.title,
                            color = TerraTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = OutfitFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(typeLabel, color = TerraTextMuted, fontSize = 8.sp, fontFamily = OutfitFamily)
                    }
                    MeshProtocolPill(text = friendlyTransportLabel(conversation.transportType ?: if (conversation.isNearby) "BLE" else "NOSTR"))
                }
                Text(
                    text = conversation.preview ?: "No messages yet",
                    color = if (conversation.preview == null) TerraTextMuted else TerraTextSecondary,
                    fontSize = if (conversation.preview == null) 9.sp else 10.sp,
                    fontFamily = OutfitFamily,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (conversation.preview != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(conversation.title, color = TerraTextMuted, fontSize = 8.sp, fontFamily = OutfitFamily)
                        Text("LIVE", color = TerraTextMuted, fontSize = 8.sp, fontFamily = DmMonoFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun MeshProtocolPill(text: String) {
    val extended = text.contains("extended", ignoreCase = true)
    Surface(
        color = if (extended) TerraAccentDim else TerraInfoDim,
        border = BorderStroke(1.dp, if (extended) TerraAccentRing else TerraInfoRing),
        shape = RoundedCornerShape(20.dp),
    ) {
        Text(
            text = text,
            color = if (extended) MaterialTheme.colorScheme.primary else TerraInfo,
            fontSize = 7.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = DmMonoFamily,
            letterSpacing = 0.sp,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MeshActivityCard(
    conversationCount: Int,
    contactCount: Int,
    nearbyPeerCount: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = TerraSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TerraBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mesh activity", color = TerraTextMuted, fontSize = 8.sp, letterSpacing = 0.sp, fontFamily = OutfitFamily)
                Text("● LIVE", color = MaterialTheme.colorScheme.primary, fontSize = 8.sp, fontFamily = DmMonoFamily)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MeshStat(conversationCount.toString(), "conversations")
                MeshStat(contactCount.toString(), "contacts")
                MeshStat(nearbyPeerCount.toString(), "nearby", accent = nearbyPeerCount > 0)
            }
        }
    }
}

@Composable
private fun MeshStat(value: String, label: String, accent: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = if (accent) MaterialTheme.colorScheme.primary else TerraTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = DmMonoFamily)
        Text(label, color = TerraTextMuted, fontSize = 8.sp, fontFamily = OutfitFamily)
    }
}

@Composable
private fun MiniSignalBars(bars: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((6 + index * 3).dp)
                    .background(if (index < bars) MaterialTheme.colorScheme.primary else TerraSurface2, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
fun NearbyPeersScreen(
    onOpenConversation: (String) -> Unit,
    viewModel: NearbyPeersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerraBase)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Nearby Devices",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        MeshAvailabilityBanner(
            availability = uiState.availability,
            onPermissionResult = viewModel::resumeScanning,
        )
        if (uiState.peers.isEmpty()) {
            MeshEmptyState(
                title = "No peers detected",
                body = "Keep Bluetooth enabled and scanning to discover other Insight Mesh devices.",
                actionLabel = "Rescan",
                onAction = viewModel::resumeScanning,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(uiState.peers, key = { it.peerId }) { peer ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = TerraSurface,
                        border = BorderStroke(1.dp, TerraBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(text = peer.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (peer.isNearby) "In reach" else "Seen recently",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (peer.isNearby) MaterialTheme.colorScheme.primary else TerraTextSecondary,
                                )
                            }
                            Button(onClick = {
                                viewModel.ensureConversation(peer.peerId, onOpenConversation)
                            }) {
                                Text("Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MeshConversationScreen(
    viewModel: MeshConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    DisposableEffect(viewModel) {
        viewModel.setVisible(true)
        onDispose { viewModel.setVisible(false) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerraBase)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = uiState.title,
                color = TerraTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = OutfitFamily,
            )
            Text(
                text = when (uiState.conversationType) {
                    "CHANNEL" -> "Channel | ${friendlyTransportLabel(uiState.transportType ?: "HYBRID")}"
                    "GEOHASH" -> "Location | ${friendlyTransportLabel(uiState.transportType ?: "NOSTR")}"
                    else -> if (uiState.peerNearby) "In reach" else "Not nearby"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = DmMonoFamily, fontSize = 8.sp),
                color = if (uiState.peerNearby || uiState.conversationType != "DIRECT") MaterialTheme.colorScheme.primary else TerraTextMuted,
            )
        }
        MeshConnectionStatusRow(
            availability = uiState.availability,
            peerCount = if (uiState.peerNearby) 1 else 0,
            contactCount = uiState.contactCount,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(uiState.messages, key = { it.id }) { message ->
                val outgoing = message.direction == "OUTGOING"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Surface(
                        color = if (outgoing) TerraAccentDim else TerraSurface,
                        shape = if (outgoing) {
                            RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 2.dp)
                        } else {
                            RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 2.dp, bottomEnd = 10.dp)
                        },
                        border = BorderStroke(1.dp, if (outgoing) TerraAccentRing else TerraBorder),
                        modifier = Modifier.fillMaxWidth(0.80f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!outgoing) {
                                Text(uiState.title, color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Medium, fontFamily = OutfitFamily)
                            }
                            Text(text = message.body, color = TerraTextPrimary, fontSize = 11.sp, fontFamily = OutfitFamily)
                            Text(
                                text = buildList {
                                    add(message.status.lowercase())
                                    message.transportType?.let { add(friendlyTransportLabel(it).lowercase()) }
                                    if (message.isRelayed || message.hopCount > 0) add("${message.hopCount} hops")
                                    if (message.retryCount > 0) add("retry ${message.retryCount}")
                                    message.errorMessage?.takeIf(String::isNotBlank)?.let { add("error") }
                                }.joinToString(" | "),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DmMonoFamily, fontSize = 7.sp),
                                color = TerraTextMuted,
                            )
                            message.errorMessage?.takeIf(String::isNotBlank)?.let { error ->
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = OutfitFamily, fontSize = 8.sp),
                                    color = TerraWarn,
                                )
                            }
                        }
                    }
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { if (it.length <= 2000) input = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Message", color = TerraTextMuted, fontFamily = OutfitFamily) },
            trailingIcon = {
                IconButton(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.send(trimmed)
                            input = ""
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(
                onSend = {
                    val trimmed = input.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.send(trimmed)
                        input = ""
                    }
                },
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = TerraSurface,
                unfocusedContainerColor = TerraSurface,
                focusedBorderColor = TerraBorder,
                unfocusedBorderColor = TerraBorder,
                focusedTextColor = TerraTextPrimary,
                unfocusedTextColor = TerraTextPrimary,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
fun MeshSettingsScreen(
    viewModel: MeshSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var displayName by remember(uiState.settings.displayName) { mutableStateOf(uiState.settings.displayName) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var pendingLocationToggle by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val availability = uiState.availability
    fun saveDisplayName() {
        val sanitized = sanitizeMeshDisplayNameInput(displayName).trim()
        if (sanitized.isNotEmpty()) {
            displayName = sanitized
            viewModel.updateDisplayName(sanitized)
        }
    }
    LaunchedEffect(availability) {
        if (availability is MeshTransportAvailability.Ready) {
            MeshForegroundServiceStarter.startIfAllowed(context)
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            when (pendingLocationToggle) {
                "location" -> viewModel.setLocationSharingEnabled(true)
                "path" -> viewModel.setPathTrackingEnabled(true)
            }
        }
        pendingLocationToggle = null
    }
    fun enableLocationBackedSetting(setting: String, enable: () -> Unit) {
        if (hasAnyLocationPermission(context)) {
            enable()
        } else {
            pendingLocationToggle = setting
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerraBase)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Insight Mesh Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        MeshAvailabilityBanner(
            availability = uiState.availability,
            onPermissionResult = viewModel::resumeScanning,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = sanitizeMeshDisplayNameInput(it) },
                modifier = Modifier.weight(1f),
                label = { Text("Display name") },
                singleLine = true,
                keyboardActions = KeyboardActions(onDone = { saveDisplayName() }),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Button(
                onClick = { saveDisplayName() },
                enabled = displayName.trim().isNotEmpty(),
                modifier = Modifier.align(Alignment.CenterVertically),
            ) {
                Text("Save")
            }
        }
        MeshSettingToggle(
            label = "Bluetooth scanning",
            checked = uiState.settings.scanningEnabled,
            onCheckedChange = viewModel::setScanningEnabled,
        )
        MeshSettingToggle(
            label = "Discoverable to others",
            checked = uiState.settings.discoverableEnabled,
            onCheckedChange = viewModel::setDiscoverableEnabled,
        )
        MeshSettingToggle(
            label = "Location sharing with contacts",
            checked = uiState.settings.locationSharingEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    enableLocationBackedSetting("location") { viewModel.setLocationSharingEnabled(true) }
                } else {
                    viewModel.setLocationSharingEnabled(false)
                }
            },
        )
        MeshSettingToggle(
            label = "Path tracking",
            checked = uiState.settings.pathTrackingEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    enableLocationBackedSetting("path") { viewModel.setPathTrackingEnabled(true) }
                } else {
                    viewModel.setPathTrackingEnabled(false)
                }
            },
        )
        Surface(
            color = TerraSurface,
            border = BorderStroke(1.dp, TerraBorder),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Local ID", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(uiState.settings.localPeerId.ifBlank { "Pending" }, style = MaterialTheme.typography.bodyMedium)
            }
        }
            Surface(
                color = TerraSurface,
                border = BorderStroke(1.dp, TerraBorder),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Runtime", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = when (availability) {
                            is MeshTransportAvailability.Ready -> "Active${if (uiState.settings.scanningEnabled) " | scanning enabled" else " | scanning paused"}"
                            is MeshTransportAvailability.PermissionRequired -> "Waiting for Bluetooth permission"
                            MeshTransportAvailability.BluetoothDisabled -> "Bluetooth is off"
                            MeshTransportAvailability.Unsupported -> "Bluetooth LE unavailable"
                            is MeshTransportAvailability.Error -> availability.message
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Nearby peers: ${uiState.nearbyPeerCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        Button(onClick = { showClearHistoryDialog = true }) {
            Text("Clear mesh history")
        }
        Button(onClick = viewModel::resetCurrentPath) {
            Text("Reset current path")
        }
    }
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear mesh history?") },
            text = { Text("This removes local conversations, peers, and queued mesh state from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryDialog = false
                    viewModel.clearAllData()
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun MeshHeaderRow(
    title: String,
    onOpenNearby: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
            ),
            color = TerraTextPrimary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = onOpenNearby) {
                Icon(Icons.Outlined.Radar, contentDescription = "Nearby peers", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "Mesh settings", tint = TerraTextSecondary)
            }
        }
    }
}

@Composable
private fun MeshSettingToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        color = TerraSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TerraBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label)
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun MeshAvailabilityBanner(
    availability: MeshTransportAvailability,
    onPermissionResult: () -> Unit,
) {
    if (availability is MeshTransportAvailability.Ready) {
        return
    }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        MeshForegroundServiceStarter.startIfAllowed(context)
        onPermissionResult()
    }
    val action: (() -> Unit)? = when (availability) {
        is MeshTransportAvailability.PermissionRequired -> {
            { permissionLauncher.launch(availability.permissions.toTypedArray()) }
        }
        MeshTransportAvailability.BluetoothDisabled -> {
            { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        else -> null
    }
    Surface(
        color = TerraWarnDim,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TerraWarnRing),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.BluetoothDisabled, contentDescription = null)
                Text(
                    text = when (availability) {
                        is MeshTransportAvailability.PermissionRequired -> "Bluetooth access is required for Insight Mesh."
                        MeshTransportAvailability.BluetoothDisabled -> "Bluetooth is turned off."
                        MeshTransportAvailability.Unsupported -> "Bluetooth LE is not available on this device."
                        is MeshTransportAvailability.Error -> availability.message
                        is MeshTransportAvailability.Ready -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (action != null) {
                Button(onClick = action) {
                    Text(
                        text = when (availability) {
                            is MeshTransportAvailability.PermissionRequired -> "Grant"
                            MeshTransportAvailability.BluetoothDisabled -> "Enable"
                            else -> "Open"
                        },
                    )
                }
            }
        }
    }
}

private fun hasAnyLocationPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun sanitizeMeshDisplayNameInput(value: String): String =
    value.filterNot(Char::isISOControl).take(maxMeshUsernameLength)

private fun friendlyTransportLabel(transportType: String?): String = when (transportType?.uppercase()) {
    "BLE" -> "Nearby"
    "DEBUG_LOCAL" -> "Emulator"
    "NOSTR" -> "Extended"
    "HYBRID" -> "Nearby + extended"
    "PENDING" -> "Pending"
    "QR" -> "QR"
    else -> "Ready"
}

@Composable
private fun MeshEmptyState(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        color = TerraSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TerraBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
