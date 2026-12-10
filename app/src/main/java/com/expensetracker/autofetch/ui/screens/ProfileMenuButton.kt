package com.expensetracker.autofetch.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.expensetracker.autofetch.data.local.AppPreferences

@Composable
fun ProfileMenuAvatar(
    modifier: Modifier = Modifier,
    profileRefreshKey: Int = 0,
    size: Dp = 34.dp,
    borderColor: Color = Color(0xFF38BDF8)
) {
    val context = LocalContext.current
    val avatarVersion = remember(profileRefreshKey) { AppPreferences.getProfileAvatarVersion(context) }
    val avatarFile = remember(avatarVersion) { AppPreferences.getProfileAvatarFile(context) }

    if (avatarFile != null) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF261F3E),
            border = BorderStroke(1.5.dp, borderColor),
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(avatarFile)
                    .memoryCacheKey("menu_btn_avatar_$avatarVersion")
                    .diskCacheKey("menu_btn_avatar_$avatarVersion")
                    .crossfade(true)
                    .build(),
                contentDescription = "Open Menu",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.85f)),
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Open Menu",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.62f)
                )
            }
        }
    }
}

@Composable
fun ProfileMenuButton(
    profileRefreshKey: Int = 0,
    size: Dp = 38.dp,
    borderColor: Color = Color(0xFF38BDF8),
    onClick: () -> Unit
) {
    ProfileMenuAvatar(
        profileRefreshKey = profileRefreshKey,
        size = size,
        borderColor = borderColor,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    )
}
