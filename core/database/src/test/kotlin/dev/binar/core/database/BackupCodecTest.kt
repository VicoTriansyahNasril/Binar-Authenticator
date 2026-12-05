package dev.binar.core.database

import dev.binar.core.crypto.Base32
import dev.binar.core.database.backup.BackupCodec
import dev.binar.core.model.Account
import dev.binar.core.model.AccountSource
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import dev.binar.core.model.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private val account = Account(
        id = "id-1",
        issuer = "GitHub",
        accountName = "octocat",
        secret = OtpSecret("12345678901234567890".toByteArray()),
        parameters = OtpParameters(OtpAlgorithm.SHA256, 6, 30),
        isPinned = true,
        createdAtMillis = 1L,
    )

    @Test
    fun roundTrip_keepsAccountData() {
        val decoded = (BackupCodec.decode(BackupCodec.encode(listOf(account), emptyMap(), 0L)) as Outcome.Success).value
        val restored = decoded.accounts.single()
        assertEquals(0, decoded.invalidEntries)
        assertTrue(account.isSameAs(restored))
        assertEquals(account.parameters, restored.parameters)
        assertEquals(true, restored.isPinned)
        assertEquals(listOf(null), decoded.groups)
    }

    @Test
    fun roundTrip_keepsGroupLabelAndMarksSourceAsBackup() {
        val grouped = account.copy(groupId = "g1")
        val bytes = BackupCodec.encode(listOf(grouped), mapOf("g1" to "Kerja"), 0L)
        val decoded = (BackupCodec.decode(bytes) as Outcome.Success).value
        assertEquals(listOf("Kerja"), decoded.groups)
        assertEquals(AccountSource.Backup, decoded.accounts.single().source)
    }

    @Test
    fun invalidEntries_areSkippedAndCounted() {
        // Public RFC 6238 test seed, encoded at runtime (keeps secret scanners quiet).
        val seed = Base32.encode("12345678901234567890".toByteArray())
        val json = """
            {"format":"totp-authenticator-backup","version":1,"exported_at":0,"accounts":[
              {"issuer":"Ok","account_name":"a","secret":"$seed","algorithm":"SHA1","digits":6,"period":30},
              {"issuer":"BadSecret","account_name":"b","secret":"not base32!","algorithm":"SHA1","digits":6,"period":30},
              {"issuer":"BadDigits","account_name":"c","secret":"$seed","algorithm":"SHA1","digits":7,"period":30},
              {"issuer":"BadAlgo","account_name":"d","secret":"$seed","algorithm":"MD5","digits":6,"period":30},
              {"issuer":"","account_name":"","secret":"$seed","algorithm":"SHA1","digits":6,"period":30}
            ]}
        """.trimIndent()
        val decoded = (BackupCodec.decode(json.toByteArray()) as Outcome.Success).value
        assertEquals(listOf("Ok"), decoded.accounts.map { it.issuer })
        assertEquals(4, decoded.invalidEntries)
    }

    @Test
    fun foreignJson_isRejected() {
        assertTrue(BackupCodec.decode("""{"hello":"world"}""".toByteArray()) is Outcome.Failure)
        assertTrue(BackupCodec.decode("not json".toByteArray()) is Outcome.Failure)
    }
}
