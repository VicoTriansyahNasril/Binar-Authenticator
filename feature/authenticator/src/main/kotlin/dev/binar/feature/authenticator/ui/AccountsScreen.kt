package dev.binar.feature.authenticator.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarChip
import dev.binar.core.designsystem.component.BinarIconButton
import dev.binar.core.designsystem.component.BinarLogoTile
import dev.binar.core.designsystem.component.BinarTextField
import dev.binar.core.designsystem.component.BinarToastHost
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.CalloutTone
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.rememberEpochTicker
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.feature.authenticator.R
import dev.binar.feature.authenticator.navigation.ACCOUNT_ADDED_RESULT_KEY
import dev.binar.feature.authenticator.navigation.DELETE_REQUEST_RESULT_KEY
import dev.binar.feature.authenticator.navigation.SAVED_RESULT_KEY
import dev.binar.feature.authenticator.ui.reorder.DraggableItem
import dev.binar.feature.authenticator.ui.reorder.dragContainer
import dev.binar.feature.authenticator.ui.reorder.rememberDragDropState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Key of one account row in the lazy list; rows only swap within their own section.
 * Lazy keys must be Bundle-able, so the pair is encoded as a String.
 */
private data class RowKey(val section: String, val id: String) {
    fun encode(): String = "$PREFIX$section|$id"

    companion object {
        private const val PREFIX = "acc|"
        fun decode(key: Any?): RowKey? {
            if (key !is String || !key.startsWith(PREFIX)) return null
            val rest = key.removePrefix(PREFIX)
            val split = rest.indexOf('|')
            return if (split < 0) null else RowKey(rest.substring(0, split), rest.substring(split + 1))
        }
    }
}

@Composable
internal fun AccountsRoute(
    savedStateHandle: SavedStateHandle,
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGroups: () -> Unit,
    onEditAccount: (String) -> Unit,
    onRestoreBackup: () -> Unit,
    onLockNow: () -> Unit,
    onExit: () -> Unit,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val toasts = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is AccountsEffect.Copied -> launch {
                        toasts.currentSnackbarData?.dismiss()
                        toasts.showSnackbar(context.getString(R.string.accounts_copied, effect.issuer, effect.clearAfterSeconds))
                    }
                    is AccountsEffect.Deleted -> launch {
                        toasts.currentSnackbarData?.dismiss()
                        // "Setelah terhapus, ada 5 detik untuk Urungkan."
                        val dismiss = launch {
                            delay(UNDO_WINDOW_MS)
                            toasts.currentSnackbarData?.dismiss()
                        }
                        val result = toasts.showSnackbar(
                            message = context.getString(R.string.accounts_deleted, effect.label),
                            actionLabel = context.getString(R.string.accounts_undo),
                            duration = SnackbarDuration.Indefinite,
                        )
                        dismiss.cancel()
                        if (result == SnackbarResult.ActionPerformed) viewModel.onIntent(AccountsIntent.UndoDelete)
                    }
                    AccountsEffect.Purged -> launch { toasts.showSnackbar(context.getString(R.string.accounts_purged)) }
                    is AccountsEffect.Failed -> launch {
                        toasts.showSnackbar(
                            context.getString(
                                when (effect.reason) {
                                    FailureReason.Keystore -> R.string.accounts_error_keystore
                                    FailureReason.Storage -> R.string.accounts_error_storage
                                    FailureReason.Clipboard -> R.string.accounts_error_clipboard
                                    FailureReason.Generic -> R.string.accounts_error_generic
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    // One-shot results from other screens.
    LaunchedEffect(savedStateHandle) {
        launch {
            savedStateHandle.getStateFlow<String?>(ACCOUNT_ADDED_RESULT_KEY, null).collect { label ->
                if (label != null) {
                    savedStateHandle[ACCOUNT_ADDED_RESULT_KEY] = null
                    toasts.showSnackbar(context.getString(R.string.accounts_added, label))
                }
            }
        }
        launch {
            savedStateHandle.getStateFlow<String?>(DELETE_REQUEST_RESULT_KEY, null).collect { id ->
                if (id != null) {
                    savedStateHandle[DELETE_REQUEST_RESULT_KEY] = null
                    viewModel.onIntent(AccountsIntent.Delete(id))
                }
            }
        }
        launch {
            savedStateHandle.getStateFlow(SAVED_RESULT_KEY, false).collect { saved ->
                if (saved) {
                    savedStateHandle[SAVED_RESULT_KEY] = false
                    toasts.showSnackbar(context.getString(R.string.accounts_saved))
                }
            }
        }
    }

    LightStatusBarIcons()

    val ready = state as? AccountsUiState.Ready
    when {
        ready != null && ready.totalCount == 0 && ready.unreadableCount > 0 && !ready.loadFailed ->
            KeystoreErrorPage(
                unreadable = ready.unreadableCount,
                onBack = onExit,
                onRestore = onRestoreBackup,
                onRetry = { viewModel.onIntent(AccountsIntent.Retry) },
            )
        else -> AccountsScreen(
            state = state,
            toasts = toasts,
            onIntent = viewModel::onIntent,
            onScanQr = onScanQr,
            onManualEntry = onManualEntry,
            onOpenSettings = onOpenSettings,
            onOpenGroups = onOpenGroups,
            onEditAccount = onEditAccount,
            onRestoreBackup = onRestoreBackup,
            onLockNow = onLockNow,
        )
    }
}

@Composable
internal fun AccountsScreen(
    state: AccountsUiState,
    toasts: SnackbarHostState,
    onIntent: (AccountsIntent) -> Unit,
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGroups: () -> Unit,
    onEditAccount: (String) -> Unit,
    onRestoreBackup: () -> Unit,
    onLockNow: () -> Unit,
) {
    val c = Binar.colors
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var sortOpen by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val ready = state as? AccountsUiState.Ready
    val hasAccounts = (ready?.totalCount ?: 0) > 0

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        onIntent(AccountsIntent.QueryChanged(""))
    }

    Box(Modifier.fillMaxSize().background(c.header)) {
        Column(Modifier.fillMaxSize()) {
            Header(
                total = ready?.totalCount ?: 0,
                showSearch = hasAccounts,
                showLock = hasAccounts && ready?.appLockEnabled == true,
                searchOpen = searchOpen,
                onToggleSearch = {
                    searchOpen = !searchOpen
                    if (!searchOpen) onIntent(AccountsIntent.QueryChanged(""))
                },
                onLockNow = onLockNow,
                onOpenSettings = onOpenSettings,
            )
            if (searchOpen && hasAccounts) {
                SearchField(query = ready?.query.orEmpty(), onQueryChange = { onIntent(AccountsIntent.QueryChanged(it)) })
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(BinarShapes.ContentSheet)
                    .background(c.canvas),
            ) {
                when {
                    ready == null -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = c.accent)
                    ready.totalCount == 0 && !ready.loadFailed -> EmptyContent(onScanQr, onManualEntry, onRestoreBackup)
                    else -> AccountList(
                        state = ready,
                        onIntent = onIntent,
                        onOpenSort = { sortOpen = true },
                        onEditAccount = onEditAccount,
                        onRequestDelete = { deleteTarget = it },
                    )
                }
            }
        }

        BinarToastHost(
            data = toasts.currentSnackbarData,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (hasAccounts) 92.dp else 24.dp),
        )

        if (hasAccounts) {
            BinarButton(
                text = stringResource(R.string.accounts_add),
                onClick = onScanQr,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 16.dp, bottom = 24.dp),
            )
        }
    }

    if (sortOpen && ready != null) {
        SortSheet(
            state = ready,
            onIntent = onIntent,
            onManageGroups = {
                sortOpen = false
                onOpenGroups()
            },
            onDismiss = { sortOpen = false },
        )
    }

    val target = deleteTarget?.let { id -> ready?.sections?.flatMap { it.items }?.firstOrNull { it.id == id } }
    if (target != null) {
        DeleteAccountSheet(
            issuer = target.issuer,
            accountName = target.accountName,
            onConfirmed = {
                deleteTarget = null
                onIntent(AccountsIntent.Delete(target.id))
            },
            onDismiss = { deleteTarget = null },
        )
    } else if (deleteTarget != null && ready != null) {
        deleteTarget = null
    }
}

@Composable
private fun Header(
    total: Int,
    showSearch: Boolean,
    showLock: Boolean,
    searchOpen: Boolean,
    onToggleSearch: () -> Unit,
    onLockNow: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = Binar.colors
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 8.dp, top = 18.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BinarLogoTile(
            size = 32.dp,
            markSize = 22.dp,
            cornerRadius = 9.dp,
            background = c.headerTile,
            stroke = c.headerTileMark,
        )
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(
                stringResource(R.string.accounts_title),
                style = BinarType.Title18,
                color = c.onHeader,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.accounts_subtitle, total), style = BinarType.Caption12, color = c.onHeaderMuted, maxLines = 1)
        }
        if (showSearch) {
            BinarIconButton(
                BinarIcons.Search,
                stringResource(R.string.accounts_search),
                onToggleSearch,
                tint = c.headerIcon,
                background = if (searchOpen) c.headerActive else androidx.compose.ui.graphics.Color.Transparent,
            )
        }
        if (showLock) BinarIconButton(BinarIcons.Lock, stringResource(R.string.accounts_lock_now), onLockNow, tint = c.headerIcon)
        BinarIconButton(BinarIcons.Settings, stringResource(R.string.accounts_settings), onOpenSettings, tint = c.headerIcon)
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val c = Binar.colors
    val focus = remember { FocusRequester() }
    // Text lives in the UI so typing never round-trips through an async flow.
    var text by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val label = stringResource(R.string.accounts_search_label)
    BinarTextField(
        value = text,
        onValueChange = {
            text = it
            onQueryChange(it)
        },
        placeholder = stringResource(R.string.accounts_search_hint),
        height = 44.dp,
        containerColor = c.searchField,
        borderColor = c.searchFieldBorder,
        textColor = c.onHeader,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .focusRequester(focus)
            .semantics { contentDescription = label },
    )
}

@Composable
private fun AccountList(
    state: AccountsUiState.Ready,
    onIntent: (AccountsIntent) -> Unit,
    onOpenSort: () -> Unit,
    onEditAccount: (String) -> Unit,
    onRequestDelete: (String) -> Unit,
) {
    val c = Binar.colors
    val view = LocalView.current
    val now = rememberEpochTicker()
    val listState = rememberLazyListState()

    // While a row is being dragged the list shows this local copy; otherwise it mirrors the state.
    var sections by remember { mutableStateOf(state.sections) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(state.sections) { if (!dragging) sections = state.sections }

    var openRow by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(revealed) {
        if (revealed.isNotEmpty()) {
            delay(REVEAL_MS)
            revealed = emptySet()
        }
    }

    val dragState = rememberDragDropState(
        listState = listState,
        canDrag = { raw ->
            val key = RowKey.decode(raw) ?: return@rememberDragDropState false
            if (!state.canReorder) {
                // Long press without manual sorting simply opens the editor.
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onEditAccount(key.id)
                false
            } else {
                true
            }
        },
        canSwap = { a, b -> RowKey.decode(a)?.section?.let { it == RowKey.decode(b)?.section } == true },
        onMove = { a, b ->
            val from = RowKey.decode(a) ?: return@rememberDragDropState
            val to = RowKey.decode(b) ?: return@rememberDragDropState
            sections = sections.map { section ->
                if (section.key != from.section) return@map section
                val items = section.items.toMutableList()
                val fromIndex = items.indexOfFirst { it.id == from.id }
                val toIndex = items.indexOfFirst { it.id == to.id }
                if (fromIndex < 0 || toIndex < 0) return@map section
                items.add(toIndex, items.removeAt(fromIndex))
                section.copy(items = items)
            }
        },
        onDrop = { raw ->
            dragging = false
            val key = RowKey.decode(raw) ?: return@rememberDragDropState
            sections.firstOrNull { it.key == key.section }?.let { section ->
                onIntent(AccountsIntent.Reorder(section.items.map { it.id }))
            }
        },
        onLongPressNoDrag = { raw ->
            dragging = false
            RowKey.decode(raw)?.let { onEditAccount(it.id) }
        },
        onDragStarted = {
            dragging = true
            openRow = null
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        },
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().dragContainer(dragState),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 120.dp + WindowInsets.navigationBars.asPaddingValuesBottom(),
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "chips", contentType = "chips") {
            ChipsRow(state, onIntent, onOpenSort)
        }
        if (state.loadFailed || state.unreadableCount > 0) {
            item(key = "banners", contentType = "banners") { Banners(state, onIntent) }
        }
        sections.forEachIndexed { index, section ->
            item(key = "h:${section.key}", contentType = "header") {
                SectionHeader(section, first = index == 0)
            }
            section.items.forEach { account ->
                val key = RowKey(section.key, account.id).encode()
                item(key = key, contentType = "account") {
                    DraggableItem(dragState, key) { isDragging ->
                        AccountRow(
                            item = account,
                            now = now,
                            hidden = state.hideCodes && account.id !in revealed,
                            open = openRow == account.id,
                            lifted = isDragging,
                            onOpenChange = { open -> openRow = if (open) account.id else null },
                            onTap = {
                                when {
                                    openRow != null -> openRow = null
                                    state.hideCodes && account.id !in revealed -> revealed = revealed + account.id
                                    else -> {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onIntent(AccountsIntent.Copy(account.id))
                                    }
                                }
                            },
                            onTogglePin = {
                                openRow = null
                                onIntent(AccountsIntent.TogglePin(account.id))
                            },
                            onDelete = {
                                openRow = null
                                onRequestDelete(account.id)
                            },
                            onEdit = { onEditAccount(account.id) },
                        )
                    }
                }
            }
        }
        if (state.isEmptyResult) {
            item(key = "empty-result", contentType = "empty") {
                Text(
                    if (state.query.isNotBlank()) {
                        stringResource(R.string.accounts_no_results, state.query.trim())
                    } else {
                        stringResource(R.string.accounts_no_results_group)
                    },
                    style = BinarType.Body14,
                    color = c.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 40.dp),
                )
            }
        }
    }
}

@Composable
private fun WindowInsets.asPaddingValuesBottom() =
    with(androidx.compose.ui.platform.LocalDensity.current) { getBottom(this).toDp() }

@Composable
private fun ChipsRow(state: AccountsUiState.Ready, onIntent: (AccountsIntent) -> Unit, onOpenSort: () -> Unit) {
    val c = Binar.colors
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.chips.forEach { chip ->
                BinarChip(
                    text = chip.name ?: stringResource(R.string.accounts_chip_all),
                    selected = chip.id == state.selectedGroupId,
                    count = chip.count,
                    onClick = { onIntent(AccountsIntent.SelectGroup(chip.id)) },
                )
            }
        }
        BinarIconButton(
            BinarIcons.Sort,
            stringResource(R.string.accounts_sort),
            onOpenSort,
            tint = c.textSecondary,
            size = 40.dp,
            iconSize = 18.dp,
        )
    }
}

@Composable
private fun SectionHeader(section: AccountSection, first: Boolean) {
    val title = when (val t = section.title) {
        SectionTitle.Pinned -> stringResource(R.string.accounts_section_pinned)
        SectionTitle.All -> stringResource(R.string.accounts_section_all)
        SectionTitle.Ungrouped -> stringResource(R.string.accounts_section_ungrouped)
        is SectionTitle.Group -> t.name
    }
    val text = if (section.showCount) stringResource(R.string.accounts_section_count, title.uppercase(), section.items.size) else title
    Overline(text, Modifier.padding(start = 4.dp, end = 4.dp, top = if (first) 0.dp else 6.dp))
}

@Composable
private fun Banners(state: AccountsUiState.Ready, onIntent: (AccountsIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.loadFailed) {
            Callout(
                title = stringResource(R.string.accounts_load_failed_title),
                text = stringResource(R.string.accounts_load_failed),
                tone = CalloutTone.Danger,
            )
        }
        if (state.unreadableCount > 0) {
            Callout(
                title = pluralStringResource(R.plurals.accounts_unreadable_title, state.unreadableCount, state.unreadableCount),
                text = stringResource(R.string.accounts_unreadable_body),
                tone = CalloutTone.Warning,
                icon = BinarIcons.KeyBroken,
            )
            BinarButton(
                stringResource(R.string.accounts_unreadable_remove),
                onClick = { onIntent(AccountsIntent.PurgeUnreadable) },
                variant = dev.binar.core.designsystem.component.ButtonVariant.Link,
                height = 36.dp,
            )
        }
    }
}

/** The header band is ink in both themes, so status-bar icons stay light on this screen. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    val activity = view.context.findActivity() ?: return
    DisposableEffect(activity, view) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val previous = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = previous }
    }
}

private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val UNDO_WINDOW_MS = 5_000L
private const val REVEAL_MS = 15_000L
