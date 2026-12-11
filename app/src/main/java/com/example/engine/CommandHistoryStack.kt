package com.example.engine

import com.example.data.CommandHistoryEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe Command Pattern Undo/Redo stack owned by SceneCommandBus.
 * Supports at least 50 steps covering both Object Mode (add/delete/transform/hierarchy)
 * and Edit Mode (full EditableMesh vertex/face/smoothing snapshots).
 */
class CommandHistoryStack(
    private val maxSteps: Int = DEFAULT_MAX_STEPS
) {
    private val lock = Any()
    private val undoStack = ArrayDeque<CommandHistoryEntry>()
    private val redoStack = ArrayDeque<CommandHistoryEntry>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _undoCount = MutableStateFlow(0)
    val undoCount: StateFlow<Int> = _undoCount.asStateFlow()

    private val _redoCount = MutableStateFlow(0)
    val redoCount: StateFlow<Int> = _redoCount.asStateFlow()

    fun record(entry: CommandHistoryEntry) {
        synchronized(lock) {
            if (undoStack.size >= maxSteps) {
                undoStack.removeFirst()
            }
            undoStack.addLast(entry)
            redoStack.clear()
            publishStateLocked()
        }
    }

    fun popForUndo(): CommandHistoryEntry? = synchronized(lock) {
        if (undoStack.isEmpty()) return null
        val entry = undoStack.removeLast()
        redoStack.addLast(entry)
        publishStateLocked()
        entry
    }

    fun popForRedo(): CommandHistoryEntry? = synchronized(lock) {
        if (redoStack.isEmpty()) return null
        val entry = redoStack.removeLast()
        undoStack.addLast(entry)
        publishStateLocked()
        entry
    }

    fun clear() {
        synchronized(lock) {
            undoStack.clear()
            redoStack.clear()
            publishStateLocked()
        }
    }

    private fun publishStateLocked() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        _undoCount.value = undoStack.size
        _redoCount.value = redoStack.size
    }

    companion object {
        const val DEFAULT_MAX_STEPS = 50
    }
}
