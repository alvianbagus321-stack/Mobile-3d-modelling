package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ShadingMode
import com.example.data.WorkspaceMode
import com.example.mcp.ExportEntry
import com.example.service.VideoResolution
import com.example.ui.components.AddPrimitiveSheet
import com.example.ui.components.BisectSliceParamBar
import com.example.ui.components.CameraProjectionPill
import com.example.ui.components.ContextualActionPill
import com.example.ui.components.CustomParticleDialog
import com.example.ui.components.EditOperationParamBar
import com.example.ui.components.FxStudioPanel
import com.example.ui.components.LandscapeRightNavRail
import com.example.ui.components.LandscapeSideDrawer
import com.example.ui.components.LeftToolDock
import com.example.ui.components.McpInlinePanel
import com.example.ui.components.ModelImportOptionsDialog
import com.example.ui.components.ModelImportProgressBanner
import com.example.ui.components.ModelImportReportDialog
import com.example.ui.components.OutlinerPanel
import com.example.ui.components.ParentPickerDialog
import com.example.ui.components.PhysicsDiagnosticsDialog
import com.example.ui.components.PortraitBottomNavDock
import com.example.ui.components.PortraitDraggableSheet
import com.example.ui.components.ProjectFileSheet
import com.example.ui.components.RenameObjectDialog
import com.example.ui.components.ScenePanelContainer
import com.example.ui.components.ScriptEditorPanel
import com.example.ui.components.SmartInspectPanel
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TimelineBar
import com.example.ui.components.ViewportSubHud
import com.example.ui.components.ZenModeExitPill
import com.example.ui.viewport.ViewportCanvas
import com.example.ui.theme.StudioTokens
import com.example.viewmodel.EditOpBarMode
import com.example.viewmodel.StudioMainTab
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingSaveExport by remember { mutableStateOf<ExportEntry?>(null) }
    var pendingMp4Resolution by remember { mutableStateOf(VideoResolution.HD_720P) }

    LaunchedEffect(context) {
        viewModel.initializeMcpConfig(context)
        viewModel.initializeMods(context)
    }

    // SAF Launchers (100% Offline Document Persistence & Universal 3D Importer)
    val savePblendLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.savePblendProject(context, uri) }

    val loadPblendLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.loadPblendProject(context, uri) }

    val exportGlbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("model/gltf-binary")
    ) { uri -> if (uri != null) viewModel.exportGlb(context, uri) }

    val exportObjLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) viewModel.exportObj(context, uri) }

    val import3DLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) viewModel.onImportFilesSelected(context, uris) }

    val importModLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importModPackage(context, uri) }

    val exportMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri -> if (uri != null) viewModel.exportMp4Video(context, uri, pendingMp4Resolution) }

    val saveMcpExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val target = pendingSaveExport
        pendingSaveExport = null
        if (uri != null && target != null) {
            viewModel.saveExportedFileToUri(context, target.exportId, uri)
        }
    }

    LaunchedEffect(uiState.statusNotice) {
        val msg = uiState.statusNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearNotice()
    }

    // Clean BackHandler stack
    val canHandleBack = uiState.isZenMode ||
        uiState.showAddPrimitiveSheet ||
        uiState.showFileSheet ||
        uiState.renameTarget != null ||
        uiState.parentTarget != null ||
        uiState.pendingImportUris.isNotEmpty() ||
        uiState.lastImportReport != null ||
        uiState.physicsDiagnosticsReport != null ||
        uiState.activeEditOpBar != EditOpBarMode.NONE ||
        uiState.showSliceBar ||
        uiState.activeMainTab != null ||
        uiState.isEditMode

    BackHandler(enabled = canHandleBack) {
        when {
            uiState.isZenMode -> viewModel.exitZenMode()
            uiState.showAddPrimitiveSheet -> viewModel.dismissAddPrimitiveSheet()
            uiState.showFileSheet -> viewModel.dismissFileSheet()
            uiState.renameTarget != null -> viewModel.dismissRenameDialog()
            uiState.parentTarget != null -> viewModel.dismissParentDialog()
            uiState.pendingImportUris.isNotEmpty() -> viewModel.dismissImportOptions()
            uiState.lastImportReport != null -> viewModel.dismissImportReport()
            uiState.physicsDiagnosticsReport != null -> viewModel.dismissPhysicsDiagnostics()
            uiState.activeEditOpBar != EditOpBarMode.NONE -> viewModel.dismissEditOpBar()
            uiState.showSliceBar -> viewModel.dismissSliceBar()
            uiState.activeMainTab != null -> viewModel.closeActivePanel()
            uiState.isEditMode -> viewModel.selectWorkspaceMode(WorkspaceMode.OBJECT)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StudioTokens.ViewportBackground)
    ) {
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            (maxWidth > maxHeight && maxWidth >= 560.dp)
        val density = LocalDensity.current
        val statusBarDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }

        val activeTab = uiState.activeMainTab
        val isScriptOpen = activeTab == StudioMainTab.SCRIPT
        val isScriptFullscreen = isScriptOpen && uiState.scriptEditor.isFullscreen
        val isSideInspectorOpen = isLandscape && activeTab != null && !isScriptOpen
        val isPortraitDrawerOpen = !isLandscape && activeTab != null && !isScriptOpen

        val selectedMeshCount = remember(uiState.scene.objects, uiState.scene.selectedIds) {
            uiState.scene.selectedIds.count { id ->
                uiState.scene.objects.firstOrNull { it.id == id }?.primitiveType?.isMesh == true
            }
        }
        val canEnterEditMode = uiState.scene.activeObject?.let { obj ->
            !obj.locked && obj.primitiveType.isMesh
        } == true

        // Sync WebGL 3D RGB Axis Gizmo layout & Zen Mode cleanly
        val gizmoRightInsetDp = when {
            !isLandscape -> 14
            isScriptOpen -> (maxWidth.value * 0.5f).toInt() + 68
            isSideInspectorOpen -> (StudioTokens.RightNavRailWidth + StudioTokens.SideInspectorWidth).value.toInt() + 14
            else -> StudioTokens.RightNavRailWidth.value.toInt() + 14
        }
        val gizmoTopInsetDp = (statusBarDp.value + 64f).toInt()
        val hideWebGlGizmo = uiState.isZenMode || isScriptFullscreen

        LaunchedEffect(isSideInspectorOpen, gizmoRightInsetDp, gizmoTopInsetDp, hideWebGlGizmo, uiState.isEngineReady) {
            if (uiState.isEngineReady) {
                viewModel.notifyViewportLayout(
                    sideInspectorOpen = isSideInspectorOpen,
                    rightInsetDp = gizmoRightInsetDp,
                    topInsetDp = gizmoTopInsetDp,
                    zenMode = hideWebGlGizmo
                )
            }
        }

        val toggleOrientationAction: () -> Unit = {
            activity?.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }

        // =========================================================================
        // 1. SINGLE STABLE 3D VIEWPORT CANVAS (ZERO-RESET ROTATION GUARANTEE)
        // =========================================================================
        ViewportCanvas(
            controller = viewModel.webViewController,
            isEngineReady = uiState.isEngineReady,
            modifier = Modifier.fillMaxSize()
        )

        // =========================================================================
        // 2. FLOATING VIEWPORT CHROME (HIDDEN COMPLETELY IN ZEN MODE)
        // =========================================================================
        val leftViewportEndPadding = when {
            !isLandscape -> 0.dp
            isScriptFullscreen -> 0.dp
            isScriptOpen -> (maxWidth * 0.5f)
            isSideInspectorOpen -> StudioTokens.RightNavRailWidth + StudioTokens.SideInspectorWidth
            else -> StudioTokens.RightNavRailWidth
        }

        AnimatedVisibility(
            visible = !uiState.isZenMode && !isScriptFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .padding(end = leftViewportEndPadding)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Floating Glass Pill Bar (46dp)
                StudioTopBar(
                    workspaceMode = uiState.workspaceMode,
                    canEnterEditMode = canEnterEditMode,
                    shadingMode = uiState.scene.shadingMode,
                    canUndo = uiState.canUndo,
                    canRedo = uiState.canRedo,
                    isFileBusy = uiState.isFileBusy,
                    isMcpRunning = uiState.mcpServerState.isRunning,
                    showPerfHud = uiState.showPerfHud,
                    isLandscape = isLandscape,
                    onSelectMode = viewModel::selectWorkspaceMode,
                    onCycleShading = viewModel::cycleShadingMode,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onAddPrimitiveClick = viewModel::openAddPrimitiveSheet,
                    onMcpStatusClick = { viewModel.toggleMainTab(StudioMainTab.MCP) },
                    onSaveProjectClick = { savePblendLauncher.launch("project.pblend") },
                    onLoadProjectClick = { loadPblendLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                    onImport3DClick = { import3DLauncher.launch(arrayOf("*/*")) },
                    onOpenExportSheetClick = viewModel::openFileSheet,
                    onTogglePerfHud = viewModel::togglePerfHud,
                    onToggleOrientation = toggleOrientationAction,
                    onToggleZenMode = viewModel::toggleZenMode,
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                // Minimal Top-Left Sub-HUD ("Cube • 12 Tris • 60 FPS")
                ViewportSubHud(
                    activeObjectName = uiState.scene.activeObject?.name,
                    objectCount = uiState.scene.objects.size,
                    triangleCount = uiState.scene.triangleCount,
                    editState = uiState.scene.editState,
                    metrics = uiState.performanceMetrics,
                    simulationState = uiState.simulationState,
                    showPerfHud = uiState.showPerfHud,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = 14.dp, top = 62.dp)
                )

                // Contextual Floating Action Pill (Edit Mode / Multi-Select 2+ / Physics Active)
                ContextualActionPill(
                    isEditMode = uiState.isEditMode,
                    editState = uiState.scene.editState,
                    selectedCount = uiState.scene.selectedIds.size,
                    selectedMeshCount = selectedMeshCount,
                    hasPhysicsOrFluid = uiState.scene.physics.hasAnySimulation,
                    isPhysicsPlaying = uiState.scene.physics.playing,
                    isPhysicsBaking = uiState.isPhysicsBaking,
                    onSelectEditMode = viewModel::setSelectionMode,
                    onSelectAllEdit = viewModel::selectAllEditElements,
                    onToggleShadeSmooth = viewModel::toggleShadeSmooth,
                    onJoinSelected = viewModel::joinSelectedObjects,
                    onBooleanCutSelected = { viewModel.booleanSelectedObjects("subtract") },
                    onAlignSelected = viewModel::alignSelectedObjects,
                    onGroupSelected = viewModel::groupSelectedObjects,
                    onTogglePhysicsPlay = viewModel::togglePhysicsPlayPause,
                    onResetPhysics = viewModel::resetPhysicsWorld,
                    onBakePhysics = { viewModel.bakePhysicsAndFluidToTimeline() },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 60.dp, start = 16.dp, end = 96.dp)
                )

                // Compact "Persp ▾" Pill directly below top-right 3D RGB Axis Gizmo
                CameraProjectionPill(
                    cameraProjection = uiState.scene.cameraProjection,
                    onToggleProjection = viewModel::toggleCameraProjection,
                    onSelectPreset = viewModel::setCameraPreset,
                    onFrameSelected = viewModel::frameSelected,
                    onResetCamera = viewModel::resetCamera,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 16.dp, top = 142.dp)
                )

                // Slim 5-Icon Left Floating Tool Rail (48dp)
                if (!isScriptOpen || isLandscape) {
                    val activeSelectionCount = if (uiState.isEditMode) {
                        uiState.scene.editState.selectedIndices.size
                    } else {
                        uiState.scene.selectedIds.size
                    }
                    LeftToolDock(
                        isEditMode = uiState.isEditMode,
                        activeTool = uiState.scene.transformTool,
                        activeEditOpBar = uiState.activeEditOpBar,
                        axisConstraint = uiState.scene.axisConstraint,
                        snapEnabled = uiState.scene.snapEnabled,
                        multiSelectEnabled = uiState.scene.multiSelectEnabled,
                        selectedCount = activeSelectionCount,
                        onSelectTool = viewModel::setTransformTool,
                        onSelectAxis = viewModel::setAxisConstraint,
                        onToggleSnap = viewModel::toggleSnap,
                        onToggleMultiSelect = viewModel::toggleMultiSelect,
                        onExtrudeClick = { viewModel.toggleEditOpBar(EditOpBarMode.EXTRUDE) },
                        onInsetClick = { viewModel.toggleEditOpBar(EditOpBarMode.INSET) },
                        onSubdivideClick = viewModel::applySubdivide,
                        onLoopCutClick = { viewModel.toggleEditOpBar(EditOpBarMode.LOOP_CUT) },
                        onKnifeClick = { viewModel.toggleEditOpBar(EditOpBarMode.KNIFE_SPLIT) },
                        onSeparateClick = { viewModel.separateEditSelection() },
                        onMergeClick = viewModel::applyMergeVertices,
                        onMergeByDistanceClick = { viewModel.toggleEditOpBar(EditOpBarMode.MERGE_BY_DISTANCE) },
                        onDeleteEditClick = viewModel::applyDeleteEditSelection,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .displayCutoutPadding()
                            .padding(start = 10.dp)
                    )
                }

                // Bottom Floating Stack: Active Edit/Bisect Bar + Collapsible Timeline Capsule (40dp default)
                val showTimeline = !isScriptOpen && !isPortraitDrawerOpen
                if (showTimeline) {
                    val bottomDockClearance = if (isLandscape) 10.dp else 74.dp
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 12.dp, end = 12.dp, bottom = bottomDockClearance)
                            .widthIn(max = if (isLandscape) 460.dp else 560.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (uiState.isEditMode && uiState.activeEditOpBar != EditOpBarMode.NONE) {
                            EditOperationParamBar(
                                mode = uiState.activeEditOpBar,
                                onApplyExtrude = viewModel::applyExtrude,
                                onApplyInset = viewModel::applyInset,
                                onPreviewLoopCut = viewModel::previewLoopCut,
                                onApplyLoopCut = viewModel::applyLoopCut,
                                onApplyKnifeSplit = viewModel::applyKnifeSplit,
                                onSeparateSelection = viewModel::separateEditSelection,
                                onApplyMergeByDistance = viewModel::applyMergeByDistance,
                                onDismiss = viewModel::dismissEditOpBar,
                                multiSelectEnabled = uiState.scene.multiSelectEnabled,
                                selectionMode = uiState.scene.editState.selectionMode,
                                selectedEditCount = uiState.scene.editState.selectedIndices.size,
                                knifePendingCount = uiState.scene.editState.knifePendingCount,
                                onToggleMultiSelect = viewModel::toggleMultiSelect,
                                onSetSelectionMode = viewModel::setSelectionMode
                            )
                        } else if (!uiState.isEditMode && uiState.showSliceBar && uiState.scene.activeObject != null) {
                            BisectSliceParamBar(
                                targetObjectName = uiState.scene.activeObject!!.name,
                                onApplyBisect = viewModel::applyBisectObject,
                                onDismiss = viewModel::dismissSliceBar
                            )
                        }

                        TimelineBar(
                            timeline = uiState.scene.animation,
                            vfxTriggerFrames = uiState.scene.vfx.vfxTriggerFrames,
                            hasActiveObject = uiState.scene.activeObject != null,
                            isExpanded = uiState.isTimelineExpanded,
                            onToggleExpanded = viewModel::toggleTimelineExpanded,
                            onTogglePlayPause = viewModel::toggleTimelinePlayPause,
                            onStopAndRewind = viewModel::stopAndRewindTimeline,
                            onToggleLoop = viewModel::toggleTimelineLoop,
                            onSeekFrame = viewModel::seekTimelineFrame,
                            onSetFps = viewModel::setTimelineFps,
                            onSetEndFrame = viewModel::setTimelineEndFrame,
                            onToggleKeyframe = viewModel::toggleKeyframeAtCurrentFrame
                        )
                    }
                }
            }
        }

        // =========================================================================
        // 3. ADAPTIVE 5-TAB NAVIGATION & SHEETS (PORTRAIT vs LANDSCAPE)
        // =========================================================================
        if (!uiState.isZenMode) {
            if (isLandscape) {
                // Landscape: Right Side Drawer (300dp) beside 56dp Right Rail
                LandscapeSideDrawer(
                    visible = isSideInspectorOpen,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = StudioTokens.RightNavRailWidth)
                ) {
                    if (activeTab != null && activeTab != StudioMainTab.SCRIPT) {
                        ActiveTabPanelContent(
                            tab = activeTab,
                            uiState = uiState,
                            viewModel = viewModel,
                            onExportAnimatedGlb = { exportGlbLauncher.launch("animated_scene.glb") },
                            onExportMp4 = { res ->
                                pendingMp4Resolution = res
                                exportMp4Launcher.launch("meshforge_render_${res.wireName}.mp4")
                            },
                            onImportModClick = { importModLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            onSaveExportToPhone = { entry ->
                                pendingSaveExport = entry
                                saveMcpExportLauncher.launch(entry.filename)
                            },
                            onShareExport = { entry -> viewModel.shareExportedFile(context, entry) },
                            onClearAllExports = { viewModel.clearAllExports(context) },
                            onToggleServer = { enable -> viewModel.toggleMcpServer(context, enable) },
                            onSelectBindMode = { mode -> viewModel.setMcpBindMode(context, mode) },
                            onToggleRequireAuth = { req -> viewModel.setMcpRequireAuth(context, req) },
                            onRegenerateToken = { viewModel.regenerateMcpToken(context) },
                            onToggleMod = { modId, enabled -> viewModel.toggleMod(context, modId, enabled) },
                            onDeleteExternalMod = { modId -> viewModel.deleteExternalMod(context, modId) }
                        )
                    }
                }

                // Landscape Adaptive Script Editor Split View (50% right beside 56dp Rail, or 100% fullscreen)
                AnimatedVisibility(
                    visible = isScriptOpen,
                    enter = fadeIn() + slideInHorizontally { it },
                    exit = fadeOut() + slideOutHorizontally { it },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .then(
                            if (isScriptFullscreen) {
                                Modifier.fillMaxSize().statusBarsPadding()
                            } else {
                                Modifier
                                    .padding(end = StudioTokens.RightNavRailWidth)
                                    .width((maxWidth * 0.5f).coerceAtLeast(320.dp))
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                            }
                        )
                ) {
                    ScriptEditorPanel(
                        state = uiState.scriptEditor,
                        onCodeChange = viewModel::updateScriptCode,
                        onNameChange = viewModel::updateScriptName,
                        onRun = viewModel::runCurrentScript,
                        onStop = { viewModel.stopCurrentScript(removeObjects = true) },
                        onStopAll = { viewModel.stopAllScripts(removeObjects = true) },
                        onSave = { viewModel.saveCurrentScript(context) },
                        onSelectTemplate = viewModel::loadScriptTemplate,
                        onLoadSavedScript = viewModel::loadSavedScript,
                        onDeleteSavedScript = { id -> viewModel.deleteSavedScript(context, id) },
                        onToggleReplacePrevious = viewModel::setScriptReplacePrevious,
                        onToggleAutoRunOnLoad = viewModel::setScriptAutoRunOnLoad,
                        onToggleFullscreen = viewModel::toggleScriptEditorFullscreen,
                        onClearLogs = viewModel::clearScriptLogs,
                        onClose = viewModel::closeScriptEditor,
                        isLandscapeSplit = !isScriptFullscreen,
                        applyNavBarPadding = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Permanent 56dp Right Vertical Navigation Rail (hidden only in fullscreen script)
                if (!isScriptFullscreen) {
                    LandscapeRightNavRail(
                        activeTab = activeTab,
                        isMcpRunning = uiState.mcpServerState.isRunning,
                        hasActiveScriptLoop = uiState.scriptEditor.hasRunningLoop,
                        onSelectTab = viewModel::toggleMainTab,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            } else {
                // Portrait Mode: Scrim to dismiss open sheet by tapping viewport
                if (isPortraitDrawerOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.22f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = viewModel::closeActivePanel
                            )
                    )
                }

                // Portrait Draggable Bottom Sheet (44% <-> 86%) sitting cleanly above Bottom Dock
                PortraitDraggableSheet(
                    visible = isPortraitDrawerOpen,
                    maxScreenHeight = maxHeight,
                    sheetFraction = uiState.portraitSheetFraction,
                    onSheetFractionChange = viewModel::setPortraitSheetFraction,
                    onDismiss = viewModel::closeActivePanel,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 62.dp)
                ) {
                    if (activeTab != null && activeTab != StudioMainTab.SCRIPT) {
                        ActiveTabPanelContent(
                            tab = activeTab,
                            uiState = uiState,
                            viewModel = viewModel,
                            onExportAnimatedGlb = { exportGlbLauncher.launch("animated_scene.glb") },
                            onExportMp4 = { res ->
                                pendingMp4Resolution = res
                                exportMp4Launcher.launch("meshforge_render_${res.wireName}.mp4")
                            },
                            onImportModClick = { importModLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            onSaveExportToPhone = { entry ->
                                pendingSaveExport = entry
                                saveMcpExportLauncher.launch(entry.filename)
                            },
                            onShareExport = { entry -> viewModel.shareExportedFile(context, entry) },
                            onClearAllExports = { viewModel.clearAllExports(context) },
                            onToggleServer = { enable -> viewModel.toggleMcpServer(context, enable) },
                            onSelectBindMode = { mode -> viewModel.setMcpBindMode(context, mode) },
                            onToggleRequireAuth = { req -> viewModel.setMcpRequireAuth(context, req) },
                            onRegenerateToken = { viewModel.regenerateMcpToken(context) },
                            onToggleMod = { modId, enabled -> viewModel.toggleMod(context, modId, enabled) },
                            onDeleteExternalMod = { modId -> viewModel.deleteExternalMod(context, modId) }
                        )
                    }
                }

                // Portrait Adaptive Script Editor Split View (45% top viewport, 55% bottom editor, or 100% fullscreen)
                AnimatedVisibility(
                    visible = isScriptOpen,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .then(
                            if (isScriptFullscreen) {
                                Modifier.fillMaxSize().statusBarsPadding()
                            } else {
                                Modifier
                                    .navigationBarsPadding()
                                    .padding(bottom = 62.dp)
                                    .fillMaxWidth()
                                    .height((maxHeight * 0.55f).coerceAtLeast(300.dp))
                            }
                        )
                ) {
                    ScriptEditorPanel(
                        state = uiState.scriptEditor,
                        onCodeChange = viewModel::updateScriptCode,
                        onNameChange = viewModel::updateScriptName,
                        onRun = viewModel::runCurrentScript,
                        onStop = { viewModel.stopCurrentScript(removeObjects = true) },
                        onStopAll = { viewModel.stopAllScripts(removeObjects = true) },
                        onSave = { viewModel.saveCurrentScript(context) },
                        onSelectTemplate = viewModel::loadScriptTemplate,
                        onLoadSavedScript = viewModel::loadSavedScript,
                        onDeleteSavedScript = { id -> viewModel.deleteSavedScript(context, id) },
                        onToggleReplacePrevious = viewModel::setScriptReplacePrevious,
                        onToggleAutoRunOnLoad = viewModel::setScriptAutoRunOnLoad,
                        onToggleFullscreen = viewModel::toggleScriptEditorFullscreen,
                        onClearLogs = viewModel::clearScriptLogs,
                        onClose = viewModel::closeScriptEditor,
                        isLandscapeSplit = false,
                        applyNavBarPadding = isScriptFullscreen,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Permanent Portrait 5-Tab Bottom Navigation Dock (hidden only in fullscreen script)
                if (!isScriptFullscreen) {
                    PortraitBottomNavDock(
                        activeTab = activeTab,
                        isMcpRunning = uiState.mcpServerState.isRunning,
                        hasActiveScriptLoop = uiState.scriptEditor.hasRunningLoop,
                        onSelectTab = viewModel::toggleMainTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        } else {
            // Zen / Focus Mode Exit Pill
            ZenModeExitPill(
                onExitZenMode = viewModel::exitZenMode,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        // =========================================================================
        // 4. PROGRESS OVERLAYS & ENGINE BOOT LOADER
        // =========================================================================
        if (uiState.videoExportProgress.active) {
            val vp = uiState.videoExportProgress
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
                    .widthIn(max = 360.dp),
                color = StudioTokens.GlassSurfaceSolid,
                shape = StudioTokens.PillShape,
                border = BorderStroke(1.dp, StudioTokens.AccentOrange.copy(alpha = 0.7f)),
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = vp.label.ifBlank { "Rendering MP4 Video…" },
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioTokens.AccentOrange
                    )
                    LinearProgressIndicator(
                        progress = {
                            if (vp.totalFrames > 0) {
                                (vp.currentFrame.toFloat() / vp.totalFrames.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        },
                        color = StudioTokens.AccentOrange,
                        trackColor = StudioTokens.SubtleBorder,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (uiState.modelImportProgress.active) {
            ModelImportProgressBanner(
                progress = uiState.modelImportProgress.progress,
                stage = uiState.modelImportProgress.stage,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (isLandscape) 62.dp else 124.dp)
        )

        // =========================================================================
        // 5. MODAL SHEETS & DIALOGS
        // =========================================================================
        if (uiState.showAddPrimitiveSheet) {
            AddPrimitiveSheet(
                onAddPrimitive = viewModel::addPrimitive,
                onAddLight = viewModel::addLight,
                onAddParticleEmitter = { preset -> viewModel.addParticleEmitter(preset) },
                onQuickLiquidSetup = { preset -> viewModel.quickLiquidSetup(preset) },
                onAddFluidHelper = { action -> viewModel.addFluidHelperObject(action) },
                onAddForceField = { field -> viewModel.addForceFieldObject(field) },
                onSpawnVfxPreset = viewModel::spawnVfxPreset,
                onResetCamera = viewModel::resetCamera,
                onFrameSelected = viewModel::frameSelected,
                onDismiss = viewModel::dismissAddPrimitiveSheet
            )
        }

        if (uiState.showCustomParticleDialog) {
            CustomParticleDialog(
                onCreate = viewModel::addCustomParticleEmitter,
                onDismiss = viewModel::dismissCustomParticleBuilder
            )
        }

        if (uiState.showFileSheet) {
            ProjectFileSheet(
                onSavePblend = { savePblendLauncher.launch("project.pblend") },
                onLoadPblend = {
                    loadPblendLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                },
                onExportGlb = { exportGlbLauncher.launch("scene_export.glb") },
                onExportObj = { exportObjLauncher.launch("scene_export.obj") },
                onExportMp4 = {
                    pendingMp4Resolution = VideoResolution.HD_720P
                    exportMp4Launcher.launch("meshforge_render_720p.mp4")
                },
                onImport3D = { import3DLauncher.launch(arrayOf("*/*")) },
                onDismiss = viewModel::dismissFileSheet
            )
        }

        if (uiState.pendingImportUris.isNotEmpty()) {
            ModelImportOptionsDialog(
                selectedFileNames = uiState.pendingImportFileNames,
                options = uiState.importOptions,
                onOptionsChange = viewModel::updateImportOptions,
                onConfirmImport = { viewModel.confirmAndRunModelImport(context) },
                onDismiss = viewModel::dismissImportOptions
            )
        }

        val lastReport = uiState.lastImportReport
        if (lastReport != null) {
            ModelImportReportDialog(
                report = lastReport,
                onDismiss = viewModel::dismissImportReport
            )
        }

        val renameTarget = uiState.renameTarget
        if (renameTarget != null) {
            RenameObjectDialog(
                target = renameTarget,
                onConfirm = { newName -> viewModel.renameObject(renameTarget.id, newName) },
                onDismiss = viewModel::dismissRenameDialog
            )
        }

        val parentTarget = uiState.parentTarget
        if (parentTarget != null) {
            ParentPickerDialog(
                target = parentTarget,
                allObjects = uiState.scene.objects,
                onSelectParent = { parentId -> viewModel.setParent(parentTarget.id, parentId) },
                onDismiss = viewModel::dismissParentDialog
            )
        }

        val diagnosticsReport = uiState.physicsDiagnosticsReport
        if (diagnosticsReport != null) {
            PhysicsDiagnosticsDialog(
                reportText = diagnosticsReport,
                onDismiss = viewModel::dismissPhysicsDiagnostics
            )
        }
    }
}

@Composable
private fun ActiveTabPanelContent(
    tab: StudioMainTab,
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    onExportAnimatedGlb: () -> Unit,
    onExportMp4: (VideoResolution) -> Unit,
    onImportModClick: () -> Unit,
    onSaveExportToPhone: (ExportEntry) -> Unit,
    onShareExport: (ExportEntry) -> Unit,
    onClearAllExports: () -> Unit,
    onToggleServer: (Boolean) -> Unit,
    onSelectBindMode: (com.example.mcp.McpBindMode) -> Unit,
    onToggleRequireAuth: (Boolean) -> Unit,
    onRegenerateToken: () -> Unit,
    onToggleMod: (String, Boolean) -> Unit,
    onDeleteExternalMod: (String) -> Unit
) {
    when (tab) {
        StudioMainTab.SCENE -> ScenePanelContainer(
            objectCount = uiState.scene.objects.size,
            onClosePanel = viewModel::closeActivePanel
        ) {
            OutlinerPanel(
                objects = uiState.scene.objects,
                selectedIds = uiState.scene.selectedIds,
                activeObjectId = uiState.scene.activeObjectId,
                onSelectObject = viewModel::selectObjectFromOutliner,
                onToggleVisibility = viewModel::setObjectVisibility,
                onToggleLock = viewModel::setObjectLocked,
                onRequestRename = viewModel::requestRename,
                onDuplicate = viewModel::duplicateObjects,
                onDelete = viewModel::deleteObjects,
                onRequestParent = viewModel::requestParentPicker,
                onClearParent = { id -> viewModel.setParent(id, null) },
                onGroupSelected = viewModel::groupSelectedObjects,
                onJoinSelected = viewModel::joinSelectedObjects,
                onBooleanSelected = viewModel::booleanSelectedObjects,
                onOpenSliceBar = viewModel::toggleSliceBar,
                onSeparateLooseParts = { viewModel.separateEditSelection("by_loose_parts") },
                onAddLight = viewModel::addLight,
                modifier = Modifier.fillMaxSize()
            )
        }

        StudioMainTab.INSPECT -> SmartInspectPanel(
            scene = uiState.scene,
            activeSubTab = uiState.inspectSubTab,
            modMaterialPresets = uiState.modMaterialPresets,
            isPhysicsBaking = uiState.isPhysicsBaking,
            onSelectSubTab = viewModel::selectInspectSubTab,
            onClosePanel = viewModel::closeActivePanel,
            onTransformChange = viewModel::updateObjectTransform,
            onResetTransform = viewModel::resetActiveTransform,
            onUnlockObject = { id -> viewModel.setObjectLocked(id, false) },
            onRenameRequest = viewModel::requestRename,
            onColorSelected = viewModel::setObjectColor,
            onSnapStepSelected = viewModel::setSnapStep,
            onToggleShadeSmooth = viewModel::toggleShadeSmooth,
            onTransformEditSelection = viewModel::transformEditSelection,
            onSelectByNormal = viewModel::selectFacesByNormal,
            onUpdateLight = viewModel::updateLight,
            onUpdateStudioLight = viewModel::setStudioLight,
            onUpdateMaterial = viewModel::updateMaterial,
            onApplyBuiltInMaterialPreset = viewModel::applyBuiltInMaterialPreset,
            onApplyModMaterialPreset = viewModel::applyModMaterialPreset,
            onConfigureEnvironment = viewModel::configureEnvironment,
            onApplySolidifyModifier = viewModel::applySolidifyModifier,
            onSwitchToMaterialPreview = { viewModel.setShadingMode(ShadingMode.MATERIAL_PREVIEW) },
            onJoinSelected = viewModel::joinSelectedObjects,
            onBooleanSelected = viewModel::booleanSelectedObjects,
            onOpenSliceBar = viewModel::toggleSliceBar,
            onSeparateLooseParts = { viewModel.separateEditSelection("by_loose_parts") },
            onAddParticleEmitter = { preset -> viewModel.addParticleEmitter(preset) },
            onOpenCustomParticleBuilder = viewModel::openCustomParticleBuilder,
            onApplyParticlePreset = viewModel::applyParticlePreset,
            onUpdateParticleConfig = viewModel::updateParticleEmitterConfig,
            onTriggerParticleBurst = { id -> viewModel.triggerParticleBurst(id) },
            onResetParticleEmitter = viewModel::resetParticleEmitter,
            onRequestParent = viewModel::requestParentPicker,
            onSetPhysicsGravityPreset = viewModel::setPhysicsGravityPreset,
            onSetPhysicsGroundPlane = viewModel::setPhysicsGroundPlane,
            onQuickLiquidSetup = viewModel::quickLiquidSetup,
            onUpdateRigidBody = viewModel::updateRigidBody,
            onAddPhysicsConstraint = viewModel::addPhysicsConstraint,
            onRemovePhysicsConstraint = viewModel::removePhysicsConstraint,
            onUpdateCloth = viewModel::updateCloth,
            onSetFluidRole = viewModel::setObjectFluidRole,
            onUpdateFluidDomain = viewModel::updateFluidDomain,
            onToggleObjectLiquid = viewModel::toggleObjectAsLiquid,
            onUpdateObjectLiquid = viewModel::updateObjectLiquidProperty,
            onFreezeFluidToMesh = viewModel::freezeFluidToMesh,
            onFillObjectWithLiquid = viewModel::fillObjectWithLiquid,
            onBakePhysicsAndFluid = { viewModel.bakePhysicsAndFluidToTimeline() },
            onTriggerExplosion = viewModel::triggerExplosionAtSelected,
            modifier = Modifier.fillMaxSize()
        )

        StudioMainTab.FX -> FxStudioPanel(
            scene = uiState.scene,
            activeSubTab = uiState.fxSubTab,
            installedMods = uiState.installedMods,
            modLogs = uiState.modLogs,
            modControlValues = uiState.modControlValues,
            videoExportProgress = uiState.videoExportProgress,
            isFileBusy = uiState.isFileBusy,
            isPhysicsBaking = uiState.isPhysicsBaking,
            onSelectSubTab = viewModel::selectFxSubTab,
            onClosePanel = viewModel::closeActivePanel,
            onExportAnimatedGlb = onExportAnimatedGlb,
            onExportMp4 = onExportMp4,
            onApplyMotionPreset = viewModel::applyQuickMotionPreset,
            onSpawnVfxPreset = viewModel::spawnVfxPreset,
            onUpdateVfxLayerTrigger = viewModel::updateVfxLayerTriggerFrame,
            onRemoveVfxLayer = viewModel::removeVfxLayer,
            onSeekFrame = viewModel::seekTimelineFrame,
            onUpdatePostProcessing = viewModel::updatePostProcessing,
            onAddParticleEmitter = { preset -> viewModel.addParticleEmitter(preset) },
            onOpenCustomParticleBuilder = viewModel::openCustomParticleBuilder,
            onApplyParticlePreset = viewModel::applyParticlePreset,
            onUpdateParticleConfig = viewModel::updateParticleEmitterConfig,
            onTriggerParticleBurst = { id -> viewModel.triggerParticleBurst(id) },
            onResetParticleEmitter = viewModel::resetParticleEmitter,
            onRequestParent = viewModel::requestParentPicker,
            onQuickLiquidSetup = viewModel::quickLiquidSetup,
            onAddFluidHelper = viewModel::addFluidHelperObject,
            onSetPhysicsGravityPreset = viewModel::setPhysicsGravityPreset,
            onSetPhysicsGroundPlane = viewModel::setPhysicsGroundPlane,
            onUpdateRigidBody = viewModel::updateRigidBody,
            onAddPhysicsConstraint = viewModel::addPhysicsConstraint,
            onRemovePhysicsConstraint = viewModel::removePhysicsConstraint,
            onUpdateCloth = viewModel::updateCloth,
            onSetFluidRole = viewModel::setObjectFluidRole,
            onUpdateFluidDomain = viewModel::updateFluidDomain,
            onToggleObjectLiquid = viewModel::toggleObjectAsLiquid,
            onUpdateObjectLiquid = viewModel::updateObjectLiquidProperty,
            onFreezeFluidToMesh = viewModel::freezeFluidToMesh,
            onFillObjectWithLiquid = viewModel::fillObjectWithLiquid,
            onBakePhysicsAndFluid = { viewModel.bakePhysicsAndFluidToTimeline() },
            onTriggerExplosion = viewModel::triggerExplosionAtSelected,
            onToggleMod = onToggleMod,
            onImportModClick = onImportModClick,
            onDeleteExternalMod = onDeleteExternalMod,
            onClearModLogs = viewModel::clearModLogs,
            onDispatchModAction = viewModel::dispatchModAction,
            modifier = Modifier.fillMaxSize()
        )

        StudioMainTab.MCP -> McpInlinePanel(
            serverState = uiState.mcpServerState,
            logs = uiState.mcpLogs,
            tools = uiState.registeredMcpTools,
            exportedFiles = uiState.exportedFiles,
            onResolveExportDownloadUrl = viewModel::buildExportDownloadUrl,
            onSaveExportToPhone = onSaveExportToPhone,
            onShareExport = onShareExport,
            onClearAllExports = onClearAllExports,
            onToggleServer = onToggleServer,
            onSelectBindMode = onSelectBindMode,
            onToggleRequireAuth = onToggleRequireAuth,
            onRegenerateToken = onRegenerateToken,
            onRefreshIp = viewModel::refreshLocalWifiIp,
            onClearLogs = viewModel::clearMcpLogs,
            onCopiedMessage = viewModel::showNotice,
            onClosePanel = viewModel::closeActivePanel,
            modifier = Modifier.fillMaxSize()
        )

        StudioMainTab.SCRIPT -> Unit // Rendered in Adaptive Split View slot
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
