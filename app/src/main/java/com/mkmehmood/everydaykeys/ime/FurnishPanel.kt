package com.mkmehmood.everydaykeys.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mkmehmood.everydaykeys.R
import com.mkmehmood.everydaykeys.data.DeepSeekFurnisher
import com.mkmehmood.everydaykeys.data.FurnishMode
import com.mkmehmood.everydaykeys.design.DsTile
import com.mkmehmood.everydaykeys.design.ExpressiveMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FurnishPanel(svc: EveryDayKeysService, c: KbColors) {
    val mode = svc.furnishMode
    val presets = remember(mode) { DeepSeekFurnisher.presetsFor(mode) }
    val selectedPreset = DeepSeekFurnisher.presetById(mode, svc.furnishPresetId)
    val hasKey = DeepSeekFurnisher.hasConfiguredKey(svc.prefs.str("deepseekApiKey"))
    val modelTag = if (svc.prefs.str("deepseekModel") == "deepseek-reasoner") "R1" else "V3"

    Column(
        Modifier.fillMaxWidth().height(panelHeight(svc)).padding(2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PanelHeader(c, "DeepSeek Furnish", "Back to keyboard", { svc.closePanel() }) {
            Surface(
                shape = CircleShape,
                color = c.accentContainer,
                contentColor = c.onAccentContainer,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Text(
                    modelTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            IconTap(R.drawable.ic_reset, "Grab text from editor", c, c.sub) {
                svc.feedback(isToolOrSuggestion = true)
                svc.captureFurnishSource()
            }
            IconTap(R.drawable.ic_settings, "DeepSeek settings", c, c.sub) {
                svc.feedback(isToolOrSuggestion = true)
                svc.openSettings("furnish")
            }
        }

        // Mode switcher: AI Prompt vs Text Polish
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(38.dp)) {
            listOf(FurnishMode.PROMPT, FurnishMode.TEXT).forEachIndexed { idx, m ->
                val active = mode == m
                SegmentedButton(
                    selected = active,
                    onClick = {
                        svc.feedback(isToolOrSuggestion = true)
                        svc.selectFurnishMode(m)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = c.accentContainer,
                        activeContentColor = c.onAccentContainer,
                        activeBorderColor = c.accent,
                        inactiveContainerColor = c.key,
                        inactiveContentColor = c.text,
                        inactiveBorderColor = c.outlineVariant
                    ),
                    modifier = Modifier.testTag("furnish_mode_${m.id}")
                ) {
                    Text(m.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }

        // Presets row
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(presets, key = { it.id }) { preset ->
                PanelChip(
                    c = c,
                    text = preset.label,
                    selected = preset.id == selectedPreset.id,
                    desc = "Furnish style: ${preset.label}"
                ) {
                    svc.feedback(isToolOrSuggestion = true)
                    svc.furnishPresetId = preset.id
                    if (svc.furnishRaw.isNotBlank() && hasKey && !svc.furnishLoading) {
                        svc.runFurnish()
                    }
                }
            }
        }

        // Main workspace card
        PanelGroup(c, Modifier.weight(1f)) {
            Box(Modifier.fillMaxSize().padding(10.dp)) {
                AnimatedContent(
                    targetState = Triple(svc.furnishLoading, svc.furnishResult, svc.furnishError),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "furnishWorkspace"
                ) { (loading, result, error) ->
                    when {
                        !hasKey -> Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DsTile(c.palette(), R.drawable.ic_sparkle, 40.dp, filled = true)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Connect DeepSeek AI",
                                color = c.text,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Add your DeepSeek API key in Settings to polish text and craft structured AI prompts.",
                                color = c.sub,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                            )
                            PanelButton(svc, c, "Add API key", R.drawable.ic_settings, true) {
                                svc.openSettings("furnish")
                            }
                        }

                        loading -> Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Furnishing with DeepSeek $modelTag…",
                                color = c.text,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(0.75f).clip(CircleShape),
                                color = c.accent,
                                trackColor = c.accentContainer
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${mode.label} · ${selectedPreset.label}",
                                color = c.sub,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        error != null -> Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PanelTile(c, R.drawable.ic_info, 36.dp, filled = true)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                error,
                                color = c.text,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PanelButton(svc, c, "Grab text", R.drawable.ic_reset, false) {
                                    svc.captureFurnishSource()
                                }
                                if (svc.furnishRaw.isNotBlank()) {
                                    PanelButton(svc, c, "Retry", R.drawable.ic_sparkle, true) {
                                        svc.runFurnish()
                                    }
                                }
                            }
                        }

                        result != null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (c.key == c.panel) c.bg else c.key)
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Text(result, color = c.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconTap(R.drawable.ic_reset, "Regenerate", c, c.sub, Modifier.size(40.dp)) {
                                    svc.feedback(isToolOrSuggestion = true)
                                    svc.runFurnish()
                                }
                                IconTap(R.drawable.ic_copy, "Copy furnished output", c, c.sub, Modifier.size(40.dp)) {
                                    svc.feedback(isToolOrSuggestion = true)
                                    svc.copyFurnishResult()
                                }
                                Spacer(Modifier.weight(1f))
                                PanelButton(svc, c, "Insert", null, false) {
                                    svc.applyFurnishResult(replaceSource = false)
                                }
                                PanelButton(svc, c, "Replace", R.drawable.ic_check, true) {
                                    svc.applyFurnishResult(replaceSource = true)
                                }
                            }
                        }

                        else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (c.key == c.panel) c.bg else c.key)
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                                contentAlignment = if (svc.furnishRaw.isBlank()) Alignment.Center else Alignment.TopStart
                            ) {
                                if (svc.furnishRaw.isBlank()) {
                                    Text(
                                        if (mode == FurnishMode.PROMPT)
                                            "Type or select a rough idea in your app, then tap Furnish to turn it into a clear AI prompt."
                                        else
                                            "Type or select text in your app, then tap Furnish to polish grammar, clarity, or tone.",
                                        color = c.sub,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "Source (${svc.furnishRaw.length} chars)",
                                            color = c.accent,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Text(
                                            svc.furnishRaw,
                                            color = c.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        svc.feedback(isToolOrSuggestion = true)
                                        svc.captureFurnishSource()
                                    },
                                    shape = CircleShape,
                                    color = c.tile,
                                    contentColor = c.onTile,
                                    modifier = Modifier.height(40.dp).semantics { contentDescription = "Grab text from editor" }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(painterResource(R.drawable.ic_reset), null, modifier = Modifier.size(16.dp))
                                        Text("Grab", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                Button(
                                    onClick = {
                                        svc.feedback(isToolOrSuggestion = true)
                                        svc.runFurnish()
                                    },
                                    modifier = Modifier.weight(1f).height(40.dp).testTag("furnish_run_button"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent)
                                ) {
                                    Icon(painterResource(R.drawable.ic_sparkle), null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (mode == FurnishMode.PROMPT) "Furnish Prompt (${selectedPreset.label})"
                                        else "Furnish Text (${selectedPreset.label})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
