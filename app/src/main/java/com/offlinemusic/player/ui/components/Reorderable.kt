package com.offlinemusic.player.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Tracks which `LazyColumn` item (by its `key`) is being dragged and how far it has been
 * moved, so the owner can translate the row and swap list positions while the finger moves.
 */
@Stable
class ReorderDragState {
    var draggingKey: Any? by mutableStateOf<Any?>(null)
        internal set

    /** Vertical translation (px) applied to the dragged row so it follows the finger. */
    var dragOffsetY: Float by mutableFloatStateOf(0f)
        internal set

    val isDragging: Boolean get() = draggingKey != null

    internal fun start(key: Any) {
        draggingKey = key
        dragOffsetY = 0f
    }

    internal fun stop() {
        draggingKey = null
        dragOffsetY = 0f
    }
}

@Composable
fun rememberReorderDragState(): ReorderDragState = remember { ReorderDragState() }

/**
 * Long-press-to-reorder for one row of a `LazyColumn` whose items are declared with
 * `items(key = …)`. Apply to the row's own modifier (the thing that should visually move).
 *
 * How it works:
 *  1. A long press (with haptic tick) starts a drag and records the row's key.
 *  2. Every drag delta is added to [ReorderDragState.dragOffsetY]; the owner reads it in a
 *     `graphicsLayer` so the row follows the finger without re-laying out.
 *  3. When the dragged row's centre crosses a neighbouring item, [onMove] is called with
 *     both keys. The owner reorders its list; the LazyColumn re-lays out (the dragged row
 *     now sits in the neighbour's slot) and the translation is corrected by the slot
 *     difference so the row does not visually jump.
 *  4. Near the top/bottom edge the list auto-scrolls with the finger.
 *  5. Releasing calls [onDragStopped] so the owner can persist the final order.
 *
 * Rows that are not part of the reorderable set (e.g. header items) simply have a key the
 * owner doesn't recognise — [onMove] is still called and the owner can ignore it.
 */
fun Modifier.reorderDragHandle(
    state: ReorderDragState,
    key: Any,
    listState: LazyListState,
    scope: CoroutineScope,
    haptics: HapticFeedback,
    onMove: (fromKey: Any, toKey: Any) -> Unit,
    onDragStopped: () -> Unit
): Modifier = this.pointerInput(state, listState) {
    detectDragGesturesAfterLongPress(
        onDragStart = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            state.start(key)
        },
        onDragEnd = {
            state.stop()
            onDragStopped()
        },
        onDragCancel = {
            state.stop()
            onDragStopped()
        },
        onDrag = { change, dragAmount ->
            change.consume()
            state.dragOffsetY += dragAmount.y

            val layoutInfo = listState.layoutInfo
            val dragged = layoutInfo.visibleItemsInfo.firstOrNull { it.key == state.draggingKey }
                ?: return@detectDragGesturesAfterLongPress
            val fromKey = state.draggingKey ?: return@detectDragGesturesAfterLongPress

            val draggedCenter = dragged.offset + dragged.size / 2f + state.dragOffsetY
            val target = layoutInfo.visibleItemsInfo.firstOrNull {
                it.key != fromKey && draggedCenter >= it.offset && draggedCenter <= it.offset + it.size
            }

            if (target != null) {
                // Where the dragged row will sit after the swap: if the target is below, the
                // dragged row ends up in the target's slot shifted by the height difference.
                val targetIsBelow = target.offset > dragged.offset
                val newDraggedOffset = if (targetIsBelow) target.offset - dragged.size + target.size else target.offset
                val correction = dragged.offset - newDraggedOffset
                onMove(fromKey, target.key)
                state.dragOffsetY += correction
            } else {
                // Auto-scroll while the row is held past the viewport edges.
                val edge = 48.dp.toPx()
                val draggedTop = dragged.offset + state.dragOffsetY
                val draggedBottom = draggedTop + dragged.size
                val scrollBy = when {
                    draggedBottom > layoutInfo.viewportEndOffset - edge -> dragAmount.y
                    draggedTop < layoutInfo.viewportStartOffset + edge -> dragAmount.y
                    else -> 0f
                }
                if (scrollBy != 0f) scope.launch { listState.scrollBy(scrollBy) }
            }
        }
    )
}
