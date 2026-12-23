package com.notekoi.feature.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notekoi.core.database.DownloadedFileEntity
import com.notekoi.core.model.*
import com.notekoi.core.ui.theme.LocalNoteKoiColors
import com.notekoi.core.ui.theme.NoteKoiMonoStyle
import com.notekoi.core.ui.theme.NoteKoiTheme
import com.notekoi.core.ui.theme.noteKoiCardContainerColor
import java.util.Locale

/**
 * Full-Screen Multi-College Profile & Identity Page.
 * Displays verified identity badge, institutional breakdown, active governance roles,
 * display name editor, cross-college opt-in switch, local storage metrics, and sign out CTA.
 */
@Composable
fun ProfileScreen(
    user: MeResponse,
    savedFiles: List<DownloadedFileEntity> = emptyList(),
    onUpdateDisplayName: (String) -> Unit,
    onClearPreviewCache: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenResubmitDialog: (() -> Unit)? = null,
) {
    var editedName by remember(user.name) { mutableStateOf(user.name) }
    var cacheClearedMessage by remember { mutableStateOf<String?>(null) }

    val profile = user.profile
    val isStudentOrCr = profile?.kind == "student"
    val isTeacher = profile?.kind == "teacher"
    val isPlatformAdmin = user.type == UserType.PLATFORM_ADMIN

    val standardFiles = remember(savedFiles) { savedFiles.filter { !it.isProtected } }
    val protectedFiles = remember(savedFiles) { savedFiles.filter { it.isProtected } }
    val standardBytes = remember(standardFiles) { standardFiles.sumOf { it.sizeBytes } }
    val protectedBytes = remember(protectedFiles) { protectedFiles.sumOf { it.sizeBytes } }
    val totalBytes = standardBytes + protectedBytes

    val standardMb = "%.1f".format(Locale.US, standardBytes / (1024.0 * 1024.0))
    val protectedMb = "%.1f".format(Locale.US, protectedBytes / (1024.0 * 1024.0))
    val totalMb = "%.1f".format(Locale.US, totalBytes / (1024.0 * 1024.0))

    val userInitials = remember(user.name) {
        user.name
            .split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifEmpty { "NK" }
    }

    val extColors = LocalNoteKoiColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Title Header
        Text(
            text = "Profile & Identity",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )

        // 1. Verified Identity Card (12dp rounded, 1dp hairline border)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = noteKoiCardContainerColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header Row: 64dp Avatar + Name + Verification Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = userInitials,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        // Badges Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            // Verification Status Badge
                            val status = profile?.verificationStatus ?: ProfileVerificationStatus.PENDING_VERIFICATION
                            when (status) {
                                ProfileVerificationStatus.ACTIVE -> {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Verified Active", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                                ProfileVerificationStatus.PENDING_VERIFICATION -> {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = extColors.warningContainer,
                                        contentColor = extColors.onWarningContainer,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Icon(Icons.Outlined.PendingActions, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Pending Verification", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                                ProfileVerificationStatus.REJECTED -> {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Rejected", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }

                            // Account Type Badge
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(
                                    text = user.type.name.replace("_", " "),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                // Rejection Banner if rejected
                if (profile?.verificationStatus == ProfileVerificationStatus.REJECTED) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Verification Rejected: ${profile.rejectedReason ?: "Invalid credentials"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            if (onOpenResubmitDialog != null) {
                                Button(
                                    onClick = onOpenResubmitDialog,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Edit & Resubmit Profile", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Institutional Identity Breakdown
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Institutional Context",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ProfileKeyValueRow(
                        key = "College",
                        value = if (isPlatformAdmin) "Global Platform" else (profile?.college?.name ?: "NoteKoi College"),
                    )

                    if (isTeacher) {
                        val deptList = profile?.departments?.joinToString { it.name }?.ifEmpty { null }
                        ProfileKeyValueRow(key = "Departments", value = deptList ?: profile?.department?.name ?: "All Departments")
                    } else if (isStudentOrCr) {
                        profile?.department?.name?.let { ProfileKeyValueRow(key = "Department", value = it) }
                        profile?.session?.name?.let { ProfileKeyValueRow(key = "Session / Batch", value = it) }
                        profile?.regNo?.let { ProfileKeyValueRow(key = "Registration No", value = it, isMono = true) }
                    }
                }

                // Active Governance Roles Section
                if (user.roles.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Active Governance Roles (${user.roles.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )

                        user.roles.forEach { role ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = role.role.name.replace("_", " "),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                        val scopeParts = listOfNotNull(
                                            role.college?.name,
                                            role.department?.name,
                                            role.session?.name,
                                        )
                                        Text(
                                            text = if (scopeParts.isNotEmpty()) scopeParts.joinToString(" · ") else "Global Scope",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    role.expiresAt?.let { exp ->
                                        Text(
                                            text = "Exp: $exp",
                                            style = NoteKoiMonoStyle.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Account Settings Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = noteKoiCardContainerColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Account Settings",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )

                // Display Name Editor
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Display name",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = editedName,
                            onValueChange = { editedName = it },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                if (editedName.isNotBlank() && editedName.trim() != user.name) {
                                    onUpdateDisplayName(editedName.trim())
                                }
                            },
                            enabled = editedName.isNotBlank() && editedName.trim() != user.name,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // 3. Offline Storage Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = noteKoiCardContainerColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Local offline storage",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "$totalMb MB",
                        style = NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Dual-color progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    val standardRatio = if (totalBytes > 0) (standardBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    val protectedRatio = if (totalBytes > 0) (protectedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (standardRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(standardRatio)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        if (protectedRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(protectedRatio)
                                    .background(MaterialTheme.colorScheme.tertiary),
                            )
                        }
                        if (standardRatio == 0f && protectedRatio == 0f) {
                            Spacer(Modifier.fillMaxSize())
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Standard: $standardMb MB (${standardFiles.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Protected: $protectedMb MB (${protectedFiles.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }

                OutlinedButton(
                    onClick = {
                        onClearPreviewCache()
                        cacheClearedMessage = "Temporary preview cache cleared"
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear preview cache", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }

                if (cacheClearedMessage != null) {
                    Text(
                        text = cacheClearedMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // 4. Session & Security Card: Sign Out CTA (52dp height)
        Button(
            onClick = onSignOutClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .padding(bottom = 116.dp),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Sign out of NoteKoi",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun ProfileKeyValueRow(
    key: String,
    value: String,
    isMono: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (isMono) NoteKoiMonoStyle.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

private val sampleUserStudentCr = MeResponse(
    id = "u1",
    name = "Arafat Rahman",
    email = "arafat.cse@notekoi.local",
    type = UserType.STUDENT,
    accountStatus = AccountStatus.ACTIVE,
    profile = UserProfileView(
        kind = "student",
        id = "p1",
        college = EntityRef("col1", "NoteKoi Demo College"),
        department = EntityRef("d1", "CSE Department"),
        session = EntityRef("s1", "CSE 2022-23"),
        regNo = "2022331045",
        includeOtherColleges = true,
        verificationStatus = ProfileVerificationStatus.ACTIVE,
    ),
    roles = listOf(
        PublicRole(
            id = "r1",
            role = UserRoleType.CR,
            scope = RoleScope.DEPARTMENT_SESSION,
            college = EntityRef("col1", "NoteKoi Demo College"),
            department = EntityRef("d1", "CSE Department"),
            session = EntityRef("s1", "CSE 2022-23"),
            expiresAt = "2027-06-30",
        ),
    ),
)

private val sampleUserTeacher = MeResponse(
    id = "u2",
    name = "Dr. Farhana Ahmed",
    email = "farhana.teacher@notekoi.local",
    type = UserType.TEACHER,
    accountStatus = AccountStatus.ACTIVE,
    profile = UserProfileView(
        kind = "teacher",
        id = "p2",
        college = EntityRef("col1", "NoteKoi Demo College"),
        departments = listOf(
            EntityRef("d1", "Computer Science & Engineering"),
            EntityRef("d2", "Electrical & Electronic Engineering"),
        ),
        verificationStatus = ProfileVerificationStatus.ACTIVE,
    ),
    roles = listOf(
        PublicRole(
            id = "r2",
            role = UserRoleType.SUB_ADMIN,
            scope = RoleScope.COLLEGE,
            college = EntityRef("col1", "NoteKoi Demo College"),
        ),
    ),
)

@Preview(name = "Profile Identity Student/CR - Light", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun ProfileIdentityStudentCrPreview() {
    NoteKoiTheme(darkTheme = false) {
        ProfileScreen(
            user = sampleUserStudentCr,
            savedFiles = emptyList(),
            onUpdateDisplayName = {},
            onClearPreviewCache = {},
            onSignOutClick = {},
        )
    }
}

@Preview(name = "Profile Identity Teacher - Dark", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun ProfileIdentityTeacherDarkPreview() {
    NoteKoiTheme(darkTheme = true) {
        ProfileScreen(
            user = sampleUserTeacher,
            savedFiles = emptyList(),
            onUpdateDisplayName = {},
            onClearPreviewCache = {},
            onSignOutClick = {},
        )
    }
}
