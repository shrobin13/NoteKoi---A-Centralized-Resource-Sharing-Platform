package com.notekoi.core.ui.components

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTokens

/**
 * Reads the system animator duration scale so continuous animations pause when
 * the user enables "Remove animations" / reduced motion.
 */
@Composable
fun rememberIsReducedMotionEnabled(): Boolean {
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

/**
 * Translucent glass-inspired surface used for overlapping header cards and floating chrome.
 *
 * NOTE ON BACKDROP BLUR:
 * Android's built-in RenderEffect/Modifier.blur (API 31+) blurs a composable's own pixels,
 * not the content behind it. True backdrop blur requires adding `dev.chrisbanes.haze:haze`
 * (compatible 1.x version for Kotlin 2.0.21 + Compose BOM 2024.10.01: `1.1.1`).
 * Until that dependency is approved, GlassSurface renders an API 26+ safe translucent
 * frosted vertical gradient with a crisp highlight hairline border and soft elevation.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NoteKoiTokens.radii.xl,
    elevation: Dp = 8.dp,
    borderColor: Color = NoteKoiTokens.colors.glassBorder,
    content: @Composable BoxScope.() -> Unit,
) {
    val ext = NoteKoiTokens.colors
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(cornerRadius)

    val topFill = if (ext.isDark) {
        colors.surfaceContainer.copy(alpha = 0.90f)
    } else {
        colors.surfaceContainerLowest.copy(alpha = 0.88f)
    }
    val bottomFill = if (ext.isDark) {
        colors.surfaceContainer.copy(alpha = 0.96f)
    } else {
        colors.surfaceContainerLowest.copy(alpha = 0.97f)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = ext.adminHeader.copy(alpha = 0.22f),
                spotColor = ext.adminHeader.copy(alpha = 0.24f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(topFill, bottomFill),
                ),
            )
            .border(
                width = NoteKoiTokens.sizes.hairline,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (ext.isDark) ext.gold.copy(alpha = 0.26f) else colors.surfaceContainerLowest.copy(alpha = 0.90f),
                        borderColor,
                    ),
                ),
                shape = shape,
            ),
        content = content,
    )
}

/**
 * Pill-shaped SearchBar matching the redesign PNGs.
 * Supports either read-only tappable mode (for Home -> Library routing) or inline editing.
 */
@Composable
fun NoteKoiSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    readOnlyClick: (() -> Unit)? = null,
    showLeadingIcon: Boolean = false,
    isLoading: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val ext = NoteKoiTokens.colors
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes
    val radii = NoteKoiTokens.radii
    val shape = RoundedCornerShape(radii.pill)

    val pillContainer = if (ext.isDark) {
        colors.surfaceContainerHigh
    } else {
        colors.surfaceContainerLowest.copy(alpha = 0.92f)
    }

    val interactionModifier = if (readOnlyClick != null) {
        Modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = readOnlyClick)
    } else {
        Modifier
    }

    Surface(
        color = pillContainer,
        contentColor = colors.onSurface,
        shape = shape,
        border = BorderStroke(sizes.hairline, ext.glassBorder),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sizes.searchBarHeight)
            .then(interactionModifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (showLeadingIcon) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (readOnlyClick != null) {
                    Text(
                        text = if (query.isBlank()) placeholder else query,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (query.isBlank()) colors.onSurfaceVariant else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = placeholder },
                    )
                }
            }
            if (isLoading && readOnlyClick == null) {
                CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(sizes.iconSm),
                )
            } else if (readOnlyClick == null && query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(sizes.minTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                }
            }
        }
    }
}

/**
 * Curved Royal Plum / Admin header with search bar, circular notification bell,
 * greeting/subtitle, and vector-drawn floating open book matching the PNG artwork.
 */
@Composable
fun BookHeader(
    title: String,
    subtitle: String,
    searchPlaceholder: String,
    onSearchClick: () -> Unit,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAdminTone: Boolean = false,
    unreadNotificationCount: Int = 0,
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSearchSubmit: () -> Unit = onSearchClick,
    bottomOverlapSpace: Dp = 56.dp,
    animateBook: Boolean = true,
) {
    val ext = NoteKoiTokens.colors
    val colors = MaterialTheme.colorScheme
    val spacing = NoteKoiTokens.spacing
    val sizes = NoteKoiTokens.sizes

    val headerBrush = if (isAdminTone) {
        Brush.verticalGradient(
            colors = listOf(ext.adminHeader, ext.adminHeader),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(ext.headerGradientStart, ext.headerGradientEnd),
        )
    }

    val reducedMotion = rememberIsReducedMotionEnabled()
    val floatOffsetDp = if (animateBook && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "book_float")
        val anim by transition.animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "book_float_y",
        )
        anim
    } else {
        0f
    }

    val shape = RoundedCornerShape(
        bottomStart = 28.dp,
        bottomEnd = 28.dp,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(headerBrush)
            .statusBarsPadding()
            .padding(
                start = spacing.lg,
                end = spacing.lg,
                top = spacing.lg,
                bottom = bottomOverlapSpace,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        // Top Search + Notification Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            NoteKoiSearchBar(
                query = searchQuery,
                placeholder = searchPlaceholder,
                onQueryChange = { onSearchQueryChange?.invoke(it) },
                onSearch = onSearchSubmit,
                readOnlyClick = if (onSearchQueryChange == null) onSearchClick else null,
                modifier = Modifier.weight(1f),
            )

            Box(contentAlignment = Alignment.TopEnd) {
                Surface(
                    onClick = onNotificationClick,
                    shape = CircleShape,
                    color = if (ext.isDark) colors.surfaceContainerHigh else colors.surfaceContainerLowest.copy(alpha = 0.92f),
                    contentColor = colors.onSurface,
                    border = BorderStroke(sizes.hairline, ext.glassBorder),
                    modifier = Modifier.size(sizes.searchBarHeight),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = if (unreadNotificationCount > 0) {
                                "Inbox, $unreadNotificationCount unread"
                            } else {
                                "Inbox"
                            },
                            tint = colors.onSurface,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                }

                if (unreadNotificationCount > 0) {
                    val label = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString()
                    Surface(
                        color = ext.gold,
                        contentColor = ext.onGold,
                        shape = RoundedCornerShape(NoteKoiTokens.radii.pill),
                        modifier = Modifier.padding(top = 0.dp, end = 0.dp),
                    ) {
                        Text(
                            text = label,
                            style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        // Greeting + Vector Floating Book Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    color = ext.onAdminHeader,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ext.onAdminHeaderMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FloatingBookIllustration(
                modifier = Modifier
                    .size(width = 148.dp, height = 108.dp)
                    .graphicsLayer { translationY = floatOffsetDp * density },
            )
        }
    }
}

/**
 * Vector illustration of the open floating book matching Student.png and Super admin.png.
 * Built strictly from theme tokens so it adapts cleanly across Light and Dark themes.
 */
@Composable
fun FloatingBookIllustration(
    modifier: Modifier = Modifier,
) {
    val ext = NoteKoiTokens.colors
    val colors = MaterialTheme.colorScheme

    val goldCover = ext.gold
    val pageBright = if (ext.isDark) colors.onSurface else colors.surfaceContainerLowest
    val pageShade = if (ext.isDark) colors.onSurfaceVariant.copy(alpha = 0.65f) else colors.surfaceContainerHigh
    val lineInk = if (ext.isDark) ext.adminHeader.copy(alpha = 0.72f) else colors.onSurfaceVariant.copy(alpha = 0.75f)
    val shadowColor = ext.adminHeader.copy(alpha = 0.45f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Elliptical soft drop shadow beneath book
        drawOval(
            color = shadowColor,
            topLeft = Offset(w * 0.14f, h * 0.87f),
            size = Size(w * 0.72f, h * 0.11f),
        )

        // Gold curved outer cover (left + right wings meeting at center spine)
        val coverPath = Path().apply {
            moveTo(w * 0.04f, h * 0.56f)
            quadraticTo(w * 0.28f, h * 0.50f, w * 0.50f, h * 0.64f)
            quadraticTo(w * 0.72f, h * 0.50f, w * 0.96f, h * 0.56f)
            lineTo(w * 0.96f, h * 0.79f)
            quadraticTo(w * 0.72f, h * 0.73f, w * 0.50f, h * 0.87f)
            quadraticTo(w * 0.28f, h * 0.73f, w * 0.04f, h * 0.79f)
            close()
        }
        drawPath(path = coverPath, color = goldCover)

        // Open Left Page (bright cream)
        val leftPage = Path().apply {
            moveTo(w * 0.08f, h * 0.53f)
            quadraticTo(w * 0.30f, h * 0.46f, w * 0.495f, h * 0.61f)
            lineTo(w * 0.495f, h * 0.82f)
            quadraticTo(w * 0.29f, h * 0.68f, w * 0.08f, h * 0.75f)
            close()
        }
        drawPath(path = leftPage, color = pageBright)

        // Open Right Page (subtle lavender shade)
        val rightPage = Path().apply {
            moveTo(w * 0.505f, h * 0.61f)
            quadraticTo(w * 0.70f, h * 0.46f, w * 0.92f, h * 0.53f)
            lineTo(w * 0.92f, h * 0.75f)
            quadraticTo(w * 0.71f, h * 0.68f, w * 0.505f, h * 0.82f)
            close()
        }
        drawPath(path = rightPage, color = pageShade)

        // Center spine crease
        drawLine(
            color = goldCover.copy(alpha = 0.85f),
            start = Offset(w * 0.50f, h * 0.60f),
            end = Offset(w * 0.50f, h * 0.84f),
            strokeWidth = w * 0.015f,
            cap = StrokeCap.Round,
        )

        // Floating/Turning Left Page (arched up)
        val turningLeft = Path().apply {
            moveTo(w * 0.50f, h * 0.60f)
            quadraticTo(w * 0.40f, h * 0.24f, w * 0.17f, h * 0.16f)
            quadraticTo(w * 0.29f, h * 0.09f, w * 0.38f, h * 0.16f)
            quadraticTo(w * 0.45f, h * 0.31f, w * 0.50f, h * 0.60f)
            close()
        }
        drawPath(path = turningLeft, color = pageBright)

        // Floating/Turning Right Page (arched up, slightly shaded)
        val turningRight = Path().apply {
            moveTo(w * 0.50f, h * 0.60f)
            quadraticTo(w * 0.58f, h * 0.19f, w * 0.74f, h * 0.05f)
            quadraticTo(w * 0.82f, h * 0.11f, w * 0.86f, h * 0.20f)
            quadraticTo(w * 0.66f, h * 0.27f, w * 0.50f, h * 0.60f)
            close()
        }
        drawPath(path = turningRight, color = pageShade)

        // Left page geometric sketch (triangle/prism matching PNG)
        val diagramStroke = Stroke(
            width = w * 0.010f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val diagram = Path().apply {
            moveTo(w * 0.16f, h * 0.64f)
            lineTo(w * 0.26f, h * 0.54f)
            lineTo(w * 0.39f, h * 0.62f)
            close()
            moveTo(w * 0.26f, h * 0.54f)
            lineTo(w * 0.28f, h * 0.65f)
        }
        drawPath(path = diagram, color = lineInk, style = diagramStroke)

        // Right page text lines (3 curved lines matching PNG)
        val textStroke = Stroke(width = w * 0.010f, cap = StrokeCap.Round)
        val line1 = Path().apply {
            moveTo(w * 0.60f, h * 0.61f)
            quadraticTo(w * 0.71f, h * 0.55f, w * 0.82f, h * 0.56f)
        }
        val line2 = Path().apply {
            moveTo(w * 0.60f, h * 0.66f)
            quadraticTo(w * 0.71f, h * 0.60f, w * 0.84f, h * 0.61f)
        }
        val line3 = Path().apply {
            moveTo(w * 0.60f, h * 0.71f)
            quadraticTo(w * 0.69f, h * 0.66f, w * 0.79f, h * 0.67f)
        }
        drawPath(path = line1, color = lineInk, style = textStroke)
        drawPath(path = line2, color = lineInk, style = textStroke)
        drawPath(path = line3, color = lineInk, style = textStroke)
    }
}
