package com.notekoi.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notekoi.core.model.AudienceType
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.ui.R
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.noteKoiCardContainerColor

/**
 * Branded NoteKoi Logo Header for Auth, Onboarding, and Dialogs.
 */
@Composable
fun NoteKoiLogoHeader(
    modifier: Modifier = Modifier,
    title: String = "NoteKoi",
    subtitle: String = "Centralized Academic Resource Platform",
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            Image(
                painter = painterResource(id = R.drawable.notekoi_logo_mark),
                contentDescription = "NoteKoi Brand Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = 1.28f, scaleY = 1.28f),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Top App Bar with explicit NoteKoi Top Branding & Institutional Scope Context:
 * - Left: Crisp 32.dp logo mark + Outfit Bold Title & Institutional Scope Context Subtitle
 * - Right: Offline pill, Inbox Notification Bell (wrapped in BadgedBox), and Profile Monogram Avatar / Sign in button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteKoiTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isOffline: Boolean = false,
    isGuest: Boolean = false,
    userInitials: String = "NK",
    unreadNotificationCount: Int = 0,
    showAuthorityMenu: Boolean = false,
    authorityPendingCount: Int = 0,
    onAuthorityMenuClick: (() -> Unit)? = null,
    onExitAuthorityClick: (() -> Unit)? = null,
    onNotificationClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onProfileOrSignInClick: () -> Unit,
) {
    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onBackClick != null) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = if (showAuthorityMenu) 0.dp else 12.dp, end = 4.dp),
                ) {
                    if (showAuthorityMenu && onAuthorityMenuClick != null) {
                        IconButton(
                            onClick = onAuthorityMenuClick,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            if (authorityPendingCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError,
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Menu,
                                        contentDescription = "Open authority menu",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Open authority menu",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp)),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.notekoi_logo_mark),
                            contentDescription = "NoteKoi Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(scaleX = 1.25f, scaleY = 1.25f),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (title == "Home" || title.isBlank()) "NoteKoi" else title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isOffline) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = "Offline mode",
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Offline",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }

                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onSearchClick != null) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search resources",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!isGuest && onNotificationClick != null) {
                    val badgeLabel = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString()
                    val bellDesc = if (unreadNotificationCount > 0) "Inbox, $unreadNotificationCount unread" else "Inbox Notifications"
                    if (unreadNotificationCount > 0 && isLargeFont) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onNotificationClick)
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = bellDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = onNotificationClick,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            if (unreadNotificationCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            )
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = bellDesc,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = bellDesc,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (onExitAuthorityClick != null) {
                    TextButton(
                        onClick = onExitAuthorityClick,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Exit",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                } else if (isGuest) {
                    Button(
                        onClick = onProfileOrSignInClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sign in", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onProfileOrSignInClick),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Text(
                                text = userInitials.take(2).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}

/**
 * Branded Sub-Screen Top Bar for drill-down screens (flexible height for 2x font scale).
 */
@Composable
fun NoteKoiSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    applyStatusBarPadding: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}

/**
 * Actionable Status Card:
 * Tinted container, 22dp rounded corners, icon badge in 12dp box, Outfit Bold title, DM Sans subtitle,
 * and 48dp minimum height CTA button.
 */
@Composable
fun NoteKoiActionStatusCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    color = contentColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = contentColor.copy(alpha = 0.9f),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val actionInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Button(
                    onClick = onAction,
                    interactionSource = actionInteractionSource,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = contentColor,
                        contentColor = containerColor,
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .pressScale(actionInteractionSource),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    TextButton(
                        onClick = onSecondaryAction,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            color = contentColor,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Continue Reading Card (Horizontal Carousel Card)
 */
@Composable
fun NoteKoiContinueReadingCard(
    title: String,
    courseLabel: String,
    versionLabel: String = "",
    pageLabel: String = versionLabel,
    isProtected: Boolean = false,
    modifier: Modifier = Modifier,
    statusLabel: String? = null,
    statusIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val meta = if (versionLabel.isNotBlank()) versionLabel else pageLabel
    val cardInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = cardInteractionSource,
        color = noteKoiCardContainerColor(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .width(238.dp)
            .defaultMinSize(minHeight = 48.dp)
            .pressScale(cardInteractionSource),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = courseLabel,
                    style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = meta,
                    style = NoteKoiMonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isProtected) {
                    ProtectedBadge()
                }
                if (statusLabel != null && statusIcon != null) {
                    NoteKoiStatusBadge(
                        label = statusLabel,
                        icon = statusIcon,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/**
 * Course Card
 */
@Composable
fun NoteKoiCourseCard(
    codeLabel: String,
    title: String,
    subtitle: String,
    fileCount: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val courseInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = courseInteractionSource,
        color = noteKoiCardContainerColor(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .pressScale(courseInteractionSource),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = codeLabel,
                            style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (fileCount != null) {
                        Text(
                            text = "$fileCount files",
                            style = NoteKoiMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Universal Resource Card with Provenance Tagging & Explicit Details Button:
 * Displays Origin Pill (College), Audience pill, File Type badge, Title, Mono Academic Metadata,
 * Uploader name & role tag, Protected badge, and explicit >= 48dp Details CTA.
 */
@Composable
fun NoteKoiResourceCard(
    title: String,
    courseName: String,
    uploaderName: String,
    fileTypeBadge: String,
    monoMeta: String,
    isProtected: Boolean,
    modifier: Modifier = Modifier,
    statusLabel: String? = null,
    statusIcon: ImageVector? = null,
    rejectionReason: String? = null,
    collegeName: String? = null,
    isCrossCollege: Boolean = false,
    audienceLabel: String? = null,
    uploaderRoleTag: String? = null,
    onDetailsClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val courseInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = courseInteractionSource,
        color = noteKoiCardContainerColor(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .pressScale(courseInteractionSource),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Provenance Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Origin Pill
                Surface(
                    color = if (isCrossCollege) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (isCrossCollege) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = collegeName ?: "NoteKoi Platform",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Audience / Status Badges
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!audienceLabel.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = audienceLabel,
                                style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (statusLabel != null && statusIcon != null) {
                        NoteKoiStatusBadge(label = statusLabel, icon = statusIcon)
                    }
                }
            }

            // Middle Content: File Badge + Course + Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = if (isProtected) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (isProtected) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = fileTypeBadge,
                        style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = courseName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Academic Path & Uploader Meta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "by $uploaderName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!uploaderRoleTag.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = uploaderRoleTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = monoMeta,
                    style = NoteKoiMonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!rejectionReason.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Rejected: $rejectionReason",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            // Bottom Action Row (Uploader protection + Details button)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    if (isProtected) {
                        ProtectedBadge()
                    }
                }

                if (onDetailsClick != null) {
                    OutlinedButton(
                        onClick = onDetailsClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Overloaded NoteKoiResourceCard accepting a ResourceListItem directly.
 */
@Composable
fun NoteKoiResourceCard(
    item: ResourceListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentCollegeId: String? = null,
    onDetailsClick: (() -> Unit)? = null,
) {
    val fileBadge = when (item.mimeType) {
        "application/pdf" -> "PDF"
        "image/png" -> "PNG"
        "image/jpeg" -> "JPG"
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "DOCX"
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "PPTX"
        else -> item.resourceType.take(4).uppercase()
    }

    val sizeText = item.sizeBytes?.let { bytes ->
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f MB", mb) else "${(bytes / 1024).coerceAtLeast(1)} KB"
    } ?: ""
    val versionText = item.versionNo?.let { "v$it" } ?: "v1"
    val monoMeta = if (sizeText.isNotEmpty()) "$versionText · $sizeText" else versionText

    val isCross = currentCollegeId != null && item.collegeId != currentCollegeId
    val audienceText = when (item.audience) {
        AudienceType.PLATFORM -> "Platform"
        AudienceType.COLLEGE -> "College"
        AudienceType.PERMITTED -> "Batch Shared"
        AudienceType.PRIVATE -> "Private"
    }

    NoteKoiResourceCard(
        title = item.title,
        courseName = item.course.name,
        uploaderName = item.uploader.name,
        fileTypeBadge = fileBadge,
        monoMeta = monoMeta,
        isProtected = item.isProtected,
        rejectionReason = item.rejectionReason,
        collegeName = item.college?.name ?: "NoteKoi College",
        isCrossCollege = isCross,
        audienceLabel = audienceText,
        uploaderRoleTag = item.uploaderType.name.replace("_", " "),
        onDetailsClick = onDetailsClick,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * Resource Provenance & Metadata Details Sheet:
 * Displays Origin Card, Ownership & Governance Card, File Metadata Card, and Primary Open CTA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceInfoBottomSheet(
    item: ResourceListItem,
    onOpenResource: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val fileBadge = when (item.mimeType) {
        "application/pdf" -> "PDF"
        "image/png" -> "PNG"
        "image/jpeg" -> "JPG"
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "DOCX"
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "PPTX"
        else -> item.resourceType.take(4).uppercase()
    }

    val sizeText = item.sizeBytes?.let { bytes ->
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f MB", mb) else "${(bytes / 1024).coerceAtLeast(1)} KB"
    } ?: "Unknown size"

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (item.isProtected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (item.isProtected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = fileBadge,
                            style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            // Badges row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = "Audience: ${item.audience.name}",
                        style = NoteKoiMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                if (item.isProtected) {
                    ProtectedBadge()
                }
            }

            // 1. Where It Belongs (Origin Card)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Where It Belongs (Provenance)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ProvenanceKeyValueRow("Institution / College", item.college?.name ?: "NoteKoi Platform")
                    ProvenanceKeyValueRow("Department", item.department.name)
                    item.semester?.let { ProvenanceKeyValueRow("Session / Semester", it) }
                    ProvenanceKeyValueRow("Course", item.course.name)
                    item.category?.let { ProvenanceKeyValueRow("Category", it) }
                }
            }

            // 2. Ownership & Security Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Ownership & Security",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ProvenanceKeyValueRow("Uploaded by", "${item.uploader.name} (${item.uploaderType.name})")
                    ProvenanceKeyValueRow("Status", item.state.name)
                    ProvenanceKeyValueRow(
                        "Security Level",
                        if (item.isProtected) "AES-256-GCM In-app encrypted vault" else "Standard public download",
                    )
                }
            }

            // 3. File Metadata Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "File Metadata",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ProvenanceKeyValueRow("Version", "v${item.versionNo ?: 1}")
                    ProvenanceKeyValueRow("Format / MIME", item.mimeType ?: "Unknown")
                    ProvenanceKeyValueRow("File Size", sizeText)
                }
            }

            // Bottom CTA Buttons (>= 48.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        onOpenResource(item.id)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp),
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Open Resource",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }

                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = {
                            onSecondaryAction()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 52.dp),
                    ) {
                        Text(secondaryActionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProvenanceKeyValueRow(key: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Status Badge pairing an icon with an explicit text label (Never icon-only or color-only):
 * Enforces >= 12sp text floor and minimum height.
 */
@Composable
fun NoteKoiStatusBadge(
    label: String,
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier.defaultMinSize(minHeight = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

/**
 * Royal Amethyst Protected Badge:
 * Always pairs lock icon with explicit "Protected" text label.
 */
@Composable
fun ProtectedBadge(modifier: Modifier = Modifier) {
    NoteKoiStatusBadge(
        label = "Protected",
        icon = Icons.Outlined.Lock,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier,
    )
}

/**
 * Single Extended "+ Upload" Floating Action Button matching M3 mockup:
 * - Container: primaryContainer (Fresh Mint)
 * - Content: onPrimaryContainer (Deep Pine)
 * - Shape: 16dp rounded corners
 * - Height: 56dp
 * - Outfit Bold 14sp text
 */
@Composable
fun NoteKoiUploadFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Upload",
) {
    val fabInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    ExtendedFloatingActionButton(
        onClick = onClick,
        interactionSource = fabInteractionSource,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(12.dp),
        icon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(22.dp)) },
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .pressScale(fabInteractionSource),
    )
}

@Composable
fun NoteKoiLoadingState(
    message: String = "Loading...",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun NoteKoiEmptyState(
    title: String,
    description: String,
    icon: ImageVector = Icons.Outlined.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CircleShape,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun NoteKoiErrorState(
    message: String,
    retryLabel: String = "Retry",
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoteKoiEmptyState(
        title = "Something went wrong",
        description = message,
        icon = Icons.Outlined.ErrorOutline,
        actionLabel = retryLabel,
        onAction = onRetry,
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

private val samplePreviewResourceItem = ResourceListItem(
    id = "res_preview_1",
    title = "Distributed Systems & Consensus Protocols (Raft & Paxos)",
    description = "Comprehensive lecture slides covering state machine replication.",
    tags = listOf("CSE", "Distributed Systems"),
    resourceType = "SLIDES",
    audience = AudienceType.PLATFORM,
    isProtected = true,
    state = com.notekoi.core.model.ResourceState.APPROVED,
    uploaderType = com.notekoi.core.model.UploaderType.TEACHER,
    collegeId = "col_2",
    createdAt = "2026-11-20T10:00:00Z",
    updatedAt = "2026-11-25T14:30:00Z",
    uploader = com.notekoi.core.model.EntityRef("u_teacher_1", "Dr. Farhana Ahmed"),
    college = com.notekoi.core.model.EntityRef("col_2", "Dhaka Government College"),
    department = com.notekoi.core.model.EntityRef("d_cse", "Computer Science & Engineering"),
    course = com.notekoi.core.model.EntityRef("c_301", "CSE-301 Distributed Systems"),
    versionNo = 2,
    mimeType = "application/pdf",
    sizeBytes = 4_500_000L,
)

@androidx.compose.ui.tooling.preview.Preview(
    name = "Resource Card & Provenance Details - Light (Warm Paper)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun ResourceCardAndDetailsLightPreview() {
    com.notekoi.core.ui.theme.NoteKoiTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NoteKoiResourceCard(
                item = samplePreviewResourceItem,
                currentCollegeId = "col_1",
                onDetailsClick = {},
                onClick = {},
            )

            ResourceInfoBottomSheet(
                item = samplePreviewResourceItem,
                onOpenResource = {},
                onDismiss = {},
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "Resource Card & Provenance Details - Dark (Pine Charcoal)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun ResourceCardAndDetailsDarkPreview() {
    com.notekoi.core.ui.theme.NoteKoiTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NoteKoiResourceCard(
                item = samplePreviewResourceItem,
                currentCollegeId = "col_1",
                onDetailsClick = {},
                onClick = {},
            )

            ResourceInfoBottomSheet(
                item = samplePreviewResourceItem,
                onOpenResource = {},
                onDismiss = {},
            )
        }
    }
}
