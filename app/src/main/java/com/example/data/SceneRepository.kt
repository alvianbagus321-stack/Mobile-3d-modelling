package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

/**
 * Reactive Single Source of Truth cache for the latest 3D SceneSnapshot
 * synchronized exclusively from SceneCommandBus responses and viewport events.
 */
class SceneRepository {
    private val _snapshot = MutableStateFlow(SceneSnapshot())
    val snapshot: StateFlow<SceneSnapshot> = _snapshot.asStateFlow()

    fun applyEngineState(stateJson: JSONObject) {
        _snapshot.update { current ->
            SceneSnapshot.fromEngineStateJson(stateJson, current)
        }
    }

    fun updateCameraMeta(projection: CameraProjection, label: String) {
        _snapshot.update { current ->
            current.copy(cameraProjection = projection, activeCameraLabel = label)
        }
    }

    fun updateAnimationTimeline(timelineJson: JSONObject) {
        _snapshot.update { current ->
            current.copy(animation = AnimationTimelineState.fromJson(timelineJson))
        }
    }
}
