package dev.totp.feature.authenticator.ui

import dev.totp.core.crypto.Totp
import dev.totp.core.model.Account

/**
 * Turns vault contents + query + time into display rows. Codes are memoized per
 * (account, time-step) so the once-a-second tick costs no HMAC work unless a step
 * actually rolled over. Not thread-safe: called from a single collector.
 */
internal class AccountListBuilder {
    private class CachedCode(val counter: Long, val code: String)

    private val codes = HashMap<String, CachedCode>()

    fun build(accounts: List<Account>, query: String, nowMillis: Long): List<AccountItem> {
        val q = query.trim()
        codes.keys.retainAll(accounts.mapTo(HashSet()) { it.id })
        return accounts
            .asSequence()
            .filter { q.isEmpty() || it.issuer.contains(q, ignoreCase = true) || it.accountName.contains(q, ignoreCase = true) }
            .sortedWith(ORDER)
            .map { account ->
                AccountItem(
                    id = account.id,
                    issuer = account.issuer,
                    accountName = account.accountName,
                    code = codeFor(account, nowMillis),
                    periodSeconds = account.parameters.periodSeconds,
                    isPinned = account.isPinned,
                )
            }
            .toList()
    }

    fun codeFor(account: Account, nowMillis: Long): String {
        val counter = Totp.counterAt(nowMillis, account.parameters.periodSeconds)
        codes[account.id]?.takeIf { it.counter == counter }?.let { return it.code }
        val code = Totp.generate(account.secret, account.parameters, nowMillis).code
        codes[account.id] = CachedCode(counter, code)
        return code
    }

    companion object {
        /** Pinned first, then alphabetical by issuer, then by account name. */
        val ORDER: Comparator<Account> = compareByDescending<Account> { it.isPinned }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.issuer.ifBlank { it.accountName } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.accountName }
            .thenBy { it.createdAtMillis }
    }
}
