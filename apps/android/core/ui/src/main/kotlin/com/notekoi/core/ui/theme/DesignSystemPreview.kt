package com.notekoi.core.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Step 3 Token & Typography Preview:
 * Visualizes Royal Plum & Gold (Light) and Nocturne Plum (Dark) theme tokens,
 * extended semantic tokens, surface ladder, typography scale (>=12sp floor),
 * progress contrast treatment, and 48dp minimum touch targets.
 */
@Composable
fun NoteKoiDesignSystemGallery(
    modeName: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val radii = NoteKoiTokens.radii
    val sizes = NoteKoiTokens.sizes

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.background,
        contentColor = colors.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.section),
        ) {
            // Admin Header Token Sample
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.adminHeader)
                    .padding(horizontal = spacing.lg, vertical = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = "NoteKoi Theme Tokens",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ext.onAdminHeader,
                )
                Text(
                    text = "$modeName · Outfit + DM Sans + IBM Plex Mono",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.onAdminHeaderMuted,
                )
                Text(
                    text = "Min text: 12sp · Min target: 48dp · Dynamic color: OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.gold,
                )
            }

            // 1. Core Brand Palette
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = "1. Brand & Core Tokens",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    PaletteSwatch(
                        name = "Primary",
                        containerColor = colors.primary,
                        textColor = colors.onPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    PaletteSwatch(
                        name = "Orchid",
                        containerColor = ext.orchid,
                        textColor = ext.onOrchid,
                        modifier = Modifier.weight(1f),
                    )
                    PaletteSwatch(
                        name = "Gold",
                        containerColor = ext.gold,
                        textColor = ext.onGold,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    PaletteSwatch(
                        name = "Active Tab",
                        containerColor = ext.activeTab,
                        textColor = ext.onActiveTab,
                        modifier = Modifier.weight(1f),
                    )
                    PaletteSwatch(
                        name = "Admin Hdr",
                        containerColor = ext.adminHeader,
                        textColor = ext.onAdminHeader,
                        modifier = Modifier.weight(1f),
                    )
                    PaletteSwatch(
                        name = "Secondary",
                        containerColor = colors.secondary,
                        textColor = colors.onSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 2. Surface Ladder
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = "2. Surface Ladder",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    SurfaceStepSwatch("Lowest", colors.surfaceContainerLowest, Modifier.weight(1f))
                    SurfaceStepSwatch("Low", colors.surfaceContainerLow, Modifier.weight(1f))
                    SurfaceStepSwatch("Base", colors.surfaceContainer, Modifier.weight(1f))
                    SurfaceStepSwatch("High", colors.surfaceContainerHigh, Modifier.weight(1f))
                    SurfaceStepSwatch("Max", colors.surfaceContainerHighest, Modifier.weight(1f))
                }
            }

            // 3. Semantic Status & Progress
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = "3. Status Containers & Progress",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    SemanticPill("Success", ext.successContainer, ext.onSuccessContainer, Modifier.weight(1f))
                    SemanticPill("Warning", ext.warningContainer, ext.onWarningContainer, Modifier.weight(1f))
                    SemanticPill("Error", colors.errorContainer, colors.onErrorContainer, Modifier.weight(1f))
                }
                Surface(
                    color = colors.surfaceContainer,
                    shape = RoundedCornerShape(radii.md),
                    border = BorderStroke(sizes.hairline, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Reading progress",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.onSurface,
                            )
                            Text(
                                text = "68% · 12/18",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.progressText,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { 0.68f },
                            color = ext.progress,
                            trackColor = ext.progressTrack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.progressBarHeight)
                                .clip(RoundedCornerShape(radii.pill)),
                        )
                    }
                }
            }

            // 4. Typography Scale (Outfit / DM Sans / IBM Plex Mono)
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = "4. Typography Scale (>= 12sp floor)",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                )
                Surface(
                    color = noteKoiCardContainerColor(),
                    shape = RoundedCornerShape(radii.md),
                    border = BorderStroke(sizes.hairline, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text("Display Small · Outfit 24sp", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
                        Text("Headline Small · Outfit 20sp", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                        Text("Title Medium · Outfit 16sp", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text("Body Large · DM Sans 16sp for readable long text.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                        Text("Body Medium · DM Sans 14sp primary metadata text.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        Text("Body Small · DM Sans 12sp minimum floor caption.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Text("LABEL SMALL · IBM PLEX MONO 12SP · CSE-3101 v2", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                }
            }

            // 5. Touch Target & Glass Fallback Preview
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = "5. 48dp Touch Target & Translucent Surface",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                )
                Surface(
                    color = ext.glassFill,
                    shape = RoundedCornerShape(radii.lg),
                    border = BorderStroke(sizes.hairline, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sizes.minTouchTarget),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "GlassSurface fallback token (API 26–30 safe)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatch(
    name: String,
    containerColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val radii = NoteKoiTokens.radii
    val spacing = NoteKoiTokens.spacing
    Surface(
        color = containerColor,
        contentColor = textColor,
        shape = RoundedCornerShape(radii.md),
        border = BorderStroke(NoteKoiTokens.sizes.hairline, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(64.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.sm),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = containerColor.toHexString(),
                style = NoteKoiMonoStyle,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SurfaceStepSwatch(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val radii = NoteKoiTokens.radii
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NoteKoiTokens.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(radii.sm))
                .background(color)
                .border(NoteKoiTokens.sizes.hairline, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(radii.sm)),
        )
        Text(
            text = name,
            style = NoteKoiMonoStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SemanticPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(NoteKoiTokens.radii.sm),
        modifier = modifier.defaultMinSize(minHeight = NoteKoiTokens.sizes.minTouchTarget),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = NoteKoiTokens.spacing.sm),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

private fun Color.toHexString(): String {
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(r, g, b)
}

@Preview(
    name = "Royal Plum & Gold (Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 960,
)
@Composable
fun DesignSystemGalleryLightPreview() {
    NoteKoiTheme(darkTheme = false) {
        NoteKoiDesignSystemGallery(modeName = "Royal Plum & Gold (Light)")
    }
}

@Preview(
    name = "Nocturne Plum (Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 960,
)
@Composable
fun DesignSystemGalleryDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        NoteKoiDesignSystemGallery(modeName = "Nocturne Plum (Dark)")
    }
}
