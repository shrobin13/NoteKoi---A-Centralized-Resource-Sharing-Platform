package com.notekoi.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notekoi.core.model.AudienceType
import com.notekoi.core.model.ResourceListItem
import com.notekoi.core.model.ResourceState
import com.notekoi.core.ui.theme.LocalNoteKoiColors
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import java.util.Locale

data class FileRowAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val subtitle: String? = null,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

enum class FileRowTagTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    WARNING,
    ERROR,
    NEUTRAL,
}

data class CompactRowTagSpec(
    val label: String,
    val tone: FileRowTagTone = FileRowTagTone.NEUTRAL,
    val icon: ImageVector? = null,
)

fun fileTypeBadgeFor(mimeType: String?, resourceType: String? = null): String = when (mimeType) {
    "application/pdf" -> "PDF"
    "image/png" -> "PNG"
    "image/jpeg" -> "JPG"
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "DOCX"
    "application/vnd.ms-powerpoint",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "PPTX"
    else -> resourceType?.take(4)?.uppercase(Locale.US)?.ifBlank { "FILE" } ?: "FILE"
}

fun formatFileSize(sizeBytes: Long?): String {
    if (sizeBytes == null || sizeBytes <= 0L) return ""
    val mb = sizeBytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
    }
}

fun statusToneFor(state: ResourceState): FileRowTagTone = when (state) {
    ResourceState.APPROVED -> FileRowTagTone.PRIMARY
    ResourceState.PENDING -> FileRowTagTone.WARNING
    ResourceState.IN_REVIEW -> FileRowTagTone.SECONDARY
    ResourceState.REJECTED, ResourceState.DELETED -> FileRowTagTone.ERROR
}

fun audienceShortLabel(audience: AudienceType): String = when (audience) {
    AudienceType.PLATFORM -> "Platform"
    AudienceType.COLLEGE -> "College"
    AudienceType.PERMITTED -> "Batch"
    AudienceType.PRIVATE -> "Private"
}

@Composable
fun NoteKoiFileTypeTile(
    fileTypeBadge: String,
    isProtected: Boolean,
    modifier: Modifier = Modifier,
) {
    val extendedColors = LocalNoteKoiColors.current
    val (bgColor, fgColor) = when {
        isProtected -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        fileTypeBadge == "PDF" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        fileTypeBadge == "DOCX" || fileTypeBadge == "DOC" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        fileTypeBadge == "PPTX" || fileTypeBadge == "PPT" -> extendedColors.warningContainer to extendedColors.onWarningContainer
        fileTypeBadge == "PNG" || fileTypeBadge == "JPG" || fileTypeBadge == "JPEG" ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = fileTypeBadge.take(4),
            style = NoteKoiMonoStyle.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            ),
            color = fgColor,
            maxLines = 1,
        )
        if (isProtected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(13.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.tertiary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Protected",
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
    }
}

@Composable
fun CompactRowTag(
    label: String,
    tone: FileRowTagTone,
    icon: ImageVector? = null,
) {
    val (bgColor, fgColor) = compactTagColors(tone)

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        contentColor = fgColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun compactTagColors(tone: FileRowTagTone): Pair<Color, Color> {
    val extendedColors = LocalNoteKoiColors.current
    return when (tone) {
        FileRowTagTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        FileRowTagTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        FileRowTagTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        FileRowTagTone.WARNING -> extendedColors.warningContainer to extendedColors.onWarningContainer
        FileRowTagTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        FileRowTagTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * Reusable Google Drive–style compact list row (~64–76.dp tall) for dense directories,
 * governance queues, role lists, and academic structure CRUD lists.
 */
@Composable
fun NoteKoiCompactListRow(
    leadingBadge: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    tags: List<CompactRowTagSpec> = emptyList(),
    badgeTone: FileRowTagTone = FileRowTagTone.PRIMARY,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val (badgeBg, badgeFg) = compactTagColors(badgeTone)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(
                    start = 16.dp,
                    end = if (!selectionMode && onMoreClick != null) 4.dp else 16.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = leadingBadge.take(4),
                        style = NoteKoiMonoStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                        ),
                        color = badgeFg,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tags.forEach { tag ->
                            CompactRowTag(
                                label = tag.label,
                                tone = tag.tone,
                                icon = tag.icon,
                            )
                        }
                    }
                }
            }

            if (!selectionMode && onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More actions for $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * Google Drive–style compact file row (~68–76.dp height) for high-density file lists.
 */
fun formatFileRowMetaPrefix(
    courseName: String,
    sessionName: String? = null,
    versionLabel: String? = "v1",
    sizeLabel: String? = null,
): String = listOfNotNull(
    courseName.takeIf { it.isNotBlank() },
    sessionName?.takeIf { it.isNotBlank() },
    versionLabel?.takeIf { it.isNotBlank() },
    sizeLabel?.takeIf { it.isNotBlank() },
).joinToString(" · ")

@Composable
fun NoteKoiFileRow(
    title: String,
    courseName: String,
    fileTypeBadge: String,
    modifier: Modifier = Modifier,
    sessionName: String? = null,
    versionLabel: String? = "v1",
    sizeLabel: String? = null,
    collegeName: String? = null,
    isCrossCollege: Boolean = false,
    isProtected: Boolean = false,
    statusLabel: String? = null,
    statusTone: FileRowTagTone = FileRowTagTone.NEUTRAL,
    audienceLabel: String? = null,
    folderName: String? = null,
    extraBadgeLabel: String? = null,
    extraBadgeTone: FileRowTagTone = FileRowTagTone.TERTIARY,
    rejectionReason: String? = null,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    showMoreInSelectionMode: Boolean = false,
    showDivider: Boolean = true,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val rowBg = if (selectionMode && isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val metaPrefix = formatFileRowMetaPrefix(
        courseName = courseName,
        sessionName = sessionName,
        versionLabel = versionLabel,
        sizeLabel = sizeLabel,
    )

    val hasTags = !statusLabel.isNullOrBlank() ||
        !audienceLabel.isNullOrBlank() ||
        !folderName.isNullOrBlank() ||
        isProtected ||
        !extraBadgeLabel.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                    )
                }
            } else {
                NoteKoiFileTypeTile(
                    fileTypeBadge = fileTypeBadge,
                    isProtected = isProtected,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Line 1: Title
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Line 2: Compact metadata (wraps up to 2 lines); omit redundant same-college name when metaPrefix is present
                val secondaryColor = MaterialTheme.colorScheme.secondary
                val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
                val showCollegeName = !collegeName.isNullOrBlank() && (isCrossCollege || metaPrefix.isBlank())
                val metaAnnotated = buildAnnotatedString {
                    withStyle(SpanStyle(color = mutedColor)) {
                        append(metaPrefix)
                    }
                    if (showCollegeName) {
                        if (metaPrefix.isNotEmpty()) {
                            withStyle(SpanStyle(color = mutedColor)) {
                                append(" · ")
                            }
                        }
                        withStyle(
                            SpanStyle(
                                color = if (isCrossCollege) secondaryColor else mutedColor,
                                fontWeight = if (isCrossCollege) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        ) {
                            append(collegeName)
                        }
                    }
                }
                if (metaAnnotated.text.isNotEmpty()) {
                    Text(
                        text = metaAnnotated,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Line 3: Compact metadata tags (6.dp radius, single row)
                if (hasTags) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!statusLabel.isNullOrBlank()) {
                            CompactRowTag(label = statusLabel, tone = statusTone)
                        }
                        if (!audienceLabel.isNullOrBlank()) {
                            CompactRowTag(label = audienceLabel, tone = FileRowTagTone.NEUTRAL)
                        }
                        if (!folderName.isNullOrBlank()) {
                            CompactRowTag(
                                label = folderName,
                                tone = FileRowTagTone.NEUTRAL,
                                icon = Icons.Outlined.Folder,
                            )
                        }
                        if (isProtected) {
                            CompactRowTag(
                                label = "Protected",
                                tone = FileRowTagTone.TERTIARY,
                                icon = Icons.Outlined.Lock,
                            )
                        }
                        if (!extraBadgeLabel.isNullOrBlank()) {
                            CompactRowTag(label = extraBadgeLabel, tone = extraBadgeTone)
                        }
                    }
                }

                // Optional 1-line rejection note
                if (!rejectionReason.isNullOrBlank()) {
                    Text(
                        text = "Rejected: $rejectionReason",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }

            if (!selectionMode || showMoreInSelectionMode) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More actions for $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * Convenience wrapper for rendering a ResourceListItem as a compact NoteKoiFileRow.
 */
@Composable
fun NoteKoiFileRow(
    item: ResourceListItem,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentCollegeId: String? = null,
    showStatusTag: Boolean = false,
    showAudienceTag: Boolean = true,
    folderName: String? = null,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    showMoreInSelectionMode: Boolean = false,
    showDivider: Boolean = true,
) {
    val fileBadge = fileTypeBadgeFor(item.mimeType, item.resourceType)
    val sizeText = formatFileSize(item.sizeBytes)
    val isCrossCollege = currentCollegeId != null && item.collegeId != currentCollegeId

    NoteKoiFileRow(
        title = item.title,
        courseName = item.course.name,
        fileTypeBadge = fileBadge,
        sessionName = item.session?.name,
        versionLabel = "v${item.versionNo ?: 1}",
        sizeLabel = sizeText,
        collegeName = item.college?.name ?: if (isCrossCollege) "Other college" else null,
        isCrossCollege = isCrossCollege,
        isProtected = item.isProtected,
        statusLabel = if (showStatusTag) item.state.label else null,
        statusTone = statusToneFor(item.state),
        audienceLabel = if (showAudienceTag) audienceShortLabel(item.audience) else null,
        folderName = folderName,
        rejectionReason = if (item.state == ResourceState.REJECTED) {
            item.rejectionReason ?: "Needs revision — upload a new version."
        } else null,
        selectionMode = selectionMode,
        isSelected = isSelected,
        showMoreInSelectionMode = showMoreInSelectionMode,
        showDivider = showDivider,
        onClick = onClick,
        onMoreClick = onMoreClick,
        modifier = modifier,
    )
}

/**
 * Clean ModalBottomSheet displaying file header + 52.dp ListItem actions for any NoteKoiFileRow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteKoiFileActionsSheet(
    title: String,
    subtitle: String,
    fileTypeBadge: String,
    isProtected: Boolean,
    actions: List<FileRowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        FileActionsSheetContent(
            title = title,
            subtitle = subtitle,
            fileTypeBadge = fileTypeBadge,
            isProtected = isProtected,
            actions = actions,
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun FileActionsSheetContent(
    title: String,
    subtitle: String,
    fileTypeBadge: String,
    isProtected: Boolean,
    actions: List<FileRowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
    ) {
        // Compact header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NoteKoiFileTypeTile(
                fileTypeBadge = fileTypeBadge,
                isProtected = isProtected,
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )

        ActionSheetActionList(actions = actions, onDismiss = onDismiss)
    }
}

/**
 * Clean ModalBottomSheet displaying row header + 52.dp ListItem actions for any NoteKoiCompactListRow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteKoiRowActionsSheet(
    title: String,
    subtitle: String,
    actions: List<FileRowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    leadingBadge: String? = null,
    badgeTone: FileRowTagTone = FileRowTagTone.PRIMARY,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (badgeBg, badgeFg) = compactTagColors(badgeTone)

    NoteKoiModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!leadingBadge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = leadingBadge.take(4),
                            style = NoteKoiMonoStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = badgeFg,
                            maxLines = 1,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )

            ActionSheetActionList(actions = actions, onDismiss = onDismiss)
        }
    }
}

@Composable
private fun ActionSheetActionList(
    actions: List<FileRowAction>,
    onDismiss: () -> Unit,
) {
    actions.forEach { action ->
        val tint = if (action.isDestructive) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val iconTint = if (action.isDestructive) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }

        ListItem(
            leadingContent = {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    tint = iconTint,
                )
            },
            headlineContent = {
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = tint,
                )
            },
            supportingContent = action.subtitle?.let { sub ->
                {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (action.isDestructive) MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .clickable {
                    onDismiss()
                    action.onClick()
                },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Text(
                text = "Close",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

fun buildFileActionSubtitle(item: ResourceListItem): String {
    val sizeText = formatFileSize(item.sizeBytes)
    return listOfNotNull(
        item.course.name.takeIf { it.isNotBlank() },
        "v${item.versionNo ?: 1}",
        sizeText.takeIf { it.isNotBlank() },
        item.college?.name?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
}

@Preview(
    name = "File Actions Sheet - Dark (Pine Charcoal)",
    showBackground = true,
    widthDp = 390,
    heightDp = 520,
)
@Composable
fun FileActionsSheetDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FileActionsSheetContent(
                title = "Operating Systems Virtual Memory & Demand Paging (Full Lecture Notes)",
                subtitle = "CSE-301 Operating Systems · v2 · 4.2 MB · Rajshahi College",
                fileTypeBadge = "PDF",
                isProtected = true,
                actions = listOf(
                    FileRowAction("open", "Open resource", Icons.Outlined.Visibility) {},
                    FileRowAction("details", "Details & provenance", Icons.Outlined.Info) {},
                    FileRowAction(
                        id = "move",
                        label = "Assign / Move folder",
                        icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                        subtitle = "Currently in Midterm Notes",
                    ) {},
                    FileRowAction("version", "Upload new version", Icons.Outlined.UploadFile) {},
                    FileRowAction("share", "Share to sessions", Icons.Outlined.Share) {},
                    FileRowAction("remove", "Remove offline copy", Icons.Outlined.DeleteOutline, isDestructive = true) {},
                ),
                onDismiss = {},
            )
        }
    }
}
