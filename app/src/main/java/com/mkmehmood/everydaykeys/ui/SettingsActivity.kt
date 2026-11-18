package com.mkmehmood.everydaykeys.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import android.view.inputmethod.InputMethodManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mkmehmood.everydaykeys.R
import com.mkmehmood.everydaykeys.data.*
import com.mkmehmood.everydaykeys.design.*
import com.mkmehmood.everydaykeys.ime.EveryDayKeysService
import com.mkmehmood.everydaykeys.ime.effStyle
import com.mkmehmood.everydaykeys.ime.keyShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialSection = intent?.getStringExtra("section")?.takeIf { id -> Defs.sections.any { it.id == id } }
        setContent { AppTheme { AppNav(initialSection) } }
        // make the real icon match the saved setting (it can drift after a restore or an interrupted change)
        val app = applicationContext
        MainScope().launch { Launcher.sync(app, SettingsRepo.flow(app).first().bool("hideLauncher")) }
    }

    override fun onStart() { super.onStart(); Launcher.uiVisible++ }

    override fun onStop() {
        super.onStop()
        Launcher.uiVisible = maxOf(0, Launcher.uiVisible - 1)
        // a rotation restarts this screen, so wait for the real close
        if (Launcher.uiVisible == 0 && !isChangingConfigurations) Launcher.flush(applicationContext)
    }
}

/** The Material 3 theme only, with no background: for transparent helper screens that show a dialog. */
@Composable
fun AppColors(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val p by remember { SettingsRepo.flow(ctx) }.collectAsState(initial = Prefs(emptyPreferences()))
    val dark = when (p.str("theme")) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val act = ctx as? ComponentActivity
    SideEffect {
        act?.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            act?.window?.isNavigationBarContrastEnforced = false
        }
    }
    EveryDayKeysTheme(dark = dark, dynamic = p.bool("dynamicColor"), accent = p.str("accent"), content = content)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) = AppColors {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface, content = content)
}

@Composable
fun AppNav(initialSection: String? = null) {
    val nav = rememberNavController()
    val ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val backEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backEntry?.destination?.route ?: "home"
    val canPop = currentRoute != "home"
    LaunchedEffect(initialSection) {
        if (!initialSection.isNullOrBlank()) {
            nav.navigate("s/$initialSection") { launchSingleTop = true }
        }
    }

    var backProgress by remember { mutableFloatStateOf(0f) }
    var backEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val animBackProgress by animateFloatAsState(
        targetValue = backProgress,
        animationSpec = if (backProgress == 0f) ExpressiveMotion.spatialFast() else tween(0),
        label = "predictiveBackProgress"
    )

    PredictiveBackHandler(enabled = canPop) { progressFlow ->
        try {
            progressFlow.collect { event ->
                backEdge = event.swipeEdge
                backProgress = 1f - (1f - event.progress) * (1f - event.progress)
            }
            backProgress = 0f
            nav.popBackStack()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    @Composable
    fun PhoneAndMediumNavHost(modifier: Modifier = Modifier) {
        val scale = 1f - 0.10f * animBackProgress
        val corner = (28f * animBackProgress).dp
        val dir = if (backEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
        Box(
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = dir * animBackProgress * 28.dp.toPx()
                    if (animBackProgress > 0.001f) {
                        shape = RoundedCornerShape(corner)
                        clip = true
                    }
                }
        ) {
            NavHost(
                nav, "home",
                enterTransition = {
                    slideInHorizontally(tween(300, 0, ease)) { it / 12 } +
                        fadeIn(tween(210, 90, ease)) +
                        scaleIn(tween(300, 0, ease), initialScale = 0.96f)
                },
                exitTransition = {
                    slideOutHorizontally(tween(240, 0, ease)) { -it / 18 } + fadeOut(tween(110, 0, ease))
                },
                popEnterTransition = {
                    slideInHorizontally(tween(300, 0, ease)) { -it / 12 } +
                        fadeIn(tween(210, 90, ease)) +
                        scaleIn(tween(300, 0, ease), initialScale = 0.96f)
                },
                popExitTransition = {
                    slideOutHorizontally(tween(240, 0, ease)) { it / 12 } + fadeOut(tween(110, 0, ease))
                }
            ) {
                composable("home") { HomeScreen(nav) }
                composable("s/{id}") { SectionScreen(it.arguments?.getString("id") ?: "lang", nav) }
                composable("snippets") { SnippetsScreen(nav) }
                composable("background") { BackgroundScreen(nav) }
                composable("dictionary") { DictScreen(nav) }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        when {
            maxWidth >= 840.dp -> AdaptiveSettingsWorkspace(nav, initialSection)
            maxWidth >= 600.dp -> {
                Row(Modifier.fillMaxSize()) {
                    ExpressiveNavigationRail(
                        activeId = when {
                            currentRoute == "home" -> "home"
                            currentRoute == "snippets" -> "snippets"
                            currentRoute == "background" -> "background"
                            currentRoute == "dictionary" -> "dictionary"
                            else -> backEntry?.arguments?.getString("id") ?: "home"
                        },
                        onSelect = { target ->
                            if (target == "home") {
                                nav.popBackStack("home", inclusive = false)
                            } else {
                                val dest = if (target in setOf("snippets", "background", "dictionary")) target else "s/$target"
                                nav.navigate(dest) { launchSingleTop = true }
                            }
                        }
                    )
                    PhoneAndMediumNavHost(Modifier.weight(1f))
                }
            }
            else -> PhoneAndMediumNavHost()
        }
    }
}

@Composable
private fun ExpressiveNavigationRail(activeId: String, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val railItems = remember {
        listOf(
            Triple("home", "Overview", R.drawable.ic_keyboard),
            Triple("appearance", "Theme", R.drawable.ic_sun),
            Triple("smart", "Typing", R.drawable.ic_sparkle),
            Triple("furnish", "DeepSeek", R.drawable.ic_chat),
            Triple("snippets", "Snippets", R.drawable.ic_snippet),
            Triple("about", "Developer", R.drawable.ic_info)
        )
    }
    NavigationRail(
        containerColor = cs.surfaceContainerLow,
        contentColor = cs.onSurface,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
    ) {
        Spacer(Modifier.height(12.dp))
        railItems.forEach { (id, label, icon) ->
            val selected = activeId == id
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(id) },
                icon = { Ic(icon, label, size = 22.dp) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = cs.onSecondaryContainer,
                    selectedTextColor = cs.primary,
                    indicatorColor = cs.secondaryContainer,
                    unselectedIconColor = cs.onSurfaceVariant,
                    unselectedTextColor = cs.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun AdaptiveSettingsWorkspace(nav: NavController, initialSection: String? = null) {
    val cs = MaterialTheme.colorScheme
    var selectedSectionId by remember(initialSection) { mutableStateOf(initialSection ?: "lang") }
    var detailSubRoute by remember { mutableStateOf<String?>(null) }

    var backProgress by remember { mutableFloatStateOf(0f) }
    var backEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val animBackProgress by animateFloatAsState(
        targetValue = backProgress,
        animationSpec = if (backProgress == 0f) ExpressiveMotion.spatialFast() else tween(0),
        label = "detailPredictiveBack"
    )

    PredictiveBackHandler(enabled = detailSubRoute != null) { progressFlow ->
        try {
            progressFlow.collect { event ->
                backEdge = event.swipeEdge
                backProgress = 1f - (1f - event.progress) * (1f - event.progress)
            }
            backProgress = 0f
            detailSubRoute = null
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    Row(Modifier.fillMaxSize()) {
        ExpressiveNavigationRail(
            activeId = detailSubRoute ?: selectedSectionId,
            onSelect = { id ->
                when (id) {
                    "home" -> { detailSubRoute = null; selectedSectionId = "lang" }
                    "snippets", "background", "dictionary" -> detailSubRoute = id
                    else -> { detailSubRoute = null; selectedSectionId = id }
                }
            }
        )
        Column(Modifier.weight(1f).fillMaxHeight().imePadding()) {
            Row(
                Modifier.weight(1f).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.width(340.dp).fillMaxHeight()) {
                    HomeScreen(
                        nav = nav,
                        selectedSectionId = selectedSectionId,
                        showBack = false,
                        showPreviewBar = false,
                        onSelectSection = { id -> selectedSectionId = id; detailSubRoute = null }
                    )
                }
                val paneScale = 1f - 0.08f * animBackProgress
                val paneDir = if (backEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                Surface(
                    Modifier.weight(1f).fillMaxHeight().graphicsLayer {
                        scaleX = paneScale
                        scaleY = paneScale
                        translationX = paneDir * animBackProgress * 24.dp.toPx()
                    },
                    shape = RoundedCornerShape((28f + 8f * animBackProgress).dp),
                    color = cs.surfaceContainerLowest,
                    border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.5f))
                ) {
                    AnimatedContent(
                        targetState = detailSubRoute to selectedSectionId,
                        transitionSpec = {
                            fadeIn(tween(210, 60)) togetherWith fadeOut(tween(120))
                        },
                        label = "adaptiveDetailPane"
                    ) { (sub, secId) ->
                        when (sub) {
                            "snippets" -> SnippetsScreen(nav, onBack = { detailSubRoute = null }, showPreviewBar = false)
                            "background" -> BackgroundScreen(nav, onBack = { detailSubRoute = null }, showPreviewBar = false)
                            "dictionary" -> DictScreen(nav, onBack = { detailSubRoute = null }, showPreviewBar = false)
                            else -> SectionScreen(
                                id = secId,
                                nav = nav,
                                showBack = false,
                                showPreviewBar = false,
                                onNavigateSub = { detailSubRoute = it }
                            )
                        }
                    }
                }
            }
            PreviewBar()
        }
    }
}

@Composable
private fun rememberPrefs(): Prefs {
    val ctx = LocalContext.current
    val p by remember { SettingsRepo.flow(ctx) }.collectAsState(initial = Prefs(emptyPreferences()))
    return p
}

private fun imeStatus(ctx: Context): Pair<Boolean, Boolean> {
    val enabled = Launcher.imeEnabled(ctx)
    val sel = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(ctx.packageName + "/") == true
    return enabled to sel
}

/** Writes a setting. Hiding the launcher icon is refused until the keyboard is enabled, so the user can never lock themselves out. */
private fun commitSetting(ctx: Context, scope: CoroutineScope, k: String, v: String) {
    if (k == "hideLauncher" && v == "true") {
        if (!imeStatus(ctx).first) {
            Snack.post("Enable Everyday Keys in Android settings first, so you can still reach these settings.")
            return
        }
        Snack.post("The icon will be hidden when you leave this screen. Open settings again from the keyboard's gear icon or Android's keyboard settings.")
    }
    scope.launch { SettingsRepo.set(ctx, k, v) }
}

private val sectionGroups: List<Pair<String, List<String>>> = listOf(
    "Input & AI" to listOf("lang", "numpad", "smart", "furnish", "translate"),
    "Clipboard & Snippets" to listOf("clip", "snippets"),
    "Design & Feedback" to listOf("appearance", "keystyle", "keys", "toolbar"),
    "Privacy, Backup & Developer" to listOf("privacy", "backup", "about")
)

// ---------------------------------------------------------------- home

@Composable
fun HomeScreen(
    nav: NavController,
    selectedSectionId: String? = null,
    showBack: Boolean = true,
    showPreviewBar: Boolean = true,
    onSelectSection: ((String) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val owner = ctx as ComponentActivity
    val prefs = rememberPrefs()
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    val status = remember(tick) { imeStatus(ctx) }
    val cs = MaterialTheme.colorScheme
    val sectionsById = remember { Defs.sections.associateBy { it.id } }

    SettingsScaffold("Everyday Keys", onBack = { owner.finish() }, showBack = showBack, showPreviewBar = showPreviewBar) {
        SearchBox(q, { q = it }, "Search settings")
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (q.isBlank()) {
                item { StatusCard(ctx, status.first, status.second, prefs) }
                sectionGroups.forEach { (groupTitle, ids) ->
                    val itemsInGroup = ids.mapNotNull { sectionsById[it] }
                    if (itemsInGroup.isNotEmpty()) {
                        item(key = "group_$groupTitle") {
                            Column {
                                SectionHeader(groupTitle)
                                SegmentedColumn {
                                    itemsInGroup.forEachIndexed { i, s ->
                                        val isSel = selectedSectionId == s.id
                                        SegmentedItemCard(i, itemsInGroup.size, selected = isSel) {
                                            ListRow(
                                                s.title,
                                                Modifier.clickable {
                                                    if (onSelectSection != null) onSelectSection(s.id) else nav.navigate("s/${s.id}")
                                                }.testTag("section_row_${s.id}"),
                                                sub = s.desc,
                                                leading = { Tile(s.icon, filled = isSel) },
                                                trailing = {
                                                    if (onSelectSection == null || isSel) {
                                                        Ic(R.drawable.ic_right, null, if (isSel) cs.primary else cs.onSurfaceVariant)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val hits = Defs.sections.flatMap { s ->
                    s.items.filter { it !is Action && (it.title.contains(q, true) || s.title.contains(q, true)) }.map { s to it }
                }
                item {
                    if (hits.isEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Tile(R.drawable.ic_search, 56.dp)
                            Spacer(Modifier.height(16.dp))
                            Text("No settings match \"$q\"", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Try searching for theme, clipboard, autocorrect, or language.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        SegmentedColumn {
                            hits.forEachIndexed { i, (s, it) ->
                                SegmentedItemCard(i, hits.size) {
                                    Column {
                                        Surface(
                                            shape = CircleShape,
                                            color = cs.primaryContainer,
                                            contentColor = cs.onPrimaryContainer,
                                            modifier = Modifier.padding(start = 16.dp, top = 12.dp)
                                        ) {
                                            Text(
                                                s.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        ItemRow(it, prefs, { k, v -> commitSetting(ctx, scope, k, v) }, ctx) {}
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

/** Expressive Material 3 hero setup status card with scalloped rotating emblem, live badges, and progress bar. */
@Composable
private fun StatusCard(ctx: Context, enabled: Boolean, selected: Boolean, prefs: Prefs) {
    val ok = enabled && selected
    val cs = MaterialTheme.colorScheme
    val c1 = if (ok) cs.primaryContainer else cs.secondaryContainer
    val c2 = if (ok) cs.tertiaryContainer.copy(alpha = 0.65f) else cs.primaryContainer.copy(alpha = 0.72f)
    val fg = if (ok) cs.onPrimaryContainer else cs.onSecondaryContainer
    val emblemShape = remember { Dim.scallop(lobes = 8, depth = 0.09f) }
    val inf = rememberInfiniteTransition(label = "emblemSpin")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "emblemAngle"
    )
    val langCount = prefs.str("languages").split(",").count { it.isNotBlank() }.coerceAtLeast(1)
    val vibLabel = if (prefs.bool("vibrate")) "Haptics On" else "Haptics Off"
    val aiLabel = if (DeepSeekFurnisher.hasConfiguredKey(prefs.str("deepseekApiKey"))) "DeepSeek Ready" else "On-device"

    Surface(
        Modifier.fillMaxWidth().animateContentSize(ExpressiveMotion.spatialDefault()),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, cs.primary.copy(alpha = if (ok) 0.18f else 0.30f))
    ) {
        Box(
            Modifier.fillMaxWidth().drawBehind {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(c1, c2),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                drawCircle(
                    color = cs.primary.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.75f,
                    center = Offset(size.width * 0.92f, size.height * 0.12f)
                )
            }
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            Modifier.fillMaxSize().graphicsLayer { rotationZ = if (ok) spin else 0f },
                            shape = emblemShape,
                            color = cs.primary,
                            tonalElevation = 2.dp
                        ) {}
                        Ic(if (ok) R.drawable.ic_check else R.drawable.ic_keyboard, null, cs.onPrimary, 24.dp)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = cs.surface.copy(alpha = 0.75f),
                                contentColor = cs.primary
                            ) {
                                Text(
                                    if (ok) "Active" else if (!enabled) "Step 1 of 2" else "Step 2 of 2",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = cs.surface.copy(alpha = 0.55f),
                                contentColor = fg
                            ) {
                                Text(
                                    aiLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            if (ok) "Everyday Keys is ready" else if (!enabled) "Enable Everyday Keys" else "Switch to Everyday Keys",
                            style = MaterialTheme.typography.titleMedium,
                            color = fg
                        )
                        Text(
                            if (ok) "$langCount language${if (langCount > 1) "s" else ""} · $vibLabel" else if (!enabled) "Turn it on in Android keyboard settings" else "Choose it from your input method picker",
                            style = MaterialTheme.typography.bodyMedium,
                            color = fg.copy(alpha = 0.85f)
                        )
                    }
                    if (!ok) {
                        PrimaryButton(
                            if (!enabled) "Enable" else "Switch",
                            modifier = Modifier.testTag("setup_status_button")
                        ) {
                            if (!enabled) ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                            else ctx.getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                        }
                    }
                }
                if (!ok) {
                    DsExpressiveProgress(
                        progress = if (!enabled) 0.35f else 0.75f,
                        color = cs.primary,
                        trackColor = cs.surface.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- live preview

/** Interactive Material 3 Expressive miniature keyboard preview shown on Appearance and Key Style screens. */
@Composable
private fun LiveKeyboardPreview(prefs: Prefs) {
    val ctx = LocalContext.current
    val dark = when (prefs.str("theme")) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val cs = remember(dark, prefs.bool("dynamicColor"), prefs.str("accent")) {
        m3Scheme(ctx, dark, prefs.bool("dynamicColor"), prefs.str("accent"))
    }
    val style = effStyle(prefs)
    val shape = keyShape(prefs)
    val outline = style == "outline"
    val bg = cs.surfaceContainer
    val keyBg = if (dark) cs.surfaceContainerHighest else cs.surfaceContainerLowest
    val keyAltBg = cs.secondaryContainer
    val showHints = prefs.bool("keyHints") || prefs.str("layoutStyle") == "pro"
    var lastPressed by remember { mutableStateOf<String?>(null) }

    @Composable
    fun MiniKey(
        id: String,
        label: String? = null,
        icon: Int? = null,
        hint: String? = null,
        tone: Int = 0,
        modifier: Modifier
    ) {
        var held by remember { mutableStateOf(false) }
        val scale by animateFloatAsState(
            targetValue = if (held) 0.90f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "miniKeyBounce"
        )
        val container = when {
            outline -> Color.Transparent
            tone == 2 -> cs.primary
            tone == 1 -> keyAltBg
            else -> keyBg
        }
        val fg = when {
            outline && tone == 2 -> cs.primary
            outline -> cs.onSurface
            tone == 2 -> cs.onPrimary
            tone == 1 -> cs.onSecondaryContainer
            else -> cs.onSurface
        }
        val m = modifier.height(42.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (style == "raised") Modifier.shadow(2.dp, shape) else Modifier)
            .clip(shape)
            .background(container)
            .then(if (outline) Modifier.border(1.5.dp, if (tone == 2) cs.primary else cs.outline, shape) else Modifier)
            .pointerInput(id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    held = true
                    lastPressed = id
                    waitForUpOrCancellation()
                    held = false
                }
            }
        Box(m, contentAlignment = Alignment.Center) {
            if (icon != null) Icon(painterResource(icon), null, tint = fg, modifier = Modifier.size(18.dp))
            else if (label != null) Text(label, color = fg, style = MaterialTheme.typography.titleMedium)
            if (showHints && hint != null) {
                Text(
                    hint,
                    color = cs.primary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 5.dp, top = 2.dp)
                )
            }
            if (held && tone == 0 && label != null && label.length == 1 && prefs.bool("keyPreview")) {
                androidx.compose.ui.window.Popup(alignment = Alignment.TopCenter, offset = androidx.compose.ui.unit.IntOffset(0, -110)) {
                    Surface(
                        Modifier.size(38.dp, 44.dp),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
                        color = cs.surfaceContainerHighest,
                        contentColor = cs.onSurface,
                        tonalElevation = 6.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.28f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                        }
                    }
                }
            }
        }
    }

    Card(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (lastPressed == null) "Interactive preview" else "Interactive preview · $lastPressed",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
                Surface(shape = CircleShape, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer) {
                    Text(
                        if (prefs.bool("dynamicColor")) "Material You" else prefs.str("accent").replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            // Mini suggestion strip reflecting modern Android Expressive pill highlight
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.weight(1f).height(28.dp), shape = CircleShape, color = cs.primaryContainer.copy(alpha = 0.72f)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Everyday", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = cs.onPrimaryContainer)
                    }
                }
                Surface(Modifier.weight(1f).height(28.dp), shape = CircleShape, color = cs.surfaceContainerHigh) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Keys", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
                Surface(Modifier.weight(1f).height(28.dp), shape = CircleShape, color = cs.surfaceContainerHigh) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Ready", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Q" to "1", "W" to "2", "E" to "3", "R" to "4", "T" to "5", "Y" to "6").forEach { (k, h) ->
                    MiniKey(id = k, label = k, hint = h, modifier = Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MiniKey(id = "Shift", icon = R.drawable.ic_up, tone = 1, modifier = Modifier.weight(1.3f))
                MiniKey(id = "Emoji", icon = R.drawable.ic_emoji, tone = 1, modifier = Modifier.weight(1f))
                MiniKey(id = "Space", label = "English", modifier = Modifier.weight(3.2f))
                MiniKey(id = "Enter", icon = R.drawable.ic_enter, tone = 2, modifier = Modifier.weight(1.5f))
            }
        }
    }
}

// ---------------------------------------------------------------- rows

private val InlineSegmentedKeys = setOf(
    "theme", "keyStyle", "autocorrect", "pasteSpeed", "oneHanded", "suggestCount",
    "vibMode", "deepseekModel", "deepseekDefaultMode"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemRow(item: Item, prefs: Prefs, set: (String, String) -> Unit, ctx: Context, onAction: (Action) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val pal = settingsPalette()
    when (item) {
        is Toggle -> {
            val on = prefs.bool(item.key)
            ListRow(
                item.title,
                Modifier.toggleable(on, role = Role.Switch) { set(item.key, it.toString()) }.testTag("toggle_${item.key}"),
                sub = item.sub,
                trailing = { DsSwitch(pal, on) }
            )
        }
        is Choice -> {
            val current = prefs.str(item.key)
            when {
                item.key == "accent" -> AccentSwatchPicker(item.title, item.options, current) { set(item.key, it) }
                item.key in InlineSegmentedKeys && item.options.size <= 4 -> {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.title, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                            item.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                        }
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            item.options.forEachIndexed { idx, (value, label) ->
                                val shortLabel = label.replace("Follow system", "Auto")
                                SegmentedButton(
                                    selected = value == current,
                                    onClick = { set(item.key, value) },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = item.options.size),
                                    modifier = Modifier.testTag("seg_${item.key}_$value")
                                ) {
                                    Text(shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                else -> {
                    var open by remember { mutableStateOf(false) }
                    val cur = item.options.firstOrNull { it.first == current }?.second ?: ""
                    ListRow(
                        item.title,
                        Modifier.clickable(role = Role.DropdownList) { open = true }.testTag("choice_${item.key}"),
                        sub = cur,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Ic(R.drawable.ic_down, null, cs.onSurfaceVariant)
                            }
                        }
                    )
                    if (open) {
                        AlertDialog(
                            onDismissRequest = { open = false },
                            shape = RoundedCornerShape(28.dp),
                            title = { Text(item.title, style = MaterialTheme.typography.headlineSmall) },
                            text = {
                                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    item.options.forEach { (v, l) ->
                                        val sel = v == current
                                        Surface(
                                            shape = Dim.Field,
                                            color = if (sel) cs.secondaryContainer else Color.Transparent,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                .selectable(sel, role = Role.RadioButton) { set(item.key, v); open = false }
                                        ) {
                                            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                RadioButton(sel, null)
                                                Text(
                                                    l,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = if (sel) cs.onSecondaryContainer else cs.onSurface,
                                                    modifier = Modifier.padding(start = 8.dp, end = 12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
                        )
                    }
                }
            }
        }
        is Multi -> if (item.key == "toolbarItems" || item.key == "languages") OrderedMulti(item, prefs, set) else Column(Modifier.padding(vertical = 8.dp)) {
            Text(item.title, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleSmall)
            val cur = prefs.str(item.key).split(",").filter { it.isNotBlank() }
            item.options.forEach { (v, l) ->
                val on = v in cur
                Row(
                    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { set(item.key, (if (v in cur) cur - v else cur + v).joinToString(",")) }
                        .padding(horizontal = 8.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(on, null, Modifier.padding(horizontal = 8.dp))
                    Text(l, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        is Input -> {
            var v by remember(prefs.str(item.key)) { mutableStateOf(prefs.str(item.key)) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    v, { v = it; set(item.key, it.trim()) },
                    Modifier.fillMaxWidth().testTag("input_${item.key}"),
                    singleLine = true,
                    shape = Dim.Field,
                    label = { Text(item.title) },
                    placeholder = if (item.hint.isNotBlank()) ({ Text(item.hint) }) else null,
                    visualTransformation = if (item.secret) PasswordVisualTransformation() else VisualTransformation.None
                )
                item.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp)) }
            }
        }
        is Slide -> {
            var v by remember(prefs.int(item.key)) { mutableStateOf(prefs.int(item.key).toFloat()) }
            val unit = when {
                item.title.contains("(ms)") -> " ms"
                item.title.contains("(%)") -> "%"
                else -> ""
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(item.title, style = MaterialTheme.typography.bodyLarge)
                        item.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                    }
                    Surface(shape = CircleShape, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer) {
                        Text(
                            "${v.toInt()}$unit",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Slider(
                    v, { v = it }, valueRange = item.min.toFloat()..item.max.toFloat(),
                    onValueChangeFinished = { set(item.key, v.toInt().toString()) }
                )
            }
        }
        is Action -> {
            val desc = if (item.id == "version")
                runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
            else item.desc
            val note = item.id == "version" || item.id == "privacyNote" || item.id == "localNote" ||
                item.id == "translateNote" || item.id == "layoutNote" || item.id == "furnishNote"
            when {
                item.id == "version" -> ListRow(
                    item.title,
                    leading = { Tile(R.drawable.ic_info) },
                    trailing = {
                        Surface(shape = CircleShape, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                            Text(
                                "v$desc",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
                note -> Surface(
                    Modifier.fillMaxWidth().padding(12.dp),
                    shape = Dim.Field,
                    color = cs.surfaceContainerHigh
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Ic(R.drawable.ic_info, null, cs.primary, 20.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            if (desc.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    val isDestructive = item.id == "wipeAll"
                    ListRow(
                        item.title,
                        Modifier.clickable { onAction(item) }.testTag("action_${item.id}"),
                        sub = desc,
                        titleColor = if (isDestructive) cs.error else Color.Unspecified,
                        leading = if (isDestructive) ({
                            Surface(Modifier.size(Dim.TileSize), shape = CircleShape, color = cs.errorContainer) {
                                Box(contentAlignment = Alignment.Center) { Ic(R.drawable.ic_trash, null, cs.onErrorContainer, 22.dp) }
                            }
                        }) else null,
                        trailing = { Ic(R.drawable.ic_right, null, if (isDestructive) cs.error else cs.onSurfaceVariant) }
                    )
                }
            }
        }
    }
}

/** Visual Material 3 Expressive 3-tone accent seed swatch selector (Teal, Blue, Purple, Orange). */
@Composable
private fun AccentSwatchPicker(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (id, label) ->
                val scheme = when (id) {
                    "blue" -> if (dark) M3Schemes.BlueDark else M3Schemes.BlueLight
                    "purple" -> if (dark) M3Schemes.PurpleDark else M3Schemes.PurpleLight
                    "orange" -> if (dark) M3Schemes.OrangeDark else M3Schemes.OrangeLight
                    else -> if (dark) M3Schemes.TealDark else M3Schemes.TealLight
                }
                val isSel = id == selected
                val borderC by animateColorAsState(
                    if (isSel) cs.primary else cs.outlineVariant.copy(alpha = 0.6f),
                    animationSpec = ExpressiveMotion.effectsDefault(),
                    label = "swatchBorder"
                )
                val corner by animateDpAsState(
                    targetValue = if (isSel) 20.dp else 14.dp,
                    animationSpec = ExpressiveMotion.spatialFast(),
                    label = "swatchCorner"
                )
                Surface(
                    onClick = { onSelect(id) },
                    shape = RoundedCornerShape(corner),
                    color = if (isSel) cs.primaryContainer else cs.surfaceContainerHigh,
                    border = BorderStroke(if (isSel) 2.dp else 1.dp, borderC),
                    modifier = Modifier.weight(1f).heightIn(min = 60.dp).testTag("accent_swatch_$id")
                ) {
                    Column(
                        Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(30.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                                drawArc(scheme.primary, startAngle = 180f, sweepAngle = 180f, useCenter = true)
                                drawArc(scheme.secondaryContainer, startAngle = 0f, sweepAngle = 90f, useCenter = true)
                                drawArc(scheme.tertiaryContainer, startAngle = 90f, sweepAngle = 90f, useCenter = true)
                            }
                            if (isSel) Ic(R.drawable.ic_check, null, scheme.onPrimary, 16.dp)
                        }
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSel) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/** A list whose order matters: enabled items first with move up, move down and remove buttons, then the rest to add. */
@Composable
private fun OrderedMulti(item: Multi, prefs: Prefs, set: (String, String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val cur = prefs.str(item.key).split(",").filter { id -> id.isNotBlank() && item.options.any { it.first == id } }
    val labels = item.options.toMap()
    fun save(l: List<String>) = set(item.key, l.joinToString(","))
    Column(Modifier.padding(vertical = 10.dp)) {
        Text(item.title, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.titleSmall, color = cs.primary)
        cur.forEachIndexed { i, id ->
            val name = labels[id] ?: id
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(28.dp), shape = CircleShape, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily))
                    }
                }
                Text(name, Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.bodyLarge)
                IconButton(
                    onClick = { save(cur.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) },
                    enabled = i > 0,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Ic(R.drawable.ic_up, "Move $name up") }
                IconButton(
                    onClick = { save(cur.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) },
                    enabled = i < cur.lastIndex,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Ic(R.drawable.ic_down, "Move $name down") }
                IconButton(
                    onClick = { save(cur - id) },
                    enabled = cur.size > 1,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Ic(R.drawable.ic_close, "Remove $name") }
            }
        }
        val remaining = item.options.filter { it.first !in cur }
        if (remaining.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("Tap to add", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            remaining.forEach { (id, name) ->
                Row(
                    Modifier.fillMaxWidth().clickable { save(cur + id) }.padding(horizontal = 16.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(Modifier.size(28.dp), shape = CircleShape, color = cs.secondaryContainer) {
                        Box(contentAlignment = Alignment.Center) { Ic(R.drawable.ic_add, "Add $name", cs.onSecondaryContainer, 18.dp) }
                    }
                    Text(name, Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                }
            }
        }
    }
}

private class Confirm(val text: String, val run: () -> Unit)

@Composable
fun SectionScreen(
    id: String,
    nav: NavController,
    showBack: Boolean = true,
    showPreviewBar: Boolean = true,
    onNavigateSub: ((String) -> Unit)? = null
) {
    val s = Defs.sections.first { it.id == id }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = rememberPrefs()
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var usage by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { usage = ClipRepo(ctx).usageBytes() }
    fun toast(t: String) = Snack.post(t)

    val exportL = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { runCatching { Backup.export(ctx, uri) }.onSuccess { toast("Backup saved") }.onFailure { toast("Backup failed") } }
    }
    val importL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { runCatching { Backup.import(ctx, uri) }.onSuccess { toast("Restored") }.onFailure { toast("Restore failed") } }
    }

    fun openRoute(route: String) {
        if (onNavigateSub != null) onNavigateSub(route) else nav.navigate(route)
    }

    fun onAction(a: Action) {
        when (a.id) {
            "bgEdit" -> openRoute("background")
            "resizeKb" -> { commitSetting(ctx, scope, "resizeMode", "true"); toast("Tap the box at the bottom to open the keyboard, then drag its edges") }
            "snippets" -> openRoute("snippets")
            "dictionary" -> openRoute("dictionary")
            "clearClips" -> confirm = Confirm("Clear all unpinned clipboard history?") {
                scope.launch {
                    ClipRepo(ctx).clearUnpinned()
                    EveryDayKeysService.instance?.onClipsCleared(unpinnedOnly = true)
                    usage = ClipRepo(ctx).usageBytes()
                }
            }
            "resetDict" -> confirm = Confirm("Remove your personal words and learned word pairs?") {
                scope.launch {
                    val dao = AppDb.get(ctx).words()
                    dao.personalList().forEach { Suggest.forget(it.word) }
                    dao.clear()
                    Bigrams.clear(ctx)
                    EveryDayKeysService.instance?.refreshSuggestions()
                    toast("Dictionary reset")
                }
            }
            "wipeAll" -> confirm = Confirm("Delete clipboard, snippets, dictionary and settings? This cannot be undone.") {
                scope.launch {
                    val db = AppDb.get(ctx)
                    KbBackground.delete(ctx)
                    ClipRepo(ctx).clearAll()
                    EveryDayKeysService.instance?.onClipsCleared(unpinnedOnly = false)
                    db.snippets().clear()
                    db.words().personalList().forEach { Suggest.forget(it.word) }
                    db.words().clear()
                    Bigrams.clear(ctx)
                    ctx.store.edit { it.clear() }
                    Launcher.request(ctx, false)
                    EveryDayKeysService.instance?.refreshSuggestions()
                    toast("All data deleted")
                }
            }
            "export" -> exportL.launch("everyday-keys-backup.json")
            "import" -> importL.launch(arrayOf("application/json", "text/plain"))
            "link" -> a.url?.let { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
        }
    }

    SettingsScaffold(s.title, onBack = { nav.popBackStack() }, showBack = showBack, showPreviewBar = showPreviewBar) {
        val cs = MaterialTheme.colorScheme
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Surface(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                shape = RoundedCornerShape(22.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.45f))
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tile(s.icon, 40.dp, filled = true)
                    Text(
                        s.desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(start = 14.dp)
                    )
                }
            }
            AnimatedVisibility(visible = id == "appearance" || id == "keystyle") {
                LiveKeyboardPreview(prefs)
            }
            AnimatedVisibility(visible = id == "keys") {
                HapticTestCard(prefs, ctx)
            }
            AnimatedVisibility(visible = id == "furnish") {
                DeepSeekPlaygroundCard(prefs, ctx)
            }
            AnimatedVisibility(visible = id == "about") {
                DeveloperProfileCard(prefs, { k, v -> commitSetting(ctx, scope, k, v) }, ctx)
            }
            SegmentedColumn {
                s.items.forEachIndexed { i, item ->
                    val shown = if (item is Action && item.id == "clearClips")
                        Action(item.id, item.title, "Large items use ${Formatter.formatFileSize(ctx, usage)}. Pinned items are kept.") else item
                    SegmentedItemCard(i, s.items.size) {
                        ItemRow(shown, prefs, { k, v -> commitSetting(ctx, scope, k, v) }, ctx, ::onAction)
                    }
                }
            }
            val keys = s.items.filter { it !is Action && it !is Input }.map { it.key }
            if (keys.isNotEmpty()) SecondaryButton(
                "Reset to defaults", R.drawable.ic_undo,
                Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag("reset_section_button")
            ) { scope.launch { SettingsRepo.reset(ctx, keys) } }
            Spacer(Modifier.height(16.dp))
        }
    }
    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            shape = RoundedCornerShape(28.dp),
            icon = { Ic(R.drawable.ic_info, null, MaterialTheme.colorScheme.primary) },
            text = { Text(c.text, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { Button(onClick = { c.run(); confirm = null }) { Text("Confirm") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}

// ---------------------------------------------------------------- snippets and dictionary

@Composable
fun SnippetsScreen(
    nav: NavController,
    onBack: () -> Unit = { nav.popBackStack() },
    showPreviewBar: Boolean = true
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDb.get(ctx).snippets() }
    val list by remember { dao.observe() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Snippet?>(null) }
    val cs = MaterialTheme.colorScheme
    SettingsScaffold(
        "Text snippets", onBack = onBack, showPreviewBar = showPreviewBar,
        fab = {
            ExtendedFloatingActionButton(
                onClick = { editing = Snippet(title = "", body = "", shortcut = ";") },
                icon = { Ic(R.drawable.ic_add) },
                text = { Text("Add snippet") },
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
                modifier = Modifier.testTag("add_snippet_fab")
            )
        }
    ) {
        if (list.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Surface(Modifier.size(72.dp), shape = RoundedCornerShape(22.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer) {
                    Box(contentAlignment = Alignment.Center) { Ic(R.drawable.ic_snippet, null, cs.onPrimaryContainer, 34.dp) }
                }
                Text("No snippets yet", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Save phrases you type often, then trigger them with a shortcut such as ;addr.",
                    color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
            itemsIndexed(list, key = { _, sn -> sn.id }) { i, sn ->
                SegmentedItemCard(i, list.size) {
                    ListRow(
                        sn.title, Modifier.clickable { editing = sn },
                        sub = sn.body.take(48).replace('\n', ' '),
                        leading = if (sn.shortcut.isNotBlank()) ({
                            Surface(shape = Dim.Chip, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                                Text(
                                    sn.shortcut,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }) else ({ Tile(R.drawable.ic_snippet) }),
                        trailing = {
                            IconButton(
                                onClick = { scope.launch { dao.delete(sn) } },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Ic(R.drawable.ic_trash, "Delete snippet", cs.onSurfaceVariant) }
                        }
                    )
                }
            }
        }
    }
    editing?.let { e ->
        var title by remember(e) { mutableStateOf(e.title) }
        var sc by remember(e) { mutableStateOf(e.shortcut) }
        var body by remember(e) { mutableStateOf(e.body) }
        AlertDialog(
            onDismissRequest = { editing = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text(if (e.id == 0L) "New snippet" else "Edit snippet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, shape = Dim.Field)
                    OutlinedTextField(sc, { sc = it.filter { c -> !c.isWhitespace() } }, label = { Text("Shortcut, for example ;addr") }, singleLine = true, shape = Dim.Field)
                    OutlinedTextField(body, { body = it }, label = { Text("Text") }, minLines = 3, shape = Dim.Field)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val shortcut = if (sc.isBlank() || sc == ";") "" else if (sc.startsWith(";")) sc else ";$sc"
                    scope.launch { dao.upsert(e.copy(title = title.ifBlank { shortcut.ifBlank { "Snippet" } }, body = body, shortcut = shortcut)) }
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun DictScreen(
    nav: NavController,
    onBack: () -> Unit = { nav.popBackStack() },
    showPreviewBar: Boolean = true
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDb.get(ctx).words() }
    val list by remember { dao.observePersonal() }.collectAsState(initial = emptyList())
    var word by remember { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    SettingsScaffold("Personal dictionary", onBack = onBack, showPreviewBar = showPreviewBar) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                word, { word = it.trim() },
                Modifier.weight(1f).testTag("dict_word_input"),
                singleLine = true,
                shape = Dim.Field,
                label = { Text("New word") }
            )
            Spacer(Modifier.width(12.dp))
            PrimaryButton("Add", R.drawable.ic_add, Modifier.testTag("dict_add_button")) {
                if (word.isNotBlank()) { val w = word; scope.launch { dao.insert(Word(w.lowercase())) }; Suggest.learn(w); word = "" }
            }
        }
        Text(
            "Words here are never autocorrected and are suggested while you type. Stored only on this phone.",
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
        )
        if (list.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(Modifier.size(72.dp), shape = RoundedCornerShape(22.dp), color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                    Box(contentAlignment = Alignment.Center) { Ic(R.drawable.ic_text, null, cs.onSecondaryContainer, 34.dp) }
                }
                Text("No personal words yet", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Add names, slang, or technical terms above so Everyday Keys remembers them.",
                    color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                itemsIndexed(list, key = { _, w -> w.word }) { i, w ->
                    SegmentedItemCard(i, list.size) {
                        ListRow(
                            w.word,
                            trailing = {
                                IconButton(
                                    onClick = { scope.launch { dao.delete(w) }; Suggest.forget(w.word) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) { Ic(R.drawable.ic_trash, "Delete word", cs.onSurfaceVariant) }
                            }
                        )
                    }
                }
            }
        }
    }
}
