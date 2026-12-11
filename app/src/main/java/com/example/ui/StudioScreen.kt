package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ShadingMode
import com.example.data.WorkspaceMode
import com.example.service.VideoResolution
import com.example.ui.components.AddPrimitiveSheet
import com.example.ui.components.BisectSliceParamBar
import com.example.ui.components.EditOperationParamBar
import com.example.ui.components.EditSelectionModeBar
import com.example.ui.components.LeftToolDock
import com.example.ui.components.McpConsoleSheet
import com.example.ui.components.ObjectMeshOpsStrip
import com.example.ui.components.ParentPickerDialog
import com.example.ui.components.PerformanceHudOverlay
import com.example.ui.components.ProjectFileSheet
import com.example.ui.components.RenameObjectDialog
import com.example.ui.components.RightCameraControls
import com.example.ui.components.SimulationAndPerfBar
import com.example.ui.components.StudioBottomDrawer
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TimelineBar
import com.example.ui.components.ViewportStatsBadge
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.viewport.ViewportCanvas
import com.example.viewmodel.EditOpBarMode
import com.example.viewmodel.StudioViewModel

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Storage Access Framework (SAF) Launchers — zero broad storage permissions required
    val savePblendLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.savePblendProject(context, uri)
        }
    }

    val loadPblendLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPblendProject(context, uri)
        }
    }

    val exportGlbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("model/gltf-binary")
    ) { uri ->
        if (uri != null) {
            viewModel.exportGlb(context, uri)
        }
    }

    var pendingMp4Resolution by remember { mutableStateOf(VideoResolution.HD_720P) }
    val exportMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMp4Video(context, uri, pendingMp4Resolution)
        }
    }

    val exportObjLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportObj(context, uri)
        }
    }

    val import3DLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.import3DModel(context, uri)
        }
    }

    val importModLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importModPackage(context, uri)
        }
    }

    var pendingExportSaveId by remember { mutableStateOf<String?>(null) }
    val saveManagedExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val exportId = pendingExportSaveId
        pendingExportSaveId = null
        if (uri != null && !exportId.isNullOrBlank()) {
            viewModel.saveExportedFileToUri(context, exportId, uri)
        }
    }

    // Android 13+ notification permission launcher for Foreground Service notification
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Foreground service still runs cleanly even if notification display is declined
        viewModel.toggleMcpServer(context, true)
    }

    LaunchedEffect(Unit) {
        viewModel.initializeMcpConfig(context)
        viewModel.initializeMods(context)
    }

    LaunchedEffect(uiState.statusNotice) {
        val message = uiState.statusNotice
        if (message != null) {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
            viewModel.clearNotice()
        }
    }

    BackHandler(
        enabled = uiState.isDrawerExpanded ||
            uiState.showAddPrimitiveSheet ||
            uiState.showFileSheet ||
            uiState.showMcpDialog ||
            uiState.renameTarget != null ||
            uiState.parentTarget != null ||
            uiState.activeEditOpBar != EditOpBarMode.NONE ||
            uiState.showSliceBar ||
            uiState.isEditMode
    ) {
        when {
            uiState.renameTarget != null -> viewModel.dismissRenameDialog()
            uiState.parentTarget != null -> viewModel.dismissParentDialog()
            uiState.showMcpDialog -> viewModel.dismissMcpDialog()
            uiState.showFileSheet -> viewModel.dismissFileSheet()
            uiState.showAddPrimitiveSheet -> viewModel.dismissAddPrimitiveSheet()
            uiState.activeEditOpBar != EditOpBarMode.NONE -> viewModel.dismissEditOpBar()
            uiState.showSliceBar -> viewModel.dismissSliceBar()
            uiState.isDrawerExpanded -> viewModel.setDrawerExpanded(false)
            uiState.isEditMode -> viewModel.selectWorkspaceMode(WorkspaceMode.OBJECT)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val isWideScreen = maxWidth >= 720.dp
        val expandedDrawerHeight = (maxHeight * 0.38f).coerceIn(220.dp, 360.dp)
        val maxDockHeight = (maxHeight - if (isLandscape) 96.dp else 210.dp).coerceIn(140.dp, 460.dp)
        val canEnterEditMode = uiState.scene.activeObject?.let {
            it.primitiveType.isMesh && !it.locked
        } == true
        val selectedMeshObjects = remember(uiState.scene.objects, uiState.scene.selectedIds) {
            uiState.scene.objects.filter { it.id in uiState.scene.selectedIds && it.primitiveType.isMesh }
        }

        // Sync Landscape Side Inspector state to WebGL HUD so Axis Gizmo never overlaps the inspector
        LaunchedEffect(isLandscape, uiState.isDrawerExpanded, uiState.isEngineReady) {
            if (uiState.isEngineReady) {
                viewModel.notifySideInspectorOpen(isLandscape && uiState.isDrawerExpanded)
            }
        }

        // Full-bleed offline 3D Viewport (retained seamlessly across Portrait <-> Landscape)
        ViewportCanvas(
            controller = viewModel.webViewController,
            isEngineReady = uiState.isEngineReady,
            modifier = Modifier.fillMaxSize()
        )

        // Top Floating Studio Header + Contextual Edit Mode Selection Bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 980.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            StudioTopBar(
                workspaceMode = uiState.workspaceMode,
                canEnterEditMode = canEnterEditMode,
                shadingMode = uiState.scene.shadingMode,
                canUndo = uiState.canUndo,
                canRedo = uiState.canRedo,
                undoCount = uiState.undoCount,
                isFileBusy = uiState.isFileBusy,
                isMcpRunning = uiState.mcpServerState.isRunning,
                onSelectMode = viewModel::selectWorkspaceMode,
                onSelectShading = viewModel::setShadingMode,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onFileMenuClick = viewModel::openFileSheet,
                onMcpStatusClick = viewModel::openMcpDialog,
                onAddPrimitiveClick = viewModel::openAddPrimitiveSheet
            )

            AnimatedVisibility(
                visible = uiState.isEditMode,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 }
            ) {
                EditSelectionModeBar(
                    selectionMode = uiState.scene.editState.selectionMode,
                    shadeSmooth = uiState.scene.editState.shadeSmooth,
                    selectedCount = uiState.scene.editState.selectedIndices.size,
                    onSelectMode = viewModel::setSelectionMode,
                    onSelectAll = viewModel::selectAllEditElements,
                    onSelectByNormal = viewModel::selectFacesByNormal,
                    onToggleShadeSmooth = viewModel::toggleShadeSmooth,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }

        // Left Floating Tool Dock (adapts cleanly between Portrait & Landscape, Object & Edit Mode)
        LeftToolDock(
            isEditMode = uiState.isEditMode,
            activeTool = uiState.scene.transformTool,
            activeEditOpBar = uiState.activeEditOpBar,
            axisConstraint = uiState.scene.axisConstraint,
            snapEnabled = uiState.scene.snapEnabled,
            multiSelectEnabled = uiState.scene.multiSelectEnabled,
            selectedCount = if (uiState.isEditMode) {
                uiState.scene.editState.selectedIndices.size
            } else {
                uiState.scene.selectedIds.size
            },
            onSelectTool = viewModel::setTransformTool,
            onSelectAxis = viewModel::setAxisConstraint,
            onToggleSnap = viewModel::toggleSnap,
            onToggleMultiSelect = viewModel::toggleMultiSelect,
            onExtrudeClick = { viewModel.toggleEditOpBar(EditOpBarMode.EXTRUDE) },
            onInsetClick = { viewModel.toggleEditOpBar(EditOpBarMode.INSET) },
            onSubdivideClick = viewModel::applySubdivide,
            onLoopCutClick = { viewModel.toggleEditOpBar(EditOpBarMode.LOOP_CUT) },
            onKnifeClick = { viewModel.toggleEditOpBar(EditOpBarMode.KNIFE_SPLIT) },
            onSeparateClick = { viewModel.separateEditSelection("by_selection") },
            onMergeClick = viewModel::applyMergeVertices,
            onMergeByDistanceClick = { viewModel.toggleEditOpBar(EditOpBarMode.MERGE_BY_DISTANCE) },
            onDeleteEditClick = viewModel::applyDeleteEditSelection,
            maxDockHeight = maxDockHeight,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .displayCutoutPadding()
                .padding(
                    start = 10.dp,
                    top = if (isLandscape) {
                        if (uiState.isEditMode) 96.dp else 56.dp
                    } else {
                        if (uiState.isEditMode) 48.dp else 0.dp
                    },
                    bottom = if (!isLandscape && uiState.isDrawerExpanded) 120.dp else 14.dp
                )
        )

        // Toggleable Performance HUD Overlay (FPS, Verts/Edges/Faces, Draw Calls, Active Mods)
        AnimatedVisibility(
            visible = uiState.showPerfHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(
                    start = 72.dp,
                    top = if (uiState.isEditMode) 114.dp else 66.dp
                )
        ) {
            PerformanceHudOverlay(
                metrics = uiState.performanceMetrics,
                simulationState = uiState.simulationState
            )
        }

        // Right Floating Camera Controls positioned below the 3D Navigation Axis Gizmo
        val rightCameraEndPadding = when {
            isLandscape && uiState.isDrawerExpanded -> 334.dp
            isLandscape -> 74.dp
            else -> 12.dp
        }
        val rightCameraTopPadding = when {
            isLandscape && uiState.isEditMode -> 184.dp
            isLandscape -> 148.dp
            uiState.isEditMode -> 248.dp
            else -> 206.dp
        }

        RightCameraControls(
            cameraProjection = uiState.scene.cameraProjection,
            isLandscape = isLandscape,
            onToggleProjection = viewModel::toggleCameraProjection,
            onSelectPreset = viewModel::setCameraPreset,
            onFrameSelected = viewModel::frameSelected,
            onResetCamera = viewModel::resetCamera,
            onToggleOrientation = {
                val activity = context.findActivity()
                if (activity != null) {
                    activity.requestedOrientation = if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .displayCutoutPadding()
                .padding(top = rightCameraTopPadding, end = rightCameraEndPadding)
        )

        if (isLandscape) {
            // Landscape: Bottom-left floating HUD + Edit Operation bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 74.dp, bottom = 10.dp, end = if (uiState.isDrawerExpanded) 334.dp else 74.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.isEditMode && uiState.activeEditOpBar != EditOpBarMode.NONE,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    EditOperationParamBar(
                        mode = uiState.activeEditOpBar,
                        onApplyExtrude = viewModel::applyExtrude,
                        onApplyInset = viewModel::applyInset,
                        onPreviewLoopCut = viewModel::previewLoopCut,
                        onApplyLoopCut = viewModel::applyLoopCut,
                        onApplyKnifeSplit = viewModel::applyKnifeSplit,
                        onSeparateSelection = { viewModel.separateEditSelection("by_selection") },
                        onApplyMergeByDistance = viewModel::applyMergeByDistance,
                        onDismiss = viewModel::dismissEditOpBar
                    )
                }

                AnimatedVisibility(
                    visible = !uiState.isEditMode && uiState.showSliceBar && selectedMeshObjects.size == 1,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    BisectSliceParamBar(
                        targetObjectName = selectedMeshObjects.firstOrNull()?.name ?: "Mesh",
                        onApplyBisect = viewModel::applyBisectObject,
                        onDismiss = viewModel::dismissSliceBar
                    )
                }

                AnimatedVisibility(
                    visible = !uiState.isEditMode && !uiState.showSliceBar && selectedMeshObjects.isNotEmpty(),
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    ObjectMeshOpsStrip(
                        selectedMeshCount = selectedMeshObjects.size,
                        onJoinSelected = viewModel::joinSelectedObjects,
                        onBooleanSelected = viewModel::booleanSelectedObjects,
                        onOpenSliceBar = viewModel::toggleSliceBar,
                        onSeparateLooseParts = { viewModel.separateEditSelection("by_loose_parts") }
                    )
                }

                TimelineBar(
                    timeline = uiState.scene.animation,
                    vfxTriggerFrames = uiState.scene.vfx.vfxTriggerFrames,
                    hasActiveObject = uiState.scene.activeObjectId != null,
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ViewportStatsBadge(
                        cameraLabel = uiState.scene.activeCameraLabel,
                        objectCount = uiState.scene.objects.size,
                        triangleCount = uiState.scene.triangleCount,
                        activeObjectName = uiState.scene.activeObject?.name,
                        editState = uiState.scene.editState
                    )

                    SimulationAndPerfBar(
                        simulationState = uiState.simulationState,
                        showPerfHud = uiState.showPerfHud,
                        fps = uiState.performanceMetrics.fps,
                        onToggleSimulation = viewModel::toggleSimulationRunning,
                        onResetSimulation = viewModel::resetSimulation,
                        onTogglePerfHud = viewModel::togglePerfHud
                    )
                }
            }

            // Landscape: Collapsible Right-Side Inspector Pane (Outliner / Properties / Material / Mod Tools / Mods)
            StudioBottomDrawer(
                scene = uiState.scene,
                isExpanded = uiState.isDrawerExpanded,
                activeTab = uiState.activeInspectorTab,
                maxExpandedHeight = expandedDrawerHeight,
                isLandscapeSidePane = true,
                onToggleExpanded = viewModel::toggleDrawerExpanded,
                onSelectTab = { tab -> viewModel.selectInspectorTab(tab, expandIfCollapsed = true) },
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
                onTransformChange = viewModel::updateObjectTransform,
                onResetTransform = viewModel::resetActiveTransform,
                onColorSelected = viewModel::setObjectColor,
                onSnapStepSelected = viewModel::setSnapStep,
                onToggleShadeSmooth = viewModel::toggleShadeSmooth,
                onTransformEditSelection = viewModel::transformEditSelection,
                onSelectByNormal = viewModel::selectFacesByNormal,
                onUpdateMaterial = viewModel::updateMaterial,
                onApplyModMaterialPreset = viewModel::applyModMaterialPreset,
                onUpdateLight = viewModel::updateLight,
                onUpdateStudioLight = viewModel::setStudioLight,
                onSwitchToMaterialPreview = { viewModel.setShadingMode(ShadingMode.MATERIAL_PREVIEW) },
                installedMods = uiState.installedMods,
                modLogs = uiState.modLogs,
                modMaterialPresets = uiState.modMaterialPresets,
                modControlValues = uiState.modControlValues,
                onToggleMod = { modId, enabled -> viewModel.toggleMod(context, modId, enabled) },
                onImportModClick = {
                    importModLauncher.launch(
                        arrayOf("application/zip", "application/octet-stream", "*/*")
                    )
                },
                onDeleteExternalMod = { modId -> viewModel.deleteExternalMod(context, modId) },
                onClearModLogs = viewModel::clearModLogs,
                onDispatchModAction = viewModel::dispatchModAction,
                videoExportProgress = uiState.videoExportProgress,
                isFileBusy = uiState.isFileBusy,
                onExportAnimatedGlb = { exportGlbLauncher.launch("animation.glb") },
                onExportMp4 = { res ->
                    pendingMp4Resolution = res
                    exportMp4Launcher.launch("meshforge_${res.wireName}.mp4")
                },
                onApplyMotionPreset = viewModel::applyQuickMotionPreset,
                onSpawnVfxPreset = viewModel::spawnVfxPreset,
                onUpdateVfxLayerTrigger = viewModel::updateVfxLayerTriggerFrame,
                onRemoveVfxLayer = viewModel::removeVfxLayer,
                onSeekFrame = viewModel::seekTimelineFrame,
                onUpdatePostProcessing = viewModel::updatePostProcessing,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .statusBarsPadding()
                    .padding(top = if (uiState.isEditMode) 104.dp else 62.dp)
            )
        } else {
            // Portrait: Bottom HUD Stats Badge + Floating Edit Op Bar + Collapsible Bottom Drawer
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = if (isWideScreen) 640.dp else maxWidth),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.isEditMode && uiState.activeEditOpBar != EditOpBarMode.NONE,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    EditOperationParamBar(
                        mode = uiState.activeEditOpBar,
                        onApplyExtrude = viewModel::applyExtrude,
                        onApplyInset = viewModel::applyInset,
                        onPreviewLoopCut = viewModel::previewLoopCut,
                        onApplyLoopCut = viewModel::applyLoopCut,
                        onApplyKnifeSplit = viewModel::applyKnifeSplit,
                        onSeparateSelection = { viewModel.separateEditSelection("by_selection") },
                        onApplyMergeByDistance = viewModel::applyMergeByDistance,
                        onDismiss = viewModel::dismissEditOpBar
                    )
                }

                AnimatedVisibility(
                    visible = !uiState.isEditMode && uiState.showSliceBar && selectedMeshObjects.size == 1,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    BisectSliceParamBar(
                        targetObjectName = selectedMeshObjects.firstOrNull()?.name ?: "Mesh",
                        onApplyBisect = viewModel::applyBisectObject,
                        onDismiss = viewModel::dismissSliceBar
                    )
                }

                AnimatedVisibility(
                    visible = !uiState.isEditMode && !uiState.showSliceBar && selectedMeshObjects.isNotEmpty() && !uiState.isDrawerExpanded,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    ObjectMeshOpsStrip(
                        selectedMeshCount = selectedMeshObjects.size,
                        onJoinSelected = viewModel::joinSelectedObjects,
                        onBooleanSelected = viewModel::booleanSelectedObjects,
                        onOpenSliceBar = viewModel::toggleSliceBar,
                        onSeparateLooseParts = { viewModel.separateEditSelection("by_loose_parts") },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (!uiState.isDrawerExpanded) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        SimulationAndPerfBar(
                            simulationState = uiState.simulationState,
                            showPerfHud = uiState.showPerfHud,
                            fps = uiState.performanceMetrics.fps,
                            onToggleSimulation = viewModel::toggleSimulationRunning,
                            onResetSimulation = viewModel::resetSimulation,
                            onTogglePerfHud = viewModel::togglePerfHud
                        )
                        ViewportStatsBadge(
                            cameraLabel = uiState.scene.activeCameraLabel,
                            objectCount = uiState.scene.objects.size,
                            triangleCount = uiState.scene.triangleCount,
                            activeObjectName = uiState.scene.activeObject?.name,
                            editState = uiState.scene.editState
                        )
                    }
                }

                TimelineBar(
                    timeline = uiState.scene.animation,
                    vfxTriggerFrames = uiState.scene.vfx.vfxTriggerFrames,
                    hasActiveObject = uiState.scene.activeObjectId != null,
                    isExpanded = uiState.isTimelineExpanded,
                    onToggleExpanded = viewModel::toggleTimelineExpanded,
                    onTogglePlayPause = viewModel::toggleTimelinePlayPause,
                    onStopAndRewind = viewModel::stopAndRewindTimeline,
                    onToggleLoop = viewModel::toggleTimelineLoop,
                    onSeekFrame = viewModel::seekTimelineFrame,
                    onSetFps = viewModel::setTimelineFps,
                    onSetEndFrame = viewModel::setTimelineEndFrame,
                    onToggleKeyframe = viewModel::toggleKeyframeAtCurrentFrame,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )

                StudioBottomDrawer(
                    scene = uiState.scene,
                    isExpanded = uiState.isDrawerExpanded,
                    activeTab = uiState.activeInspectorTab,
                    maxExpandedHeight = expandedDrawerHeight,
                    isLandscapeSidePane = false,
                    onToggleExpanded = viewModel::toggleDrawerExpanded,
                    onSelectTab = { tab -> viewModel.selectInspectorTab(tab, expandIfCollapsed = true) },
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
                    onTransformChange = viewModel::updateObjectTransform,
                    onResetTransform = viewModel::resetActiveTransform,
                    onColorSelected = viewModel::setObjectColor,
                    onSnapStepSelected = viewModel::setSnapStep,
                    onToggleShadeSmooth = viewModel::toggleShadeSmooth,
                    onTransformEditSelection = viewModel::transformEditSelection,
                    onSelectByNormal = viewModel::selectFacesByNormal,
                    onUpdateMaterial = viewModel::updateMaterial,
                    onApplyModMaterialPreset = viewModel::applyModMaterialPreset,
                    onUpdateLight = viewModel::updateLight,
                    onUpdateStudioLight = viewModel::setStudioLight,
                    onSwitchToMaterialPreview = { viewModel.setShadingMode(ShadingMode.MATERIAL_PREVIEW) },
                    installedMods = uiState.installedMods,
                    modLogs = uiState.modLogs,
                    modMaterialPresets = uiState.modMaterialPresets,
                    modControlValues = uiState.modControlValues,
                    onToggleMod = { modId, enabled -> viewModel.toggleMod(context, modId, enabled) },
                    onImportModClick = {
                        importModLauncher.launch(
                            arrayOf("application/zip", "application/octet-stream", "*/*")
                        )
                    },
                    onDeleteExternalMod = { modId -> viewModel.deleteExternalMod(context, modId) },
                    onClearModLogs = viewModel::clearModLogs,
                    onDispatchModAction = viewModel::dispatchModAction,
                    videoExportProgress = uiState.videoExportProgress,
                    isFileBusy = uiState.isFileBusy,
                    onExportAnimatedGlb = { exportGlbLauncher.launch("animation.glb") },
                    onExportMp4 = { res ->
                        pendingMp4Resolution = res
                        exportMp4Launcher.launch("meshforge_${res.wireName}.mp4")
                    },
                    onApplyMotionPreset = viewModel::applyQuickMotionPreset,
                    onSpawnVfxPreset = viewModel::spawnVfxPreset,
                    onUpdateVfxLayerTrigger = viewModel::updateVfxLayerTriggerFrame,
                    onRemoveVfxLayer = viewModel::removeVfxLayer,
                    onSeekFrame = viewModel::seekTimelineFrame,
                    onUpdatePostProcessing = viewModel::updatePostProcessing
                )
            }
        }

        // Floating MP4 Render Progress Pill
        AnimatedVisibility(
            visible = uiState.videoExportProgress.active,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            val prog = uiState.videoExportProgress
            val fraction = (prog.currentFrame.toFloat() / prog.totalFrames.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Surface(
                color = PanelDarkTranslucent,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 210.dp, max = 280.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = prog.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioCyan
                    )
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = BlenderOrange,
                        trackColor = PanelDark
                    )
                }
            }
        }

        // Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = if (uiState.isEditMode) 144.dp else 94.dp,
                    start = 20.dp,
                    end = 20.dp
                )
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = PanelDark,
                contentColor = TextPrimary,
                actionColor = BlenderOrange
            )
        }
    }

    if (uiState.showAddPrimitiveSheet) {
        AddPrimitiveSheet(
            onDismiss = viewModel::dismissAddPrimitiveSheet,
            onAddPrimitive = viewModel::addPrimitive,
            onAddLight = viewModel::addLight
        )
    }

    if (uiState.showFileSheet) {
        ProjectFileSheet(
            onDismiss = viewModel::dismissFileSheet,
            onSavePblend = { savePblendLauncher.launch("scene.pblend") },
            onLoadPblend = {
                loadPblendLauncher.launch(
                    arrayOf("application/json", "application/octet-stream", "*/*")
                )
            },
            onExportGlb = { exportGlbLauncher.launch("model.glb") },
            onExportObj = { exportObjLauncher.launch("model.obj") },
            onExportMp4 = {
                pendingMp4Resolution = VideoResolution.HD_720P
                exportMp4Launcher.launch("meshforge_720p.mp4")
            },
            onImport3D = { import3DLauncher.launch(arrayOf("*/*")) }
        )
    }

    uiState.renameTarget?.let { target ->
        RenameObjectDialog(
            target = target,
            onDismiss = viewModel::dismissRenameDialog,
            onConfirm = { newName -> viewModel.renameObject(target.id, newName) }
        )
    }

    uiState.parentTarget?.let { target ->
        ParentPickerDialog(
            target = target,
            allObjects = uiState.scene.objects,
            onDismiss = viewModel::dismissParentDialog,
            onSelectParent = { parentId -> viewModel.setParent(target.id, parentId) }
        )
    }

    if (uiState.showMcpDialog) {
        McpConsoleSheet(
            serverState = uiState.mcpServerState,
            logs = uiState.mcpLogs,
            tools = uiState.registeredMcpTools,
            exportedFiles = uiState.exportedFiles,
            onResolveExportDownloadUrl = viewModel::buildExportDownloadUrl,
            onSaveExportToPhone = { entry ->
                pendingExportSaveId = entry.exportId
                saveManagedExportLauncher.launch(entry.filename)
            },
            onShareExport = { entry -> viewModel.shareExportedFile(context, entry) },
            onClearAllExports = { viewModel.clearAllExports(context) },
            onToggleServer = { enable ->
                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.toggleMcpServer(context, true)
                    }
                } else {
                    viewModel.toggleMcpServer(context, enable)
                }
            },
            onSelectBindMode = { mode -> viewModel.setMcpBindMode(context, mode) },
            onToggleRequireAuth = { required -> viewModel.setMcpRequireAuth(context, required) },
            onRegenerateToken = { viewModel.regenerateMcpToken(context) },
            onRefreshIp = viewModel::refreshLocalWifiIp,
            onClearLogs = viewModel::clearMcpLogs,
            onCopiedMessage = viewModel::showNotice,
            onDismiss = viewModel::dismissMcpDialog
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
