package com.mydrop.vpn.ui.screens.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mydrop.vpn.core.model.AppDesign
import com.mydrop.vpn.core.model.LatencyResult
import com.mydrop.vpn.core.model.ProxyNode
import com.mydrop.vpn.core.model.ProxySettings
import com.mydrop.vpn.core.model.Subscription
import com.mydrop.vpn.core.model.ThemeMode
import com.mydrop.vpn.core.model.TrafficStats
import com.mydrop.vpn.core.model.VpnState
import com.mydrop.vpn.shared.R
import com.mydrop.vpn.ui.MainUiState
import com.mydrop.vpn.ui.screens.home.GitHomeScreen
import com.mydrop.vpn.ui.screens.home.HomeScreen
import com.mydrop.vpn.ui.theme.PaletteScheme
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The frame follows the swipe, independently of the automatic Git theme preview. */
@Composable
fun DesignPickerScreen(
    onChoose: (AppDesign, ThemeMode) -> Unit,
    initialDesign: AppDesign,
    initialMode: ThemeMode,
    modifier: Modifier = Modifier,
) {
    val designs = AppDesign.entries
    val pager = rememberPagerState(initialPage = initialDesign.ordinal) { designs.size }
    val current = designs[pager.currentPage]
    val gitFraction = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
    val avaca = PaletteScheme.Avaca
    val git = PaletteScheme.Git
    val background = lerp(avaca.graphite, git.graphite, gitFraction)
    val accent = lerp(avaca.sand, git.sand, gitFraction)
    val foreground = lerp(avaca.text, git.text, gitFraction)
    var mode by remember { mutableStateOf(initialMode) }
    val layer = rememberGraphicsLayer()
    val reveal = remember { Animatable(1f) }
    var previous by remember { mutableStateOf<ImageBitmap?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(current, pager.isScrollInProgress, lifecycle) {
        previous = null
        if (current != AppDesign.Git || pager.isScrollInProgress) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                while (true) {
                    delay(2_000)
                    // Keep the outgoing frame only for the duration of the circular reveal.
                    val frame = layer.toImageBitmap()
                    reveal.snapTo(0f)
                    previous = frame
                    mode = if (mode == ThemeMode.Light) ThemeMode.Dark else ThemeMode.Light
                    launch {
                        reveal.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
                        previous = null
                    }
                }
            } finally {
                previous = null
            }
        }
    }
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0]
    val sample = remember(locale) { sampleState(locale) }
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp

    val transition = Modifier.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
        previous?.let { frame ->
            val origin = Offset(size.width / 2f, size.height * 0.32f)
            val radius = (Offset(size.width, size.height) - origin).getDistance() * reveal.value
            val circle = Path().apply { addOval(Rect(origin, radius)) }
            clipPath(circle, ClipOp.Difference) { drawImage(frame) }
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(background)
            // Over the app, not beside it: taps stop here instead of reaching the screen below.
            .pointerInput(Unit) { detectTapGestures { } }
            .windowInsetsPadding(WindowInsets.systemBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.design_picker_title),
            style = MaterialTheme.typography.headlineSmall,
            color = foreground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.design_picker_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = lerp(avaca.textMuted, git.textMuted, gitFraction),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val scale = minOf(maxHeight / screenHeight, maxWidth * 0.8f / screenWidth)
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DesignPreview(designs[page], sample, screenWidth, screenHeight, scale, mode, transition)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            designs.forEachIndexed { index, _ ->
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (index == pager.currentPage) accent else lerp(avaca.well, git.well, gitFraction)),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // Keep the footer height constant and fade the name with the swipe.
        Text(
            stringResource(current.labelRes),
            style = MaterialTheme.typography.titleMedium,
            color = foreground,
            modifier = Modifier.graphicsLayer {
                alpha = (1f - 2f * abs(pager.currentPageOffsetFraction)).coerceIn(0f, 1f)
            },
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onChoose(current, if (current == AppDesign.Git) mode else initialMode) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = background,
            ),
        ) {
            Text(
                stringResource(R.string.design_picker_choose, stringResource(current.labelRes)),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** The design's own main screen at full size, scaled down into a phone-shaped frame. */
@Composable
private fun DesignPreview(
    design: AppDesign,
    sample: MainUiState,
    width: Dp,
    height: Dp,
    scale: Float,
    mode: ThemeMode,
    transition: Modifier,
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .size(width * scale, height * scale)
            .clip(shape)
            .border(1.dp, if (design == AppDesign.Avaca) PaletteScheme.Avaca.outline else PaletteScheme.Git.outline, shape)
            .then(if (design == AppDesign.Git) transition else Modifier),
    ) {
        Box(
            Modifier
                .requiredSize(width, height)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            when (design) {
                AppDesign.Avaca -> HomeScreen(
                    state = sample,
                    onToggleConnection = {},
                    onSelect = {},
                    onPing = {},
                    onPingGroup = {},
                    onRefreshAll = {},
                    onRefreshSubscription = {},
                    onRemoveSubscription = {},
                    onRemoveNode = {},
                    onSetTlsInsecure = { _, _ -> },
                    onToggleGroup = {},
                    onAdd = {},
                    onOpenSettings = {},
                )
                AppDesign.Git -> GitHomeScreen(
                    light = mode == ThemeMode.Light,
                    state = sample,
                    onToggleConnection = {},
                    onSelect = {},
                    onPing = {},
                    onPingGroup = {},
                    onRefreshAll = {},
                    onRefreshSubscription = {},
                    onRemoveSubscription = {},
                    onRemoveNode = {},
                    onSetTlsInsecure = { _, _ -> },
                    onToggleGroup = {},
                    onSort = {},
                    onAdd = {},
                    onOpenSettings = {},
                )
            }
        }
        // A picture of the screen, not the screen: taps end here, swipes go on to the pager.
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
    }
}

/** A connected sample subscription of four servers, named in the interface's language. */
private fun sampleState(locale: Locale): MainUiState {
    fun country(code: String) = runCatching {
        Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
    }.getOrDefault(code)
    fun flag(code: String) = code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

    val latencies = listOf("NL" to 42, "DE" to 57, "FI" to 64, "PL" to 49)
    val nodes = latencies.map { (code, _) ->
        ProxyNode(
            id = "sample-$code",
            name = "${flag(code)} ${country(code)}",
            server = "example.com",
            port = 443,
            settings = ProxySettings.Vless(uuid = "00000000-0000-0000-0000-000000000000"),
            subscriptionId = SAMPLE_ID,
        )
    }
    return MainUiState(
        nodes = nodes,
        subscriptions = listOf(
            Subscription(id = SAMPLE_ID, name = "Avaca", url = "https://example.com/sub", nodeIds = nodes.map { it.id }),
        ),
        selectedNode = nodes.first(),
        latencies = latencies.associate { (code, ms) -> "sample-$code" to LatencyResult("sample-$code", ms, 0L) },
        vpnState = VpnState.Connected(nodes.first().id, android.os.SystemClock.elapsedRealtime()),
        traffic = TrafficStats(downloadBytesPerSecond = 2_621_440, uploadBytesPerSecond = 196_608),
        tunnelIsSimulated = false,
    )
}

private const val SAMPLE_ID = "sample"
