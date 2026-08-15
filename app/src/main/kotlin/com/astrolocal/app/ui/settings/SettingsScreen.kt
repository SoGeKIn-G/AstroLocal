package com.astrolocal.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.common.SectionCard
import com.astrolocal.app.ui.common.StatusPill
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.data.Profile
import java.time.format.DateTimeFormatter

/**
 * Settings: profiles, account, and the AI model.
 *
 * Editing birth details had no entry point once a profile existed, which made a mistyped
 * birth time permanent. This screen is that missing route — and it also collects the account
 * and model controls that were otherwise scattered.
 */
@Composable
fun SettingsScreen(
    onEditProfile: (Long) -> Unit,
    onAddProfile: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenModel: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Profile?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(AstroColors.Base)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        SectionCard(
            title = "Birth profiles",
            accent = AstroColors.Gold,
            trailing = {
                TextButton(onClick = onAddProfile) {
                    Text("Add", color = AstroColors.Gold)
                }
            },
        ) {
            if (state.profiles.isEmpty()) {
                Text(
                    "No profiles yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AstroColors.TextSecondary,
                )
            }

            state.profiles.forEachIndexed { index, profile ->
                ProfileRow(
                    profile = profile,
                    onEdit = { onEditProfile(profile.id) },
                    onMakePrimary = { viewModel.setPrimary(profile.id) },
                    onDelete = { confirmDelete = profile },
                )
                if (index < state.profiles.lastIndex) {
                    HorizontalDivider(color = AstroColors.Hairline)
                }
            }
        }

        SectionCard(
            title = "Account",
            accent = AstroColors.Accent,
            trailing = { StatusPill(state.backendLabel, AstroColors.Accent) },
        ) {
            Text(
                state.accountEmail ?: "Not signed in",
                style = MaterialTheme.typography.bodyMedium,
                color = AstroColors.TextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                state.backendExplanation,
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Muted,
            )
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { confirmSignOut = true }) {
                Text("Sign out", color = AstroColors.Rose)
            }
        }

        SectionCard(
            title = "AI model",
            accent = if (state.modelInstalled) AstroColors.Benefic else AstroColors.Amber,
            trailing = {
                StatusPill(
                    if (state.modelInstalled) "ACTIVE" else "TEMPLATES",
                    if (state.modelInstalled) AstroColors.Benefic else AstroColors.Amber,
                )
            },
        ) {
            Text(
                if (state.modelInstalled) {
                    "Readings are written by a language model running on this device."
                } else {
                    "Readings are assembled from templates. Accurate, but mechanical. " +
                        "Install a model to get natural writing and real conversation."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = AstroColors.TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onOpenModel) {
                Text("Manage model", color = AstroColors.Gold)
            }
        }

        Spacer(Modifier.height(28.dp))
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = {
                Text(
                    "Your charts and profiles stay on this device. You can sign back in " +
                        "any time.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    viewModel.signOut(onSignedOut)
                }) { Text("Sign out", color = AstroColors.Rose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
            },
            containerColor = AstroColors.SurfaceElevated,
        )
    }

    confirmDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete ${profile.name}?") },
            text = { Text("This removes the profile and its saved readings.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(profile.id)
                    confirmDelete = null
                }) { Text("Delete", color = AstroColors.Rose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            },
            containerColor = AstroColors.SurfaceElevated,
        )
    }
}

@Composable
private fun ProfileRow(
    profile: Profile,
    onEdit: () -> Unit,
    onMakePrimary: () -> Unit,
    onDelete: () -> Unit,
) {
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm")

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onEdit)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(AstroColors.Gold.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                profile.name.take(1).uppercase(),
                color = AstroColors.Gold,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (profile.isPrimary) {
                    Spacer(Modifier.width(8.dp))
                    StatusPill("PRIMARY", AstroColors.Teal)
                }
            }
            Text(
                buildString {
                    append(profile.birthData.localDateTime.format(formatter))
                    if (profile.birthData.timeIsApproximate) append(" (time unknown)")
                },
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.TextSecondary,
            )
            profile.birthData.placeName?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = AstroColors.Muted)
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                "Edit",
                Modifier.clickable(onClick = onEdit).padding(6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = AstroColors.Accent,
            )
            if (!profile.isPrimary) {
                Text(
                    "Set primary",
                    Modifier.clickable(onClick = onMakePrimary).padding(6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AstroColors.Muted,
                )
            }
            Text(
                "Delete",
                Modifier.clickable(onClick = onDelete).padding(6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Rose.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
        }
    }
}
