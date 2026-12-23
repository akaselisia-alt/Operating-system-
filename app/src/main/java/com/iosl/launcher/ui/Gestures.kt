package com.iosl.launcher.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/**
 * Tap + long-press + drag in one handler.
 * - normal mode: long-press fires [onLongPress]; moving the finger afterwards starts a drag.
 * - edit mode: a plain drag starts immediately (as on iOS while icons jiggle).
 */
fun Modifier.iconGestures(
    key: Any,
    editMode: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDragStart: (downPosition: Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (cancelled: Boolean) -> Unit,
): Modifier = this.pointerInput(key, editMode) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var dragFrom: PointerInputChange? = null
        var gotLong = false
        if (editMode) {
            dragFrom = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
        } else {
            val lp = awaitLongPressOrCancellation(down.id)
            if (lp != null) {
                gotLong = true
                onLongPress()
                dragFrom = awaitTouchSlopOrCancellation(lp.id) { change, _ -> change.consume() }
            }
        }
        if (dragFrom != null) {
            onDragStart(down.position)
            val ok = drag(dragFrom.id) { change ->
                val d = change.positionChange()
                if (d != Offset.Zero) { change.consume(); onDrag(d) }
            }
            onDragEnd(!ok)
        } else if (!gotLong) {
            val last = currentEvent.changes.firstOrNull { it.id == down.id }
            if (last != null && !last.pressed && !last.isConsumed) onTap()
        }
    }
}
