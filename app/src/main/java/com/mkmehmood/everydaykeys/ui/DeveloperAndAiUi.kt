package com.mkmehmood.everydaykeys.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mkmehmood.everydaykeys.R
import com.mkmehmood.everydaykeys.data.DeepSeekFurnisher
import com.mkmehmood.everydaykeys.data.FurnishMode
import com.mkmehmood.everydaykeys.data.Prefs
import com.mkmehmood.everydaykeys.design.Dim
import com.mkmehmood.everydaykeys.design.ExpressiveMotion
import com.mkmehmood.everydaykeys.design.MonoFontFamily
import kotlinx.coroutines.launch

/** Expressive Material 3 developer profile card shown at the top of About & Developer. */
@Composable
internal fun DeveloperProfileCard(
    prefs: Prefs,
    set: (String, String) -> Unit,
    ctx: Context
) {
    val cs = MaterialTheme.colorScheme
    val name = prefs.str("devName").ifBlank { "Mahmood Khan" }
    val handle = prefs.str("devHandle").ifBlank { "@mkmehmood" }
    val role = prefs.str("devRole").ifBlank { "Creator & Android Developer" }
    val bio = prefs.str("devBio").ifBlank {
        "Designing and building Everyday Keys — a privacy-first Material 3 keyboard with unlimited clipboard, multilingual layouts, and DeepSeek AI text & prompt furnishing."
    }
    val email = prefs.str("devEmail").ifBlank { "3Mahmoodkhan@gmail.com" }
    val github = prefs.str("devGithub").ifBlank { "https://github.com/mkmehmood" }
    val initials = remember(name) {
        name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "MK" }
    }
    val badgeShape = remember { Dim.scallop(lobes = 10, depth = 0.08f) }
    var editing by remember { mutableStateOf(false) }

    Surface(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).testTag("developer_profile_card"),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.24f))
    ) {
        Box(
            Modifier.fillMaxWidth().drawBehind {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(cs.primaryContainer, cs.secondaryContainer.copy(alpha = 0.85f)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                drawCircle(
                    color = cs.tertiary.copy(alpha = 0.10f),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.90f, size.height * 0.14f)
                )
            }
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            Modifier.fillMaxSize(),
                            shape = badgeShape,
                            color = cs.primary,
                            tonalElevation = 3.dp
                        ) {}
                        Text(
                            initials,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = cs.onPrimary
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = cs.surface.copy(alpha = 0.72f), contentColor = cs.primary) {
                                Text(
                                    handle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                role,
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onPrimaryContainer.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { editing = true },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_developer_profile_button")
                    ) {
                        Surface(Modifier.size(36.dp), shape = CircleShape, color = cs.surface.copy(alpha = 0.7f)) {
                            Box(contentAlignment = Alignment.Center) {
                                Ic(R.drawable.ic_edit, "Edit developer profile", cs.onSurface, 18.dp)
                            }
                        }
                    }
                }

                Text(
                    bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onPrimaryContainer.copy(alpha = 0.92f)
                )

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Kotlin", "Jetpack Compose", "Material 3 Expressive", "DeepSeek AI").forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = cs.surface.copy(alpha = 0.58f),
                            contentColor = cs.onSurface
                        ) {
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                            }.onFailure { Snack.post("Email: $email") }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                    ) {
                        Ic(R.drawable.ic_chat, null, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Email", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(github)))
                            }.onFailure { Snack.post(github) }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.surface.copy(alpha = 0.85f),
                            contentColor = cs.onSurface
                        )
                    ) {
                        Ic(R.drawable.ic_code, null, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("GitHub", maxLines = 1)
                    }
                }
            }
        }
    }

    if (editing) {
        var n by remember(name) { mutableStateOf(name) }
        var h by remember(handle) { mutableStateOf(handle) }
        var r by remember(role) { mutableStateOf(role) }
        var b by remember(bio) { mutableStateOf(bio) }
        var e by remember(email) { mutableStateOf(email) }
        var g by remember(github) { mutableStateOf(github) }
        AlertDialog(
            onDismissRequest = { editing = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Edit Developer Profile") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(n, { n = it }, label = { Text("Full name") }, singleLine = true, shape = Dim.Field)
                    OutlinedTextField(h, { h = it }, label = { Text("Handle") }, singleLine = true, shape = Dim.Field)
                    OutlinedTextField(r, { r = it }, label = { Text("Role / Title") }, singleLine = true, shape = Dim.Field)
                    OutlinedTextField(b, { b = it }, label = { Text("About you") }, minLines = 3, shape = Dim.Field)
                    OutlinedTextField(e, { e = it }, label = { Text("Contact email") }, singleLine = true, shape = Dim.Field)
                    OutlinedTextField(g, { g = it }, label = { Text("GitHub / Portfolio URL") }, singleLine = true, shape = Dim.Field)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (n.isNotBlank()) set("devName", n.trim())
                    if (h.isNotBlank()) set("devHandle", h.trim())
                    if (r.isNotBlank()) set("devRole", r.trim())
                    if (b.isNotBlank()) set("devBio", b.trim())
                    if (e.isNotBlank()) set("devEmail", e.trim())
                    if (g.isNotBlank()) set("devGithub", g.trim())
                    editing = false
                    Snack.post("Developer profile saved")
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
        )
    }
}

/** Interactive tactile tester inside Keys and feedback so haptic & sound changes can be felt immediately. */
@Composable
internal fun HapticTestCard(prefs: Prefs, ctx: Context) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val vibOn = prefs.bool("vibrate")
    val toolsVibOn = prefs.bool("vibrateTools")
    val vibMode = prefs.str("vibMode")
    val vibMs = prefs.int("vibMs").coerceIn(5, 50)
    val soundOn = prefs.bool("sound")
    val soundVol = prefs.int("soundVol")

    fun triggerPreview(isTool: Boolean) {
        if (vibOn && (!isTool || toolsVibOn)) {
            triggerPreviewHaptic(ctx, view, vibMode, vibMs)
        }
        if (soundOn) {
            runCatching {
                ctx.getSystemService(AudioManager::class.java)
                    ?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, soundVol / 100f)
            }
        }
    }

    Card(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).testTag("haptic_test_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(R.drawable.ic_vibration, 38.dp, filled = vibOn)
                    Column {
                        Text("Tactile feedback check", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                        Text(
                            if (!vibOn) "Haptic vibration is currently disabled"
                            else if (vibMode == "system") "Active · Crisp system haptic tick"
                            else "Active · Custom ${vibMs} ms impulse",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (vibOn) cs.primaryContainer else cs.surfaceContainerHighest,
                    contentColor = if (vibOn) cs.onPrimaryContainer else cs.onSurfaceVariant
                ) {
                    Text(
                        if (vibOn) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HapticPadButton("Test key press", Modifier.weight(1f), primary = true) { triggerPreview(isTool = false) }
                HapticPadButton("Test toolbar tap", Modifier.weight(1f), primary = false) { triggerPreview(isTool = true) }
            }
        }
    }
}

@Composable
private fun HapticPadButton(label: String, modifier: Modifier, primary: Boolean, onTrigger: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var held by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (held) 0.94f else 1f,
        animationSpec = ExpressiveMotion.spatialFast(),
        label = "hapticTestScale"
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (primary) cs.primaryContainer else cs.secondaryContainer,
        contentColor = if (primary) cs.onPrimaryContainer else cs.onSecondaryContainer,
        border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
            .height(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    held = true
                    onTrigger()
                    waitForUpOrCancellation()
                    held = false
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun triggerPreviewHaptic(ctx: Context, view: View, mode: String, ms: Int) {
    val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        ctx.getSystemService(Vibrator::class.java)
    }
    if (mode == "system") {
        val ok = view.performHapticFeedback(
            HapticFeedbackConstants.KEYBOARD_TAP,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        )
        if (!ok && vib != null && vib.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                vib.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    } else if (vib != null && vib.hasVibrator()) {
        vib.vibrate(VibrationEffect.createOneShot(ms.toLong().coerceIn(5L, 50L), VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

/** Interactive DeepSeek AI Text & Prompt Furnishing playground inside Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeepSeekPlaygroundCard(prefs: Prefs, ctx: Context) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(if (prefs.str("deepseekDefaultMode") == "text") FurnishMode.TEXT else FurnishMode.PROMPT) }
    val presets = remember(mode) { DeepSeekFurnisher.presetsFor(mode) }
    var presetId by remember(mode) { mutableStateOf(presets.first().id) }
    var draft by remember {
        mutableStateOf("write a kotlin script to backup android notes cleanly")
    }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val hasKey = DeepSeekFurnisher.hasConfiguredKey(prefs.str("deepseekApiKey"))

    Card(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).testTag("deepseek_playground_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(R.drawable.ic_sparkle, 38.dp, filled = hasKey)
                    Column {
                        Text("Text & Prompt Playground", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                        Text(
                            if (hasKey) "DeepSeek ready · Test prompt or text furnishing"
                            else "Add your DeepSeek API key below to enable",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(FurnishMode.PROMPT, FurnishMode.TEXT).forEachIndexed { idx, m ->
                    SegmentedButton(
                        selected = mode == m,
                        onClick = { mode = m; result = null; error = null },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                    ) {
                        Text(m.label, maxLines = 1)
                    }
                }
            }

            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = preset.id == presetId,
                        onClick = { presetId = preset.id },
                        label = { Text(preset.label, maxLines = 1) },
                        shape = Dim.Chip
                    )
                }
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().testTag("deepseek_playground_input"),
                shape = Dim.Field,
                minLines = 2,
                maxLines = 4,
                label = { Text(if (mode == FurnishMode.PROMPT) "Rough AI prompt or idea" else "Draft text to polish") }
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        loading = true
                        error = null
                        result = null
                        scope.launch {
                            try {
                                result = DeepSeekFurnisher.furnish(
                                    text = draft,
                                    preset = DeepSeekFurnisher.presetById(mode, presetId),
                                    apiKey = prefs.str("deepseekApiKey"),
                                    model = prefs.str("deepseekModel"),
                                    customPromptGuidance = prefs.str("deepseekPromptTemplate"),
                                    customTextGuidance = prefs.str("deepseekTextPrompt")
                                )
                            } catch (e: DeepSeekFurnisher.Failure) {
                                error = e.message
                            } catch (e: Exception) {
                                error = "DeepSeek error: ${e.javaClass.simpleName}"
                            } finally {
                                loading = false
                            }
                        }
                    },
                    enabled = !loading && draft.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("deepseek_playground_run"),
                    shape = CircleShape
                ) {
                    Ic(R.drawable.ic_sparkle, null, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(if (loading) "Furnishing…" else "Furnish with DeepSeek", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (result != null) {
                    FilledTonalIconButton(
                        onClick = {
                            runCatching {
                                ctx.getSystemService(ClipboardManager::class.java)
                                    ?.setPrimaryClip(ClipData.newPlainText("Furnished output", result))
                                Snack.post("Copied furnished output")
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) { Ic(R.drawable.ic_copy, "Copy result", size = 20.dp) }
                }
            }

            AnimatedVisibility(visible = loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            }
            error?.let { err ->
                Surface(shape = Dim.Field, color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(err, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
            result?.let { out ->
                Surface(
                    shape = Dim.Field,
                    color = cs.surfaceContainerLowest,
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(out, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, modifier = Modifier.padding(12.dp))
                }
            }
        }
    }
}
