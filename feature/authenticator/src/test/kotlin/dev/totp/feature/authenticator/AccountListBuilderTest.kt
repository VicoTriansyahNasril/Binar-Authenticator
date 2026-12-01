package dev.totp.feature.authenticator

import dev.totp.core.model.Account
import dev.totp.core.model.OtpAlgorithm
import dev.totp.core.model.OtpParameters
import dev.totp.core.model.OtpSecret
import dev.totp.feature.authenticator.ui.AccountListBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountListBuilderTest {

    private fun account(id: String, issuer: String, name: String, pinned: Boolean = false, created: Long = 0) = Account(
        id = id,
        issuer = issuer,
        accountName = name,
        secret = OtpSecret("12345678901234567890".toByteArray()),
        parameters = OtpParameters(OtpAlgorithm.SHA1, 8, 30),
        isPinned = pinned,
        createdAtMillis = created,
    )

    private val accounts = listOf(
        account("1", "zeta", "z@example.com"),
        account("2", "Alpha", "a@example.com"),
        account("3", "GitHub", "octocat", pinned = true),
        account("4", "", "solo-name"),
    )

    @Test
    fun pinnedFirst_thenAlphabetical() {
        val ids = AccountListBuilder().build(accounts, "", 59_000L).map { it.id }
        assertEquals(listOf("3", "2", "4", "1"), ids)
    }

    @Test
    fun search_matchesIssuerOrAccountName_caseInsensitive() {
        val builder = AccountListBuilder()
        assertEquals(listOf("3"), builder.build(accounts, "git", 0L).map { it.id })
        assertEquals(listOf("2"), builder.build(accounts, "A@EXAMPLE", 0L).map { it.id })
        assertEquals(emptyList<String>(), builder.build(accounts, "nothing", 0L).map { it.id })
    }

    @Test
    fun codes_followRfc6238() {
        val item = AccountListBuilder().build(listOf(account("1", "x", "y")), "", 59_000L).single()
        assertEquals("94287082", item.code)
    }

    @Test
    fun codes_rollOverAtStepBoundary_despiteCache() {
        val builder = AccountListBuilder()
        val acc = account("1", "x", "y")
        assertEquals("94287082", builder.codeFor(acc, 59_000L))
        assertEquals("94287082", builder.codeFor(acc, 59_999L))
        assertEquals(false, builder.codeFor(acc, 60_000L) == "94287082")
    }
}
