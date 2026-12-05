package dev.binar.feature.authenticator

import dev.binar.core.model.Account
import dev.binar.core.model.AccountGroup
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import dev.binar.core.model.SortOrder
import dev.binar.feature.authenticator.ui.AccountListBuilder
import dev.binar.feature.authenticator.ui.ListOptions
import dev.binar.feature.authenticator.ui.SectionTitle
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountListBuilderTest {

    private fun account(
        id: String,
        issuer: String,
        name: String,
        pinned: Boolean = false,
        created: Long = 0,
        position: Long = 0,
        copies: Int = 0,
        group: String? = null,
    ) = Account(
        id = id,
        issuer = issuer,
        accountName = name,
        secret = OtpSecret("12345678901234567890".toByteArray()),
        parameters = OtpParameters(OtpAlgorithm.SHA1, 8, 30),
        isPinned = pinned,
        createdAtMillis = created,
        position = position,
        copyCount = copies,
        groupId = group,
    )

    private val accounts = listOf(
        account("1", "zeta", "z@example.com", created = 1, position = 1, copies = 2, group = "work"),
        account("2", "Alpha", "a@example.com", created = 2, position = 2, copies = 9),
        account("3", "GitHub", "octocat", pinned = true, created = 3, position = 3, group = "work"),
        account("4", "", "solo-name", created = 4, position = 4, copies = 5, group = "home"),
    )
    private val groups = listOf(AccountGroup("work", "Kerja", 1), AccountGroup("home", "Pribadi", 2))

    private fun ids(options: ListOptions, list: List<Account> = accounts, groupList: List<AccountGroup> = emptyList()) =
        AccountListBuilder().build(list, groupList, options, 0L).sections.flatMap { s -> s.items.map { it.id } }

    @Test
    fun manualOrder_pinnedSectionFirst() {
        assertEquals(listOf("3", "1", "2", "4"), ids(ListOptions()))
    }

    @Test
    fun pinnedOnTopOff_keepsPinnedInPlace() {
        assertEquals(listOf("1", "2", "3", "4"), ids(ListOptions(pinnedOnTop = false)))
    }

    @Test
    fun sortOrders() {
        assertEquals(listOf("3", "2", "4", "1"), ids(ListOptions(sortOrder = SortOrder.ISSUER_AZ)))
        assertEquals(listOf("3", "2", "4", "1"), ids(ListOptions(sortOrder = SortOrder.MOST_COPIED)))
        assertEquals(listOf("3", "4", "2", "1"), ids(ListOptions(sortOrder = SortOrder.NEWEST)))
    }

    @Test
    fun groupSections_inGroupOrder_thenUngrouped() {
        val built = AccountListBuilder().build(accounts, groups, ListOptions(), 0L)
        assertEquals(
            listOf(SectionTitle.Pinned, SectionTitle.Group("Kerja"), SectionTitle.Group("Pribadi"), SectionTitle.Ungrouped),
            built.sections.map { it.title },
        )
        assertEquals(listOf(4, 2, 1), built.chips.map { it.count })
    }

    @Test
    fun selectedGroup_filters_andUnknownGroupFallsBackToAll() {
        assertEquals(listOf("3", "1"), ids(ListOptions(groupId = "work"), groupList = groups))
        val built = AccountListBuilder().build(accounts, groups, ListOptions(groupId = "deleted"), 0L)
        assertEquals(null, built.selectedGroupId)
    }

    @Test
    fun search_matchesIssuerOrAccountName_caseInsensitive() {
        assertEquals(listOf("3"), ids(ListOptions(query = "git")))
        assertEquals(listOf("2"), ids(ListOptions(query = "A@EXAMPLE")))
        assertEquals(emptyList<String>(), ids(ListOptions(query = "nothing")))
    }

    @Test
    fun applyReorder_keepsOtherAccountsInTheirSlots() {
        val full = listOf("a", "x", "b", "y", "c")
        assertEquals(listOf("c", "x", "a", "y", "b"), AccountListBuilder.applyReorder(full, listOf("c", "a", "b")))
    }

    @Test
    fun codes_followRfc6238() {
        val item = AccountListBuilder().build(listOf(account("1", "x", "y")), emptyList(), ListOptions(), 59_000L)
            .sections.single().items.single()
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
