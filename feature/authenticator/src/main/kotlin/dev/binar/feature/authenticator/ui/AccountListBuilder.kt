package dev.binar.feature.authenticator.ui

import dev.binar.core.crypto.Totp
import dev.binar.core.model.Account
import dev.binar.core.model.AccountGroup
import dev.binar.core.model.SortOrder

/** Everything that shapes the list besides the vault itself. */
internal data class ListOptions(
    val query: String = "",
    val groupId: String? = null,
    val sortOrder: SortOrder = SortOrder.MANUAL,
    val groupSections: Boolean = true,
    val pinnedOnTop: Boolean = true,
)

internal class BuiltList(val sections: List<AccountSection>, val chips: List<GroupChip>, val selectedGroupId: String?)

/**
 * Turns vault contents + options + time into display sections. Codes are memoized per
 * (account, time-step) so the once-a-second tick costs no HMAC work unless a step
 * actually rolled over. Not thread-safe: called from a single collector.
 */
internal class AccountListBuilder {
    private class CachedCode(val counter: Long, val code: String)

    private val codes = HashMap<String, CachedCode>()

    fun build(accounts: List<Account>, groups: List<AccountGroup>, options: ListOptions, nowMillis: Long): BuiltList {
        codes.keys.retainAll(accounts.mapTo(HashSet()) { it.id })
        val knownGroups = groups.associateBy { it.id }
        // A group that was just deleted falls back to "Semua".
        val selected = options.groupId?.takeIf { it in knownGroups }

        val chips = buildList {
            add(GroupChip(null, null, accounts.size))
            groups.forEach { group -> add(GroupChip(group.id, group.name, accounts.count { it.groupId == group.id })) }
        }

        val q = options.query.trim()
        val visible = accounts
            .asSequence()
            .filter { selected == null || it.groupId == selected }
            .filter { q.isEmpty() || it.issuer.contains(q, ignoreCase = true) || it.accountName.contains(q, ignoreCase = true) }
            .sortedWith(comparatorFor(options.sortOrder))
            .toList()

        val pinned = if (options.pinnedOnTop) visible.filter { it.isPinned } else emptyList()
        val rest = if (options.pinnedOnTop) visible.filterNot { it.isPinned } else visible

        val sections = buildList {
            if (pinned.isNotEmpty()) add(section("pinned", SectionTitle.Pinned, pinned, nowMillis, showCount = false))
            when {
                selected != null -> add(section("group-$selected", SectionTitle.Group(knownGroups.getValue(selected).name), rest, nowMillis))
                options.groupSections && groups.isNotEmpty() -> {
                    groups.forEach { group ->
                        val members = rest.filter { it.groupId == group.id }
                        if (members.isNotEmpty()) add(section("group-${group.id}", SectionTitle.Group(group.name), members, nowMillis))
                    }
                    val loose = rest.filter { it.groupId == null || it.groupId !in knownGroups }
                    if (loose.isNotEmpty()) add(section("ungrouped", SectionTitle.Ungrouped, loose, nowMillis))
                }
                else -> if (rest.isNotEmpty() || pinned.isEmpty()) add(section("all", SectionTitle.All, rest, nowMillis))
            }
        }
        return BuiltList(sections, chips, selected)
    }

    private fun section(key: String, title: SectionTitle, accounts: List<Account>, now: Long, showCount: Boolean = true) =
        AccountSection(key, title, accounts.map { it.toItem(now) }, showCount)

    private fun Account.toItem(now: Long) = AccountItem(
        id = id,
        issuer = issuer,
        accountName = accountName,
        code = codeFor(this, now),
        periodSeconds = parameters.periodSeconds,
        isPinned = isPinned,
    )

    fun codeFor(account: Account, nowMillis: Long): String {
        val counter = Totp.counterAt(nowMillis, account.parameters.periodSeconds)
        codes[account.id]?.takeIf { it.counter == counter }?.let { return it.code }
        val code = Totp.generate(account.secret, account.parameters, nowMillis).code
        codes[account.id] = CachedCode(counter, code)
        return code
    }

    companion object {
        private val BY_LABEL: Comparator<Account> = compareBy<Account, String>(String.CASE_INSENSITIVE_ORDER) { it.issuer.ifBlank { it.accountName } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.accountName }

        val MANUAL: Comparator<Account> = compareBy<Account> { it.position }.thenBy { it.createdAtMillis }

        fun comparatorFor(order: SortOrder): Comparator<Account> = when (order) {
            SortOrder.MANUAL -> MANUAL
            SortOrder.ISSUER_AZ -> BY_LABEL.thenBy { it.createdAtMillis }
            SortOrder.MOST_COPIED -> compareByDescending<Account> { it.copyCount }.then(BY_LABEL)
            SortOrder.NEWEST -> compareByDescending { it.createdAtMillis }
        }

        /**
         * Applies a reorder of some accounts to the full manual order: the moved accounts keep
         * the slots they occupied, only their sequence inside those slots changes. So reordering
         * inside one group never moves that group's accounts relative to the others.
         */
        fun applyReorder(fullOrder: List<String>, reordered: List<String>): List<String> {
            val moved = reordered.toHashSet()
            val next = reordered.iterator()
            return fullOrder.map { id -> if (id in moved && next.hasNext()) next.next() else id }
        }
    }
}
