package com.astrolocal.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.common.SectionCard
import com.astrolocal.app.ui.common.StatusPill
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.llm.ModelSpec

/**
 * On-device AI settings.
 *
 * The honest framing lives here: with no model installed the app writes readings from
 * templates, which is deterministic and instant but obviously mechanical. Installing a model
 * is what makes the writing genuinely generated — and the screen says so rather than letting
 * users assume there is an AI when there is not.
 */
@Composable
fun ModelScreen(viewModel: ModelViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(state.candidates.first()) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.import(it, selected) } }

    Column(
        Modifier
            .fillMaxSize()
            .background(AstroColors.Base)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "AI model",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        SectionCard(
            title = "Status",
            accent = if (state.installed) AstroColors.Benefic else AstroColors.Amber,
            trailing = {
                StatusPill(
                    if (state.installed) "MODEL ACTIVE" else "TEMPLATES",
                    if (state.installed) AstroColors.Benefic else AstroColors.Amber,
                )
            },
        ) {
            Text(
                if (state.installed) {
                    "A language model is installed. Readings and chat replies are generated " +
                        "on this device — nothing is sent to a server."
                } else {
                    "No model installed. Readings are assembled from templates: always " +
                        "accurate to your chart, but they will read mechanically and cannot " +
                        "hold a real conversation. Install a model below to change that."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = AstroColors.TextSecondary,
            )

            if (state.installed) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Installed size: %.0f MB".format(state.installedBytes / 1024.0 / 1024.0),
                    style = MaterialTheme.typography.labelMedium,
                    color = AstroColors.Muted,
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "This device has %.1f GB RAM".format(state.deviceRamBytes / 1024.0 / 1024 / 1024),
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Muted,
            )
        }

        SectionCard(title = "Choose a model", accent = AstroColors.Accent) {
            state.candidates.forEach { spec ->
                ModelRow(
                    spec = spec,
                    selected = spec.id == selected.id,
                    fits = state.deviceRamBytes >= spec.minimumRamBytes,
                    onClick = { selected = spec },
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        if (state.importing) {
            SectionCard(title = "Installing", accent = AstroColors.Gold) {
                LinearProgressIndicator(
                    progress = { state.importProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = AstroColors.Gold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "%.0f%% — copying to app storage".format(state.importProgress * 100),
                    style = MaterialTheme.typography.labelMedium,
                    color = AstroColors.TextSecondary,
                )
            }
        }

        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = !state.importing,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AstroColors.Gold,
                contentColor = Color(0xFF1A1200),
            ),
        ) {
            Text("Import a .task model file", fontWeight = FontWeight.SemiBold)
        }

        if (state.installed) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = viewModel::runTest,
                    enabled = !state.testing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AstroColors.SurfaceGlass,
                        contentColor = AstroColors.TextPrimary,
                    ),
                ) {
                    Text(if (state.testing) "Generating…" else "Test model")
                }
                TextButton(onClick = viewModel::delete) {
                    Text("Remove", color = AstroColors.Rose)
                }
            }
        }

        if (state.testOutput.isNotBlank()) {
            SectionCard(title = "Model output", accent = AstroColors.Teal) {
                Text(
                    state.testOutput,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AstroColors.TextPrimary,
                )
            }
        }

        state.error?.let {
            Text(it, color = AstroColors.Rose, style = MaterialTheme.typography.bodySmall)
        }
        state.message?.let {
            Text(it, color = AstroColors.Benefic, style = MaterialTheme.typography.bodySmall)
        }

        SectionCard(title = "How to get a model file", accent = AstroColors.Sky) {
            Text(
                "Fastest route — a ready-made Gemma build, no training needed:",
                style = MaterialTheme.typography.bodyMedium,
                color = AstroColors.TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Steps(
                listOf(
                    "Open huggingface.co/litert-community/Gemma3-1B-IT and accept the licence",
                    "Download the .task file (about 550 MB)",
                    "Copy it to this phone, then tap Import above",
                ),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Or fine-tune your own on the app's own prompt format using " +
                    "ml/nakshatra_finetune_kaggle.ipynb, then import the .task it produces.",
                style = MaterialTheme.typography.bodySmall,
                color = AstroColors.Muted,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Steps(steps: List<String>) {
    steps.forEachIndexed { index, step ->
        Row(Modifier.padding(vertical = 4.dp)) {
            Text(
                "${index + 1}.",
                Modifier.width(22.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AstroColors.Gold,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                step,
                style = MaterialTheme.typography.bodySmall,
                color = AstroColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun ModelRow(
    spec: ModelSpec,
    selected: Boolean,
    fits: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) AstroColors.Gold.copy(alpha = 0.10f) else AstroColors.Surface,
            )
            .border(
                1.dp,
                if (selected) AstroColors.Gold.copy(alpha = 0.5f) else AstroColors.Hairline,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                spec.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (selected) AstroColors.Gold else AstroColors.TextPrimary,
            )
            Text(
                "%.0f MB · needs %.0f GB RAM".format(
                    spec.sizeBytes / 1024.0 / 1024,
                    spec.minimumRamBytes / 1024.0 / 1024 / 1024,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Muted,
            )
        }
        // Warning up front beats an out-of-memory crash after a 3 GB download.
        if (!fits) StatusPill("TOO BIG", AstroColors.Rose)
    }
}
