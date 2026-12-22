package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.PlatformDetector
import com.example.core.SourcePlatform
import com.example.ui.components.PlatformOutlineLogo
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.HairlineGrey
import com.example.ui.theme.IconGrey
import com.example.ui.theme.LocalAjmeriColors
import com.example.ui.theme.TextDark

/**
 * Scrollable 14-platform directory shown under the "और" (More) top tab,
 * matching the exact card layout, spacing, and angled outline logos of the uploaded screenshots
 * while using the user's vibrant NEON GREEN button accent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorePlatformsDirectory(
    onPasteAndAnalyze: (String) -> Unit,
    onOpenSettingsStatusSaver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedGuidePlatform by remember { mutableStateOf<SourcePlatform?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("more_platforms_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(PlatformDetector.directoryPlatforms, key = { it.name }) { platform ->
            PlatformDirectoryCard(
                platform = platform,
                onClickGuide = { selectedGuidePlatform = platform }
            )
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    val guidePlatform = selectedGuidePlatform
    if (guidePlatform != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedGuidePlatform = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PlatformOutlineLogo(platform = guidePlatform, size = 56.dp)
                    Column {
                        Text(
                            text = guidePlatform.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "शुरू करने का तरीका",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (guidePlatform == SourcePlatform.WHATSAPP_STATUS) {
                    Text(
                        text = "1. WhatsApp में जिस स्टेटस को देखना है उसे पूरा देखें।\n" +
                            "2. नीचे \"WhatsApp स्टेटस सेवर खोलें\" दबाएँ।\n" +
                            "3. Android के सुरक्षित फ़ोल्डर पिकर से अपना Status फ़ोल्डर चुनें और फ़ोटो/वीडियो गैलरी में सेव करें।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            selectedGuidePlatform = null
                            onOpenSettingsStatusSaver()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("WhatsApp स्टेटस सेवर खोलें", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "1. ${guidePlatform.displayName} खोलें और पोस्ट या वीडियो का लिंक कॉपी (Share → Copy link) करें।\n" +
                            "2. इस ऐप पर वापस आएँ — कॉपी किया लिंक अपने-आप सर्च बार में पेस्ट होकर प्रीव्यू दिखेगा।\n" +
                            "3. सीधे अधिकृत मीडिया लिंक (MP4/MP3/JPG) को सीधे मोबाइल गैलरी में डाउनलोड किया जा सकता है।",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = LocalAjmeriColors.current.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = guidePlatform.policySummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = runCatching {
                                    cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                }.getOrNull()
                                selectedGuidePlatform = null
                                if (!clip.isNullOrBlank()) {
                                    onPasteAndAnalyze(clip)
                                }
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("पेस्ट करें")
                        }

                        if (guidePlatform.officialUrl.isNotBlank()) {
                            Button(
                                onClick = {
                                    selectedGuidePlatform = null
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(guidePlatform.officialUrl)))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1.2f).height(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ऐप खोलें", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformDirectoryCard(
    platform: SourcePlatform,
    onClickGuide: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (LocalAjmeriColors.current.isDark) LocalAjmeriColors.current.cardBorder else HairlineGrey),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .clickable(onClick = onClickGuide)
            .testTag("platform_card_${platform.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        ) {
            // Left content column: ↓ Name + Neon Green "शुरू करने का तरीका" pill button
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp, end = 100.dp, top = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = IconGrey,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = platform.displayName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = BrandYellow,
                    modifier = Modifier.height(34.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "शुरू करने का तरीका",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark
                        )
                    }
                }
            }

            // Bottom-right overlapping tilted outlined logo
            PlatformOutlineLogo(
                platform = platform,
                size = 80.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 14.dp)
            )
        }
    }
}
