package dev.binar.feature.authenticator.ui.reorder

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Long-press-and-drag reordering for a LazyColumn whose rows are keyed. Only rows that
 * [canDrag] accepts can be picked up, and a row only swaps with rows [canSwap] allows (e.g.
 * within the same section). A long press that ends without moving is reported to [onTap]
 * — the screen uses that to open the row's editor.
 */
class DragDropState internal constructor(
    val listState: LazyListState,
    private val scope: CoroutineScope,
    private val canDrag: (key: Any) -> Boolean,
    private val canSwap: (from: Any, to: Any) -> Boolean,
    private val onMove: (from: Any, to: Any) -> Unit,
    private val onDrop: (key: Any) -> Unit,
    private val onLongPressNoDrag: (key: Any) -> Unit,
    private val onDragStarted: () -> Unit,
) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    private var delta by mutableFloatStateOf(0f)
    private var initialOffset = 0
    private var totalTravel = 0f
    private var overscrollJob: Job? = null

    internal val previousKeyOffset = Animatable(0f)
    internal var previousKey by mutableStateOf<Any?>(null)
        private set

    private val draggingInfo: LazyListItemInfo?
        get() = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingKey }

    internal val draggingOffset: Float
        get() = draggingInfo?.let { initialOffset + delta - it.offset } ?: 0f

    internal fun start(offset: Offset) {
        val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { offset.y.toInt() in it.offset..(it.offset + it.size) }
            ?: return
        if (!canDrag(hit.key)) return
        draggingKey = hit.key
        initialOffset = hit.offset
        totalTravel = 0f
        onDragStarted()
    }

    internal fun drag(amount: Offset) {
        val info = draggingInfo ?: return
        delta += amount.y
        totalTravel += kotlin.math.abs(amount.y)
        val start = info.offset + draggingOffset
        val end = start + info.size
        val middle = start + (end - start) / 2f
        val target = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            middle.toInt() in item.offset..(item.offset + item.size) && item.key != info.key
        }
        if (target != null && canSwap(info.key, target.key)) {
            // Keep the viewport anchored when the first visible row is involved.
            if (target.index == listState.firstVisibleItemIndex || info.index == listState.firstVisibleItemIndex) {
                scope.launch { listState.scrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
            }
            onMove(info.key, target.key)
        } else {
            val overscroll = when {
                delta > 0 -> (end - listState.layoutInfo.viewportEndOffset).coerceAtLeast(0f)
                delta < 0 -> (start - listState.layoutInfo.viewportStartOffset).coerceAtMost(0f)
                else -> 0f
            }
            if (overscroll != 0f && overscrollJob?.isActive != true) {
                overscrollJob = scope.launch { listState.scrollBy(overscroll * 0.5f) }
            }
        }
    }

    internal fun end() {
        val key = draggingKey ?: return
        if (totalTravel < NO_DRAG_TRAVEL_PX) {
            onLongPressNoDrag(key)
        } else {
            onDrop(key)
        }
        previousKey = key
        val start = draggingOffset
        scope.launch {
            previousKeyOffset.snapTo(start)
            previousKeyOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 1f))
            previousKey = null
        }
        reset()
    }

    internal fun cancel() = reset()

    private fun reset() {
        draggingKey = null
        delta = 0f
        overscrollJob?.cancel()
    }

    private companion object {
        const val NO_DRAG_TRAVEL_PX = 12f
    }
}

@Composable
fun rememberDragDropState(
    listState: LazyListState,
    canDrag: (key: Any) -> Boolean,
    canSwap: (from: Any, to: Any) -> Boolean,
    onMove: (from: Any, to: Any) -> Unit,
    onDrop: (key: Any) -> Unit,
    onLongPressNoDrag: (key: Any) -> Unit = {},
    onDragStarted: () -> Unit = {},
): DragDropState {
    val scope = rememberCoroutineScope()
    val canDragState = rememberUpdatedState(canDrag)
    val canSwapState = rememberUpdatedState(canSwap)
    val moveState = rememberUpdatedState(onMove)
    val dropState = rememberUpdatedState(onDrop)
    val tapState = rememberUpdatedState(onLongPressNoDrag)
    val startState = rememberUpdatedState(onDragStarted)
    return remember(listState, scope) {
        DragDropState(
            listState,
            scope,
            canDrag = { canDragState.value(it) },
            canSwap = { a, b -> canSwapState.value(a, b) },
            onMove = { a, b -> moveState.value(a, b) },
            onDrop = { dropState.value(it) },
            onLongPressNoDrag = { tapState.value(it) },
            onDragStarted = { startState.value() },
        )
    }
}

/**
 * Put on the LazyColumn. Events are read in the Initial pass, i.e. before the rows see
 * them: rows keep their own tap / horizontal-swipe handling until the long-press timeout,
 * and once a long press is recognised every later event is consumed here, so the row's
 * click never fires and the list does not scroll while a row is being moved.
 */
fun Modifier.dragContainer(state: DragDropState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val notLongPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    ?: return@withTimeoutOrNull true
                if (!change.pressed || change.isConsumed) return@withTimeoutOrNull true
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
            }
            @Suppress("UNREACHABLE_CODE")
            true
        }
        if (notLongPress != null) return@awaitEachGesture

        state.start(down.position)
        val dragging = state.draggingKey != null
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                change.consume()
                if (dragging) state.end()
                return@awaitEachGesture
            }
            val delta = change.positionChange()
            change.consume()
            if (dragging) state.drag(Offset(0f, delta.y))
        }
        if (dragging) state.cancel()
    }
}

/** Put on each draggable row (inside `items { }`): lifts the dragged row, animates the rest. */
@Composable
fun LazyItemScope.DraggableItem(
    state: DragDropState,
    key: Any,
    modifier: Modifier = Modifier,
    content: @Composable (isDragging: Boolean) -> Unit,
) {
    val dragging = key == state.draggingKey
    val itemModifier = when {
        dragging -> Modifier.zIndex(1f).graphicsLayer { translationY = state.draggingOffset; scaleX = 1.02f; scaleY = 1.02f }
        key == state.previousKey -> Modifier.zIndex(1f).graphicsLayer { translationY = state.previousKeyOffset.value }
        else -> Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = androidx.compose.ui.unit.IntOffset.VisibilityThreshold))
    }
    androidx.compose.foundation.layout.Box(modifier.then(itemModifier)) { content(dragging) }
}
