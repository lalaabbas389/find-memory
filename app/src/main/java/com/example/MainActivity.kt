package com.example

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.VeriLensTab
import com.example.ui.VeriLensViewModel
import com.example.ui.screens.CaptureScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.VerifyScreen
import com.example.ui.theme.EditorialCanvas
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.GlassLight
import com.example.ui.theme.GlassLightBorder
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SlateGray
import com.example.ui.theme.SubtleSurface
import com.example.ui.theme.VeriLensTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            VeriLensTheme {
                VeriLensApp()
            }
        }
    }
}

@Composable
fun VeriLensApp(
    viewModel: VeriLensViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetryState.collectAsStateWithLifecycle()
    val captureState by viewModel.captureUiState.collectAsStateWithLifecycle()
    val verifyState by viewModel.verifyUiState.collectAsStateWithLifecycle()
    val showXRayOverlay by viewModel.showXRayOverlay.collectAsStateWithLifecycle()
    val vaultRecords by viewModel.vaultRecords.collectAsStateWithLifecycle()

    // Match system status & nav bar icon contrast to full-bleed dark camera vs editorial light tabs
    val isLightEditorialTab = selectedTab != VeriLensTab.CAPTURE
    if (!view.isInEditMode) {
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isLightEditorialTab
            insetsController.isAppearanceLightNavigationBars = isLightEditorialTab
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.telemetryManager.start()
                Lifecycle.Event.ON_PAUSE -> viewModel.telemetryManager.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shareIntents.collect { intent ->
            context.startActivity(Intent.createChooser(intent, "Share Proof Certificate"))
        }
    }

    BackHandler(enabled = selectedTab != VeriLensTab.CAPTURE) {
        viewModel.selectTab(VeriLensTab.CAPTURE)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isLightEditorialTab) EditorialCanvas else androidx.compose.ui.graphics.Color.Black)
    ) {
        val isWideScreen = maxWidth >= 720.dp

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                VeriLensNavRail(
                    selectedTab = selectedTab,
                    isLightEditorial = isLightEditorialTab,
                    onSelectTab = viewModel::selectTab
                )
                VerticalDivider(
                    color = if (isLightEditorialTab) HairlineDivider else GlassDarkBorder,
                    thickness = 0.75.dp
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    VeriLensTabContent(
                        selectedTab = selectedTab,
                        isWideScreen = true,
                        viewModel = viewModel,
                        telemetry = telemetry,
                        captureState = captureState,
                        verifyState = verifyState,
                        showXRayOverlay = showXRayOverlay,
                        vaultRecords = vaultRecords
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) { data ->
                        EditorialSnackbar(data.visuals.message)
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                // Full-bleed edge-to-edge screen canvas
                VeriLensTabContent(
                    selectedTab = selectedTab,
                    isWideScreen = false,
                    viewModel = viewModel,
                    telemetry = telemetry,
                    captureState = captureState,
                    verifyState = verifyState,
                    showXRayOverlay = showXRayOverlay,
                    vaultRecords = vaultRecords
                )

                // Toast / Snackbar positioned cleanly above floating pill
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 84.dp)
                ) { data ->
                    EditorialSnackbar(data.visuals.message)
                }

                // Floating Frosted Glass Pill Navigation Bar
                FloatingGlassNavPill(
                    selectedTab = selectedTab,
                    isDarkSurface = !isLightEditorialTab,
                    onSelectTab = viewModel::selectTab,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun VeriLensTabContent(
    selectedTab: VeriLensTab,
    isWideScreen: Boolean,
    viewModel: VeriLensViewModel,
    telemetry: com.example.sensors.TelemetryState,
    captureState: com.example.ui.CaptureUiState,
    verifyState: com.example.ui.VerifyUiState,
    showXRayOverlay: Boolean,
    vaultRecords: List<com.example.data.CaptureRecord>
) {
    Crossfade(
        targetState = selectedTab,
        animationSpec = tween(durationMillis = 180),
        label = "tabCrossfade"
    ) { tab ->
        when (tab) {
            VeriLensTab.CAPTURE -> {
                CaptureScreen(
                    telemetry = telemetry,
                    captureState = captureState,
                    isWideScreen = isWideScreen,
                    onFrameCaptured = viewModel::onLiveFrameCaptured,
                    onCaptureFailed = viewModel::onCaptureFailed,
                    onToggleFlash = viewModel::toggleFlash,
                    onToggleGrid = viewModel::toggleGrid,
                    onDismissSealedSheet = viewModel::dismissSealedSheet,
                    onDownloadWhatsAppSafe = viewModel::saveWhatsAppSafe,
                    onShareProof = viewModel::shareProofCertificate,
                    onInspectInScanner = viewModel::inspectVaultRecord,
                    onLocationPermissionGranted = {
                        viewModel.telemetryManager.refreshLocationTracking()
                    }
                )
            }

            VeriLensTab.VERIFY -> {
                VerifyScreen(
                    verifyState = verifyState,
                    showXRayOverlay = showXRayOverlay,
                    latestVaultRecord = vaultRecords.firstOrNull(),
                    isWideScreen = isWideScreen,
                    onPickImageUri = viewModel::verifyPickedUri,
                    onInspectLatestVault = viewModel::inspectVaultRecord,
                    onToggleXRayOverlay = viewModel::setXRayOverlayVisible,
                    onResetVerify = viewModel::resetVerify
                )
            }

            VeriLensTab.VAULT -> {
                VaultScreen(
                    records = vaultRecords,
                    isWideScreen = isWideScreen,
                    onInspectRecord = viewModel::inspectVaultRecord,
                    onDownloadWhatsAppSafe = viewModel::saveWhatsAppSafe,
                    onShareProof = viewModel::shareProofCertificate,
                    onDeleteRecord = viewModel::deleteVaultRecord,
                    onGoToCapture = { viewModel.selectTab(VeriLensTab.CAPTURE) }
                )
            }
        }
    }
}

@Composable
private fun FloatingGlassNavPill(
    selectedTab: VeriLensTab,
    isDarkSurface: Boolean,
    onSelectTab: (VeriLensTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val pillBg by animateColorAsState(
        targetValue = if (isDarkSurface) GlassDark else GlassLight,
        animationSpec = tween(220),
        label = "navPillBg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (isDarkSurface) GlassDarkBorder else GlassLightBorder,
        animationSpec = tween(220),
        label = "navPillBorder"
    )

    Row(
        modifier = modifier
            .shadow(
                elevation = if (isDarkSurface) 0.dp else 12.dp,
                shape = CircleShape,
                ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f),
                spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f)
            )
            .clip(CircleShape)
            .background(pillBg)
            .border(0.75.dp, pillBorder, CircleShape)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val items = listOf(
            Triple(VeriLensTab.CAPTURE, R.string.tab_capture, Pair(Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt)),
            Triple(VeriLensTab.VERIFY, R.string.tab_verify, Pair(Icons.Rounded.DocumentScanner, Icons.Outlined.DocumentScanner)),
            Triple(VeriLensTab.VAULT, R.string.tab_vault, Pair(Icons.Rounded.Inventory2, Icons.Outlined.Inventory2))
        )

        items.forEach { (tab, labelRes, icons) ->
            val selected = selectedTab == tab
            val activeCapsuleBg = when {
                !selected -> androidx.compose.ui.graphics.Color.Transparent
                isDarkSurface -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f)
                else -> SubtleSurface
            }
            val contentColor = when {
                selected && isDarkSurface -> InkOnDark
                selected && !isDarkSurface -> InkPrimary
                isDarkSurface -> InkOnDark.copy(alpha = 0.62f)
                else -> SlateGray
            }

            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(activeCapsuleBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!selected) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        }
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("nav_tab_${tab.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = stringResource(labelRes),
                    tint = contentColor,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun VeriLensNavRail(
    selectedTab: VeriLensTab,
    isLightEditorial: Boolean,
    onSelectTab: (VeriLensTab) -> Unit
) {
    val railBg = if (isLightEditorial) PureSurface else androidx.compose.ui.graphics.Color.Black
    val selectedColor = if (isLightEditorial) InkPrimary else InkOnDark
    val unselectedColor = if (isLightEditorial) SlateGray else InkOnDark.copy(alpha = 0.55f)
    val indicator = if (isLightEditorial) SubtleSurface else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)

    NavigationRail(
        containerColor = railBg,
        contentColor = selectedColor,
        modifier = Modifier.statusBarsPadding()
    ) {
        val railColors = NavigationRailItemDefaults.colors(
            selectedIconColor = if (isLightEditorial) EmeraldInk else InkOnDark,
            selectedTextColor = selectedColor,
            indicatorColor = indicator,
            unselectedIconColor = unselectedColor,
            unselectedTextColor = unselectedColor
        )
        NavigationRailItem(
            selected = selectedTab == VeriLensTab.CAPTURE,
            onClick = { onSelectTab(VeriLensTab.CAPTURE) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = stringResource(R.string.tab_capture)
                )
            },
            label = { Text(stringResource(R.string.tab_capture)) },
            colors = railColors
        )
        NavigationRailItem(
            selected = selectedTab == VeriLensTab.VERIFY,
            onClick = { onSelectTab(VeriLensTab.VERIFY) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DocumentScanner,
                    contentDescription = stringResource(R.string.tab_verify)
                )
            },
            label = { Text(stringResource(R.string.tab_verify)) },
            colors = railColors
        )
        NavigationRailItem(
            selected = selectedTab == VeriLensTab.VAULT,
            onClick = { onSelectTab(VeriLensTab.VAULT) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Inventory2,
                    contentDescription = stringResource(R.string.tab_vault)
                )
            },
            label = { Text(stringResource(R.string.tab_vault)) },
            colors = railColors
        )
    }
}

@Composable
private fun EditorialSnackbar(message: String) {
    Snackbar(
        shape = CircleShape,
        containerColor = InkPrimary,
        contentColor = PureSurface
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = PureSurface
        )
    }
}
