package dev.totp.feature.authenticator.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.totp.core.designsystem.component.AccountAvatar
import dev.totp.core.designsystem.component.BrandMark
import dev.totp.core.designsystem.component.CountdownRing
import dev.totp.core.designsystem.component.EXPIRING_THRESHOLD_MILLIS
import dev.totp.core.designsystem.component.IconBadge
import dev.totp.core.designsystem.component.MessagePanel
import dev.totp.core.designsystem.component.MessageTone
import dev.totp.core.designsystem.component.OtpCodeText
import dev.totp.core.designsystem.component.SectionLabel
import dev.totp.core.designsystem.component.rememberEpochTicker
import dev.totp.core.designsystem.component.remainingMillis
import dev.totp.feature.authenticator.R
import dev.totp.feature.authenticator.navigation.ACCOUNT_ADDED_RESULT_KEY
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun AccountsRoute(
    savedStateHandle: SavedStateHandle,
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is AccountsEffect.Copied -> if (effect.showMessage) {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.accounts_copied, effect.clearAfterSeconds),
                        )
                    }
                    is AccountsEffect.Deleted -> launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.accounts_deleted, effect.label),
                            actionLabel = context.getString(R.string.accounts_undo),
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.onIntent(AccountsIntent.UndoDelete)
                    }
                    AccountsEffect.Purged -> snackbarHostState.showSnackbar(context.getString(R.string.accounts_purged))
                    is AccountsEffect.Failed -> snackbarHostState.showSnackbar(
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

    // One-shot result from the add-account flow.
    LaunchedEffect(savedStateHandle) {
        savedStateHandle.getStateFlow<String?>(ACCOUNT_ADDED_RESULT_KEY, null).collect { label ->
            if (label != null) {
                savedStateHandle[ACCOUNT_ADDED_RESULT_KEY] = null
                snackbarHostState.showSnackbar(context.getString(R.string.accounts_added, label))
            }
        }
    }

    AccountsScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onIntent = viewModel::onIntent,
        onScanQr = onScanQr,
        onManualEntry = onManualEntry,
        onOpenSettings = onOpenSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountsScreen(
    state: AccountsUiState,
    snackbarHostState: SnackbarHostState,
    onIntent: (AccountsIntent) -> Unit,
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val gridState = rememberLazyGridState()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val hasAccounts = state is AccountsUiState.Ready && state.totalCount > 0
    val fabExpanded by remember { derivedStateOf { gridState.firstVisibleItemIndex < 2 } }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.accounts_title)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.accounts_settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (hasAccounts) {
                ExtendedFloatingActionButton(
                    onClick = { sheetOpen = true },
                    expanded = fabExpanded,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.accounts_add)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                AccountsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is AccountsUiState.Ready ->
                    if (state.totalCount == 0) {
                        EmptyState(state, onIntent, onScanQr, onManualEntry)
                    } else {
                        AccountGrid(state, gridState, onIntent)
                    }
            }
        }
    }

    if (sheetOpen) {
        AddAccountSheet(
            onDismiss = { sheetOpen = false },
            onScanQr = onScanQr,
            onManualEntry = onManualEntry,
        )
    }
}

@Composable
private fun AccountGrid(
    state: AccountsUiState.Ready,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onIntent: (AccountsIntent) -> Unit,
) {
    // One frame clock for the whole list; cards read it only in draw / derivedStateOf.
    val now = rememberEpochTicker()
    val searching = state.query.isNotBlank()
    val pinned = if (searching) emptyList() else state.items.filter { it.isPinned }
    val others = if (searching) state.items else state.items.filterNot { it.isPinned }

    LazyVerticalGrid(
        state = gridState,
        // One column on phones, two or more on tablets / landscape.
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        fullWidth("banners") { Banners(state, onIntent) }
        fullWidth("search") { SearchField(onQueryChange = { onIntent(AccountsIntent.QueryChanged(it)) }) }

        if (state.items.isEmpty()) {
            fullWidth("no-results") { NoResults(state.query) }
        }
        if (pinned.isNotEmpty()) {
            fullWidth("label-pinned") { SectionLabel(stringResource(R.string.accounts_section_pinned)) }
            accountItems(pinned, now, onIntent)
            if (others.isNotEmpty()) {
                fullWidth("label-all") { SectionLabel(stringResource(R.string.accounts_section_all)) }
            }
        }
        accountItems(others, now, onIntent)
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
}

private fun LazyGridScope.accountItems(items: List<AccountItem>, now: LongState, onIntent: (AccountsIntent) -> Unit) {
    items(items, key = { it.id }, contentType = { "account" }) { item ->
        SwipeToDelete(
            onDelete = { onIntent(AccountsIntent.Delete(item.id)) },
            modifier = Modifier.animateItem(),
        ) {
            AccountCard(
                item = item,
                now = now,
                onCopy = { onIntent(AccountsIntent.Copy(item.id)) },
                onTogglePin = { onIntent(AccountsIntent.TogglePin(item.id)) },
                onDelete = { onIntent(AccountsIntent.Delete(item.id)) },
            )
        }
    }
}

@Composable
private fun Banners(state: AccountsUiState.Ready, onIntent: (AccountsIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.loadFailed) {
            MessagePanel(
                title = stringResource(R.string.accounts_load_failed_title),
                body = stringResource(R.string.accounts_load_failed),
            )
        }
        if (state.unreadableCount > 0) {
            MessagePanel(
                title = pluralStringResource(R.plurals.accounts_unreadable_title, state.unreadableCount, state.unreadableCount),
                body = stringResource(R.string.accounts_unreadable_body),
                tone = MessageTone.Warning,
                actionLabel = stringResource(R.string.accounts_unreadable_remove),
                onAction = { onIntent(AccountsIntent.PurgeUnreadable) },
            )
        }
    }
}

@Composable
private fun SearchField(onQueryChange: (String) -> Unit) {
    // Text state lives in the UI so typing never round-trips through an async flow.
    var text by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { if (text.isNotEmpty()) onQueryChange(text) }
    TextField(
        value = text,
        onValueChange = {
            text = it
            onQueryChange(it)
        },
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        placeholder = { Text(stringResource(R.string.accounts_search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = {
                    text = ""
                    onQueryChange("")
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.accounts_search_clear))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // A deliberate, long swipe (half the card) is required; undo is offered afterwards.
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { distance -> distance * 0.5f })
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == SwipeToDismissBoxValue.EndToStart) onDelete()
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large)
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.accounts_swipe_delete),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountCard(
    item: AccountItem,
    now: LongState,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val view = LocalView.current
    var menuOpen by remember { mutableStateOf(false) }
    var copyTick by remember { mutableIntStateOf(0) }
    val copied = copyTick > 0
    LaunchedEffect(copyTick) {
        if (copyTick > 0) {
            delay(COPIED_FEEDBACK_MS)
            copyTick = 0
        }
    }

    val title = item.issuer.ifBlank { item.accountName }.ifBlank { stringResource(R.string.accounts_unnamed) }
    val subtitle = if (item.issuer.isNotBlank()) item.accountName else ""
    // Recomposes only when the boolean flips (twice per period), not every frame.
    val expiring by remember(item.periodSeconds) {
        derivedStateOf { remainingMillis(now.longValue, item.periodSeconds) <= EXPIRING_THRESHOLD_MILLIS }
    }
    val scheme = MaterialTheme.colorScheme
    val cardColor by animateColorAsState(
        if (copied) scheme.primaryContainer else scheme.surfaceContainerLowest,
        animationSpec = tween(180),
        label = "card",
    )
    val codeColor by animateColorAsState(
        if (expiring) scheme.error else scheme.onSurface,
        animationSpec = tween(400),
        label = "code",
    )
    val copy = {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP,
        )
        copyTick++
        onCopy()
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .combinedClickable(
                    onClickLabel = stringResource(R.string.accounts_copy_hint),
                    onClick = copy,
                    onLongClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        menuOpen = true
                    },
                )
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountAvatar(label = title, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.isPinned) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.accounts_pinned),
                                modifier = Modifier.size(14.dp),
                                tint = scheme.tertiary,
                            )
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.accounts_more), tint = scheme.onSurfaceVariant)
                    }
                    AccountMenu(
                        expanded = menuOpen,
                        isPinned = item.isPinned,
                        onDismiss = { menuOpen = false },
                        onCopy = { menuOpen = false; copy() },
                        onTogglePin = { menuOpen = false; onTogglePin() },
                        onDelete = { menuOpen = false; onDelete() },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                OtpCodeText(code = item.code, color = codeColor)
                Spacer(Modifier.width(10.dp))
                CopyIndicator(copied)
                Spacer(Modifier.weight(1f))
                CountdownRing(now = now, periodSeconds = item.periodSeconds)
            }
        }
    }
}

@Composable
private fun CopyIndicator(copied: Boolean) {
    AnimatedContent(
        targetState = copied,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
        label = "copy",
    ) { isCopied ->
        if (isCopied) {
            Row(
                Modifier
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.accounts_copied_inline),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        } else {
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun AccountMenu(
    expanded: Boolean,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, shape = MaterialTheme.shapes.medium) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.accounts_menu_copy)) },
            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
            onClick = onCopy,
        )
        DropdownMenuItem(
            text = { Text(stringResource(if (isPinned) R.string.accounts_menu_unpin else R.string.accounts_menu_pin)) },
            leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
            onClick = onTogglePin,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.accounts_menu_delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDelete,
        )
    }
}

@Composable
private fun NoResults(query: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(Icons.Outlined.SearchOff, size = 56.dp)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.accounts_no_results_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.accounts_no_results, query.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyState(
    state: AccountsUiState.Ready,
    onIntent: (AccountsIntent) -> Unit,
    onScanQr: () -> Unit,
    onManualEntry: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Banners(state, onIntent)
        if (state.loadFailed) return@Column
        Spacer(Modifier.weight(0.8f))
        Column(Modifier.widthIn(max = 400.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(size = 112.dp)
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.accounts_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.accounts_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onScanQr, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.accounts_empty_scan))
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onManualEntry, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.accounts_empty_manual))
            }
        }
        Spacer(Modifier.weight(1f))
        TrustLine(Modifier.padding(top = 24.dp, bottom = 8.dp))
    }
}

@Composable
private fun TrustLine(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(R.string.accounts_trust_line),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAccountSheet(onDismiss: () -> Unit, onScanQr: () -> Unit, onManualEntry: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val pick: (() -> Unit) -> Unit = { action ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Text(
                stringResource(R.string.add_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
            )
            SheetOption(
                icon = Icons.Outlined.QrCodeScanner,
                title = stringResource(R.string.add_sheet_scan_title),
                body = stringResource(R.string.add_sheet_scan_body),
                primary = true,
                onClick = { pick(onScanQr) },
            )
            Spacer(Modifier.height(8.dp))
            SheetOption(
                icon = Icons.Outlined.Keyboard,
                title = stringResource(R.string.add_sheet_manual_title),
                body = stringResource(R.string.add_sheet_manual_body),
                primary = false,
                onClick = { pick(onManualEntry) },
            )
        }
    }
}

@Composable
private fun SheetOption(icon: ImageVector, title: String, body: String, primary: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.clickable(onClick = onClick).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(
                icon = icon,
                size = 44.dp,
                containerColor = if (primary) scheme.primary else scheme.secondaryContainer,
                contentColor = if (primary) scheme.onPrimary else scheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

private const val COPIED_FEEDBACK_MS = 1_600L
