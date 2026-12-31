package com.glarry.filemanager.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.AccentCyan
import com.glarry.filemanager.core.design.ImagePurple
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassBrandMark
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard

@Composable
fun OnboardingScreen(
    onGetStarted: () -> Unit,
    onConnectDrive: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        LiquidGlassBrandMark(size = 96.dp, cornerRadius = 28.dp)
        Spacer(Modifier.height(22.dp))
        Text(
            "Welcome to Cloud Drive",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Your files, gallery and Google Drive — crafted in fluid Liquid Glass.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))

        FeatureGlassCard(
            icon = Icons.Rounded.Folder,
            iconTint = AccentBlue,
            title = "Everything on your phone",
            text = "Browse folders, search, rename, copy, zip and share — with a 30-day Trash and Undo."
        )
        Spacer(Modifier.height(12.dp))
        FeatureGlassCard(
            icon = Icons.Rounded.PhotoLibrary,
            iconTint = ImagePurple,
            title = "Gallery, built in",
            text = "Photos and videos from your device and Drive, with a fast full-screen viewer."
        )
        Spacer(Modifier.height(12.dp))
        FeatureGlassCard(
            icon = Icons.Rounded.Cloud,
            iconTint = AccentCyan,
            title = "Google Drive, two-way",
            text = "Upload, download, create folders, move files and run background transfers."
        )

        Spacer(Modifier.height(28.dp))

        LiquidGlassPillButton(
            text = "Get started",
            onClick = onGetStarted,
            primary = true,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 15.dp)
        )
        Spacer(Modifier.height(10.dp))
        LiquidGlassPillButton(
            text = "Connect Google Drive now",
            onClick = onConnectDrive,
            primary = false,
            icon = Icons.Rounded.Cloud,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
        )

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .liquidGlassCard(shape = RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Security, null, tint = AccentBlue, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Local files stay private on your phone.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FeatureGlassCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    text: String
) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        cornerRadius = 22.dp,
        preset = LiquidGlassPreset.Card,
        useLiveBackdrop = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .liquidGlassCard(shape = RoundedCornerShape(14.dp), elevated = true),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}
