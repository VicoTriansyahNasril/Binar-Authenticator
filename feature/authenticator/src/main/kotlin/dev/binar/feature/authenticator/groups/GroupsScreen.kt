package dev.binar.feature.authenticator.groups

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.binar.core.database.repository.GroupError
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarIconButton
import dev.binar.core.designsystem.component.BinarTextField
import dev.binar.core.designsystem.component.GroupCard
import dev.binar.core.designsystem.component.InlineError
import dev.binar.core.designsystem.component.RowDivider
import dev.binar.core.designsystem.component.ScreenTopBar
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.core.model.GroupLimits
import dev.binar.feature.authenticator.R
import kotlin.math.roundToInt

private val RowHeight = 56.dp

@Composable
internal fun GroupsRoute(onBack: () -> Unit, viewModel: GroupsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    GroupsScreen(
        rows = rows,
        error = error,
        onBack = onBack,
        onAdd = viewModel::add,
        onDraftChange = viewModel::clearError,
        onRemove = viewModel::remove,
        onReorder = viewModel::reorder,
    )
}

@Composable
private fun GroupsScreen(
    rows: List<GroupRow>?,
    error: GroupError?,
    onBack: () -> Unit,
    onAdd: (String, (Boolean) -> Unit) -> Unit,
    onDraftChange: () -> Unit,
    onRemove: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
) {
    val c = Binar.colors
    var draft by rememberSaveable { mutableStateOf("") }
    val submit = {
        val name = draft
        onAdd(name) { created -> if (created) draft = "" }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.canvas)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        ScreenTopBar(stringResource(R.string.groups_title), onBack = onBack, backLabel = stringResource(R.string.edit_back))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.groups_intro),
                style = BinarType.Body13,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (rows != null) {
                if (rows.isEmpty()) {
                    GroupCard {
                        Text(
                            stringResource(R.string.groups_empty),
                            style = BinarType.Body14,
                            color = c.textMuted,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    ReorderableGroups(rows, onRemove, onReorder)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val label = stringResource(R.string.groups_new_label)
                    BinarTextField(
                        value = draft,
                        onValueChange = {
                            draft = it.take(GroupLimits.MAX_NAME_LENGTH + 8)
                            onDraftChange()
                        },
                        placeholder = stringResource(R.string.groups_new_hint),
                        containerColor = c.card,
                        isError = error != null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.weight(1f).semantics { contentDescription = label },
                    )
                    BinarButton(
                        stringResource(R.string.groups_add),
                        onClick = submit,
                        enabled = draft.isNotBlank(),
                        height = 48.dp,
                    )
                }
                if (error != null) {
                    InlineError(
                        stringResource(
                            when (error) {
                                GroupError.DuplicateName -> R.string.groups_error_duplicate
                                GroupError.NameTooLong -> R.string.groups_error_too_long
                                GroupError.BlankName, GroupError.Storage -> R.string.groups_error_storage
                            },
                        ),
                    )
                }
            }
            Text(
                stringResource(R.string.groups_note),
                style = BinarType.Caption12,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** Rows have one fixed height, so a drag of half a row swaps with the neighbour. */
@Composable
private fun ReorderableGroups(rows: List<GroupRow>, onRemove: (String) -> Unit, onReorder: (List<String>) -> Unit) {
    val c = Binar.colors
    val view = LocalView.current
    val rowPx = with(LocalDensity.current) { (RowHeight + 1.dp).toPx() }
    var order by remember { mutableStateOf(rows) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(rows) { if (draggingId == null) order = rows }

    fun move(id: String, by: Int) {
        val from = order.indexOfFirst { it.id == id }
        val to = (from + by).coerceIn(0, order.lastIndex)
        if (from < 0 || from == to) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    GroupCard {
        order.forEachIndexed { index, row ->
            val dragging = row.id == draggingId
            val moveUp = stringResource(R.string.accounts_reorder_a11y)
            Row(
                Modifier
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                    .then(if (dragging) Modifier.shadow(8.dp) else Modifier)
                    .background(c.card)
                    .fillMaxWidth()
                    .heightIn(min = RowHeight)
                    .padding(start = 12.dp, end = 8.dp)
                    .semantics(mergeDescendants = true) {
                        customActions = listOfNotNull(
                            CustomAccessibilityAction("$moveUp ↑") { move(row.id, -1); onReorder(order.map { it.id }); true }
                                .takeIf { index > 0 },
                            CustomAccessibilityAction("$moveUp ↓") { move(row.id, 1); onReorder(order.map { it.id }); true }
                                .takeIf { index < order.lastIndex },
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(28.dp, RowHeight)
                        .pointerInput(row.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingId = row.id
                                    dragOffset = 0f
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    val steps = (dragOffset / rowPx).roundToInt()
                                    if (steps != 0) {
                                        val before = order.indexOfFirst { it.id == row.id }
                                        move(row.id, steps)
                                        val moved = order.indexOfFirst { it.id == row.id } - before
                                        dragOffset -= moved * rowPx
                                    }
                                },
                                onDragEnd = {
                                    draggingId = null
                                    dragOffset = 0f
                                    onReorder(order.map { it.id })
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffset = 0f
                                },
                            )
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Icon(BinarIcons.DragHandle, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(18.dp))
                }
                Text(row.name, style = BinarType.Label14, color = c.textPrimary, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.groups_count, row.count), style = BinarType.Mono12, color = c.textMuted)
                BinarIconButton(
                    BinarIcons.Close,
                    stringResource(R.string.groups_remove, row.name),
                    onClick = { onRemove(row.id) },
                    tint = c.textMuted,
                    size = 40.dp,
                    iconSize = 16.dp,
                )
            }
            if (index < order.lastIndex) RowDivider()
        }
    }
}
