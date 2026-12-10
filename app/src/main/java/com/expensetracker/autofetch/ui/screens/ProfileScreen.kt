package com.expensetracker.autofetch.ui.screens

import android.Manifest
import android.accounts.AccountManager
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.expensetracker.autofetch.data.local.AppDatabase
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.data.local.DatabaseBackupManager
import com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager
import com.expensetracker.autofetch.domain.BiometricLockHelper
import com.expensetracker.autofetch.ui.theme.ExpenseRed
import kotlinx.coroutines.launch

private val ProfileHeaderStart = Color(0xFF4236C8)
private val ProfileHeaderEnd = Color(0xFF2B228F)
private val ProfileScreenBg = Color(0xFFF1EFF9)
private val ProfileTitleDark = Color(0xFF1F233A)
private val ProfileSubtitleGray = Color(0xFF6B7280)

@Composable
fun ProfileScreen(
    isSmsGranted: Boolean,
    isNotificationAccessGranted: Boolean,
    onBack: () -> Unit,
    onExportAllExcel: () -> Unit,
    onEmailAllExcel: () -> Unit,
    onSyncSmsInbox: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onSyncToSheets: (Context, (Boolean) -> Unit) -> Unit,
    onProfileChanged: () -> Unit,
    onLockAppNow: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var customName by remember { mutableStateOf(AppPreferences.getCustomDisplayName(context)) }
    var userEmail by remember { mutableStateOf(GoogleSheetsSyncManager.getSavedEmail(context)) }
    var savedGoogleName by remember { mutableStateOf(GoogleSheetsSyncManager.getSavedName(context)) }
    var remindersEnabled by remember { mutableStateOf(AppPreferences.isTaskRemindersEnabled(context)) }
    var biometricEnabled by remember { mutableStateOf(AppPreferences.isBiometricLockEnabled(context)) }
    var lockOnBackground by remember { mutableStateOf(AppPreferences.isLockOnBackgroundEnabled(context)) }
    var avatarVersion by remember { mutableStateOf(AppPreferences.getProfileAvatarVersion(context)) }
    val avatarFile = remember(avatarVersion) { AppPreferences.getProfileAvatarFile(context) }

    val deviceGoogleAccounts = remember {
        try {
            AccountManager.get(context).getAccountsByType("com.google")
        } catch (_: Exception) {
            emptyArray()
        }
    }

    val resolvedName = remember(customName, savedGoogleName, userEmail, deviceGoogleAccounts) {
        when {
            customName.isNotBlank() -> customName
            savedGoogleName.isNotBlank() -> savedGoogleName
            userEmail.isNotBlank() -> AppPreferences.formatUsernameFromEmail(userEmail)
            deviceGoogleAccounts.isNotEmpty() -> AppPreferences.formatUsernameFromEmail(deviceGoogleAccounts.first().name)
            else -> "Handy Book User"
        }
    }
    val resolvedSubtitle = remember(userEmail, deviceGoogleAccounts) {
        when {
            userEmail.isNotBlank() -> userEmail
            deviceGoogleAccounts.isNotEmpty() -> "${deviceGoogleAccounts.first().name} (tap Personal Info to link)"
            else -> "Local Profile • Tap Personal Info to link Gmail"
        }
    }

    val initials = remember(resolvedName) {
        resolvedName.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "HB" }
    }

    var showPersonalInfoDialog by remember { mutableStateOf(false) }
    var showAutoFetchDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showFingerprintDialog by remember { mutableStateOf(false) }
    var showAvatarOptionsDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = AppPreferences.saveProfileAvatarFromUri(context, uri)
            if (saved) {
                avatarVersion = AppPreferences.getProfileAvatarVersion(context)
                onProfileChanged()
                Toast.makeText(context, "Profile picture updated!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not load selected image.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val launchPhotoPicker: () -> Unit = {
        AppPreferences.markExternalActivityLaunch()
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val dao = AppDatabase.getDatabase(context).transactionDao()
                val count = DatabaseBackupManager.importTransactions(context, uri, dao)
                if (count >= 0) {
                    Toast.makeText(context, "Restored $count transactions!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed to restore backup.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfileScreenBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Curved Indigo Header + Overlapping Avatar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val curveHeight = 46.dp.toPx()

                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        lineTo(w, h - curveHeight)
                        quadraticTo(w / 2f, h + curveHeight * 0.55f, 0f, h - curveHeight)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(
                            colors = listOf(ProfileHeaderStart, ProfileHeaderEnd)
                        )
                    )

                    // Subtle concentric decorative arcs at top-left matching reference style
                    val center = Offset(w * 0.14f, h * 0.18f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = w * 0.42f,
                        center = center
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = w * 0.28f,
                        center = center
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = w * 0.15f,
                        center = center
                    )
                }

                // Top Bar over Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Profile & Settings",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.size(48.dp))
                }

                // Overlapping Circular Avatar with Camera Upload Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(112.dp)
                            .clickable {
                                if (avatarFile != null) {
                                    showAvatarOptionsDialog = true
                                } else {
                                    launchPhotoPicker()
                                }
                            },
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 8.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE7E5F5)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarFile != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(avatarFile)
                                        .memoryCacheKey("profile_avatar_$avatarVersion")
                                        .diskCacheKey("profile_avatar_$avatarVersion")
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Profile Picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (customName.isNotBlank() || userEmail.isNotBlank() || savedGoogleName.isNotBlank()) {
                                Text(
                                    text = initials,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ProfileHeaderStart
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "User Avatar",
                                    tint = Color(0xFF9E9BB8),
                                    modifier = Modifier.size(62.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp)
                            .clickable {
                                if (avatarFile != null) {
                                    showAvatarOptionsDialog = true
                                } else {
                                    launchPhotoPicker()
                                }
                            },
                        shape = CircleShape,
                        color = ProfileHeaderStart,
                        border = BorderStroke(2.dp, Color.White),
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Upload Profile Picture",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Name & Email
            Text(
                text = resolvedName,
                color = ProfileTitleDark,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = resolvedSubtitle,
                color = ProfileSubtitleGray,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(22.dp))

            // 5 Clean Elevated Setting Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ProfileOptionCard(
                    icon = Icons.Default.Person,
                    iconTint = Color(0xFF3949AB),
                    iconBg = Color(0xFFE8EAF6),
                    title = "Personal Information",
                    subtitle = if (userEmail.isNotBlank()) "Name & Gmail linked" else "Edit display name & Gmail",
                    onClick = { showPersonalInfoDialog = true }
                )

                ProfileOptionCard(
                    icon = Icons.Default.Sync,
                    iconTint = Color(0xFF0284C7),
                    iconBg = Color(0xFFE0F2FE),
                    title = "Auto-Fetch & Sync",
                    subtitle = "SMS: ${if (isSmsGranted) "Active" else "Off"} • Bank Alerts: ${if (isNotificationAccessGranted) "On" else "Off"}",
                    onClick = { showAutoFetchDialog = true }
                )

                ProfileOptionCard(
                    icon = Icons.Default.Description,
                    iconTint = Color(0xFF059669),
                    iconBg = Color(0xFFD1FAE5),
                    title = "Backup & Restore",
                    subtitle = "Excel (.xlsx), local JSON & restore",
                    onClick = { showBackupDialog = true }
                )

                ProfileOptionCard(
                    icon = Icons.Default.Notifications,
                    iconTint = Color(0xFFD97706),
                    iconBg = Color(0xFFFEF3C7),
                    title = "Notifications & Reminders",
                    subtitle = if (remindersEnabled) "Task due reminders active" else "Task reminders paused",
                    onClick = { showNotificationsDialog = true }
                )

                ProfileOptionCard(
                    icon = Icons.Default.Fingerprint,
                    iconTint = Color(0xFF334155),
                    iconBg = Color(0xFFE2E8F0),
                    title = "Fingerprint Settings",
                    subtitle = if (biometricEnabled) "App lock enabled" else "Secure Handy Book with Fingerprint / PIN",
                    trailingBadge = if (biometricEnabled) "ON" else null,
                    onClick = { showFingerprintDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bottom Primary Indigo Pill Action
            Button(
                onClick = onExportAllExcel,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Export All Data (.xlsx)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val appVersionLabel = remember(context) {
                runCatching {
                    val info = context.packageManager.getPackageInfo(context.packageName, 0)
                    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        info.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        info.versionCode.toLong()
                    }
                    "v${info.versionName ?: "1.2.0"} ($code)"
                }.getOrDefault("v1.2.0")
            }

            Text(
                text = "Handy Book • $appVersionLabel",
                color = ProfileSubtitleGray.copy(alpha = 0.7f),
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Avatar Photo Options Dialog
    if (showAvatarOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showAvatarOptionsDialog = false },
            containerColor = Color.White,
            title = { Text("Profile Picture", fontWeight = FontWeight.Bold, color = ProfileTitleDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showAvatarOptionsDialog = false
                            launchPhotoPicker()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose New Photo")
                    }
                    if (avatarFile != null) {
                        OutlinedButton(
                            onClick = {
                                AppPreferences.clearProfileAvatar(context)
                                avatarVersion = AppPreferences.getProfileAvatarVersion(context)
                                onProfileChanged()
                                showAvatarOptionsDialog = false
                                Toast.makeText(context, "Profile picture removed", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remove Photo")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarOptionsDialog = false }) {
                    Text("Close")
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 1. Personal Information Dialog
    if (showPersonalInfoDialog) {
        var draftName by remember { mutableStateOf(resolvedName.takeIf { it != "Handy Book User" } ?: "") }
        var manualEmail by remember { mutableStateOf("") }
        var showManualEmailField by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPersonalInfoDialog = false },
            containerColor = Color.White,
            title = {
                Text("Personal Information", fontWeight = FontWeight.Bold, color = ProfileTitleDark)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE7E5F5))
                                .clickable { launchPhotoPicker() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarFile != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(avatarFile)
                                        .memoryCacheKey("profile_avatar_$avatarVersion")
                                        .diskCacheKey("profile_avatar_$avatarVersion")
                                        .build(),
                                    contentDescription = "Profile Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = initials,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = ProfileHeaderStart
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = launchPhotoPicker,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (avatarFile != null) "Change Photo" else "Upload Photo", fontSize = 13.sp)
                            }
                            if (avatarFile != null) {
                                TextButton(
                                    onClick = {
                                        AppPreferences.clearProfileAvatar(context)
                                        avatarVersion = AppPreferences.getProfileAvatarVersion(context)
                                        onProfileChanged()
                                    },
                                    modifier = Modifier.align(Alignment.Start)
                                ) {
                                    Text("Remove Photo", color = ExpenseRed, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("Shown in Home greeting") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    Text(
                        text = "Google Account",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = ProfileTitleDark
                    )

                    if (userEmail.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = savedGoogleName.ifBlank { resolvedName },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = ProfileTitleDark
                                    )
                                    Text(
                                        text = userEmail,
                                        fontSize = 12.sp,
                                        color = ProfileSubtitleGray
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        GoogleSheetsSyncManager.clearAccount(context)
                                        userEmail = ""
                                        savedGoogleName = ""
                                        onProfileChanged()
                                        Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text("Sign Out", color = ExpenseRed, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        if (deviceGoogleAccounts.isNotEmpty()) {
                            Text(
                                text = "Select a Google account on this device:",
                                fontSize = 12.sp,
                                color = ProfileSubtitleGray
                            )
                            deviceGoogleAccounts.forEach { acc ->
                                OutlinedButton(
                                    onClick = {
                                        val derivedName = AppPreferences.formatUsernameFromEmail(acc.name)
                                        GoogleSheetsSyncManager.saveAccount(context, derivedName, acc.name)
                                        userEmail = acc.name
                                        savedGoogleName = derivedName
                                        if (draftName.isBlank()) draftName = derivedName
                                        onProfileChanged()
                                        Toast.makeText(context, "Linked ${acc.name}", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(acc.name, fontSize = 13.sp)
                                }
                            }
                        }

                        if (showManualEmailField || deviceGoogleAccounts.isEmpty()) {
                            OutlinedTextField(
                                value = manualEmail,
                                onValueChange = { manualEmail = it },
                                label = { Text("Gmail Address") },
                                placeholder = { Text("name@gmail.com") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val trimmed = manualEmail.trim()
                                    if (trimmed.contains("@")) {
                                        val derivedName = draftName.trim()
                                            .ifBlank { AppPreferences.formatUsernameFromEmail(trimmed) }
                                        GoogleSheetsSyncManager.saveAccount(context, derivedName, trimmed)
                                        userEmail = trimmed
                                        savedGoogleName = derivedName
                                        if (draftName.isBlank()) draftName = derivedName
                                        onProfileChanged()
                                        Toast.makeText(context, "Linked $trimmed", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Enter a valid email", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Link Gmail")
                            }
                        } else {
                            TextButton(onClick = { showManualEmailField = true }) {
                                Text("Enter Gmail manually instead")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = draftName.trim()
                        AppPreferences.setCustomDisplayName(context, cleaned)
                        customName = cleaned
                        onProfileChanged()
                        showPersonalInfoDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPersonalInfoDialog = false }) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 2. Auto-Fetch & Sync Dialog
    if (showAutoFetchDialog) {
        var webUrl by remember { mutableStateOf(GoogleSheetsSyncManager.getWebUrl(context)) }
        var isSyncingSheets by remember { mutableStateOf(false) }
        var syncStatusMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAutoFetchDialog = false },
            containerColor = Color.White,
            title = {
                Text("Auto-Fetch & Sync", fontWeight = FontWeight.Bold, color = ProfileTitleDark)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusActionRow(
                        title = "SMS Bank Auto-Fetch",
                        status = if (isSmsGranted) "Permission granted" else "Permission required",
                        isActive = isSmsGranted,
                        actionLabel = if (isSmsGranted) "Sync Inbox" else "Grant SMS",
                        onAction = {
                            if (isSmsGranted) {
                                onSyncSmsInbox()
                                Toast.makeText(context, "Scanning SMS inbox...", Toast.LENGTH_SHORT).show()
                            } else {
                                onRequestSmsPermission()
                            }
                        }
                    )

                    StatusActionRow(
                        title = "Bank / UPI Notification Listener",
                        status = if (isNotificationAccessGranted) "Listening for alerts" else "Access disabled",
                        isActive = isNotificationAccessGranted,
                        actionLabel = if (isNotificationAccessGranted) "Settings" else "Enable",
                        onAction = onOpenNotificationSettings
                    )

                    HorizontalDivider()

                    Text(
                        text = "Google Sheets Sync",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = ProfileTitleDark
                    )
                    OutlinedTextField(
                        value = webUrl,
                        onValueChange = { webUrl = it },
                        label = { Text("Apps Script Web App URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            GoogleSheetsSyncManager.saveWebUrl(context, webUrl)
                            isSyncingSheets = true
                            syncStatusMsg = null
                            onSyncToSheets(context) { ok ->
                                isSyncingSheets = false
                                syncStatusMsg = if (ok) "Synced all transactions to Google Sheets!" else "Sync failed. Verify Web App URL."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSyncingSheets) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Syncing...")
                        } else {
                            Text("Save URL & Sync Now")
                        }
                    }
                    syncStatusMsg?.let { msg ->
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (msg.startsWith("Synced")) Color(0xFF059669) else ExpenseRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        GoogleSheetsSyncManager.saveWebUrl(context, webUrl)
                        showAutoFetchDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart)
                ) {
                    Text("Done")
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 3. Backup & Restore Dialog
    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = Color.White,
            title = {
                Text("Backup & Restore", fontWeight = FontWeight.Bold, color = ProfileTitleDark)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Export all Expenses, Tasks, Splitwise, and Health data in one multi-tab Excel file, or create/restore a transaction backup.",
                        fontSize = 12.sp,
                        color = ProfileSubtitleGray
                    )

                    Button(
                        onClick = {
                            showBackupDialog = false
                            onExportAllExcel()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download All Data (.xlsx)")
                    }

                    Button(
                        onClick = {
                            showBackupDialog = false
                            onEmailAllExcel()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Email Full Report (.xlsx)")
                    }

                    HorizontalDivider()

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val dao = AppDatabase.getDatabase(context).transactionDao()
                                DatabaseBackupManager.exportTransactionsLocally(context, dao)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Local JSON Backup")
                    }

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val dao = AppDatabase.getDatabase(context).transactionDao()
                                val ok = DatabaseBackupManager.exportTransactions(context, dao)
                                if (!ok) {
                                    Toast.makeText(context, "Failed to export backup.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share / Cloud JSON Backup")
                    }

                    OutlinedButton(
                        onClick = {
                            AppPreferences.markExternalActivityLaunch()
                            restoreLauncher.launch(arrayOf("application/json", "text/csv", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore from JSON / CSV")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Close")
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 4. Notifications & Reminders Dialog
    if (showNotificationsDialog) {
        val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val canExactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.canScheduleExactAlarms() == true
        } else {
            true
        }

        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            containerColor = Color.White,
            title = {
                Text("Notifications & Reminders", fontWeight = FontWeight.Bold, color = ProfileTitleDark)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Task Due Reminders", fontWeight = FontWeight.SemiBold, color = ProfileTitleDark)
                            Text(
                                "Notify 15 min before and at due time",
                                fontSize = 12.sp,
                                color = ProfileSubtitleGray
                            )
                        }
                        Switch(
                            checked = remindersEnabled,
                            onCheckedChange = { checked ->
                                remindersEnabled = checked
                                AppPreferences.setTaskRemindersEnabled(context, checked)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = ProfileHeaderStart)
                        )
                    }

                    HorizontalDivider()

                    StatusActionRow(
                        title = "System Notifications",
                        status = if (postNotificationsGranted) "Allowed" else "Permission needed",
                        isActive = postNotificationsGranted,
                        actionLabel = "App Settings",
                        onAction = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            context.startActivity(intent)
                        }
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        StatusActionRow(
                            title = "Exact Alarm Scheduling",
                            status = if (canExactAlarm) "Enabled for on-time reminders" else "Using standard alarms",
                            isActive = canExactAlarm,
                            actionLabel = "Alarms",
                            onAction = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = "package:${context.packageName}".toUri()
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showNotificationsDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart)
                ) {
                    Text("Done")
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }

    // 5. Fingerprint & App Lock Dialog
    if (showFingerprintDialog) {
        val biometricAvailable = remember { BiometricLockHelper.canAuthenticate(context) }
        val availabilityText = remember { BiometricLockHelper.availabilityLabel(context) }

        AlertDialog(
            onDismissRequest = { showFingerprintDialog = false },
            containerColor = Color.White,
            title = {
                Text("Fingerprint & App Lock", fontWeight = FontWeight.Bold, color = ProfileTitleDark)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (biometricAvailable) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = if (biometricAvailable) Color(0xFF059669) else ExpenseRed
                            )
                            Text(
                                text = availabilityText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ProfileTitleDark
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require Fingerprint on Launch", fontWeight = FontWeight.SemiBold, color = ProfileTitleDark)
                            Text(
                                "Protect Expenses, Splitwise & Health logs",
                                fontSize = 12.sp,
                                color = ProfileSubtitleGray
                            )
                        }
                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricAvailable || biometricEnabled,
                            onCheckedChange = { target ->
                                val activity = BiometricLockHelper.findFragmentActivity(context)
                                if (activity != null && biometricAvailable) {
                                    BiometricLockHelper.authenticate(
                                        activity = activity,
                                        title = if (target) "Enable Fingerprint Lock" else "Disable Fingerprint Lock",
                                        subtitle = "Confirm with your fingerprint or device PIN",
                                        onSuccess = {
                                            biometricEnabled = target
                                            AppPreferences.setBiometricLockEnabled(context, target)
                                            if (!target) {
                                                lockOnBackground = false
                                                AppPreferences.setLockOnBackgroundEnabled(context, false)
                                            }
                                            Toast.makeText(
                                                context,
                                                if (target) "Fingerprint app lock enabled" else "Fingerprint app lock disabled",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onError = { msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                } else if (!target) {
                                    biometricEnabled = false
                                    AppPreferences.setBiometricLockEnabled(context, false)
                                } else {
                                    Toast.makeText(context, availabilityText, Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = ProfileHeaderStart)
                        )
                    }

                    if (biometricEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lock When Switching Apps", fontWeight = FontWeight.SemiBold, color = ProfileTitleDark)
                                Text(
                                    "Re-verify when returning from background",
                                    fontSize = 12.sp,
                                    color = ProfileSubtitleGray
                                )
                            }
                            Switch(
                                checked = lockOnBackground,
                                onCheckedChange = { checked ->
                                    lockOnBackground = checked
                                    AppPreferences.setLockOnBackgroundEnabled(context, checked)
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = ProfileHeaderStart)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                showFingerprintDialog = false
                                onLockAppNow()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lock Handy Book Now")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showFingerprintDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfileHeaderStart)
                ) {
                    Text("Done")
                }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }
}

@Composable
private fun ProfileOptionCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFEAE7F5))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = ProfileTitleDark,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = ProfileSubtitleGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (trailingBadge != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFE0E7FF)
                ) {
                    Text(
                        text = trailingBadge,
                        color = ProfileHeaderStart,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = ProfileSubtitleGray.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StatusActionRow(
    title: String,
    status: String,
    isActive: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = ProfileTitleDark
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = status,
                        fontSize = 11.sp,
                        color = if (isActive) Color(0xFF059669) else ProfileSubtitleGray
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun BiometricLockScreen(
    onUnlockClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A152C), Color(0xFF2B228F))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "Fingerprint Lock",
                    tint = Color.White,
                    modifier = Modifier.size(46.dp)
                )
            }

            Text(
                text = "Handy Book Locked",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Verify your fingerprint or device PIN to access your expenses, splitwise & health records.",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onUnlockClick,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = ProfileHeaderStart,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Unlock App",
                    color = ProfileHeaderStart,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
