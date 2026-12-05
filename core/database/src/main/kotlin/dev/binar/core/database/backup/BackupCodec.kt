package dev.binar.core.database.backup

import dev.binar.core.crypto.Base32
import dev.binar.core.model.Account
import dev.binar.core.model.AccountLimits
import dev.binar.core.model.AccountSource
import dev.binar.core.model.NewAccount
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import dev.binar.core.model.Outcome
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** [groups] runs parallel to [accounts]: the group label of each entry, or null. */
internal class DecodedBackup(val accounts: List<NewAccount>, val groups: List<String?>, val invalidEntries: Int)

/** JSON <-> domain mapping for backups, with per-entry validation on the way in. */
internal object BackupCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** [accounts] must already be in the user's manual order; [groupNames] maps group id → label. */
    fun encode(accounts: List<Account>, groupNames: Map<String, String>, exportedAtMillis: Long): ByteArray {
        val document = BackupDocument(
            exportedAtMillis = exportedAtMillis,
            accounts = accounts.map { account ->
                val secret = account.secret.copyBytes()
                try {
                    BackupEntry(
                        issuer = account.issuer,
                        accountName = account.accountName,
                        secret = Base32.encode(secret),
                        algorithm = account.parameters.algorithm.uriName,
                        digits = account.parameters.digits,
                        period = account.parameters.periodSeconds,
                        pinned = account.isPinned,
                        group = account.groupId?.let(groupNames::get),
                    )
                } finally {
                    secret.fill(0)
                }
            },
        )
        return json.encodeToString(BackupDocument.serializer(), document).toByteArray(Charsets.UTF_8)
    }

    /** Fails only when the document as a whole is unusable; bad entries are counted and skipped. */
    fun decode(bytes: ByteArray): Outcome<DecodedBackup, Unit> {
        val document = try {
            json.decodeFromString(BackupDocument.serializer(), bytes.toString(Charsets.UTF_8))
        } catch (_: SerializationException) {
            return Outcome.Failure(Unit)
        } catch (_: IllegalArgumentException) {
            return Outcome.Failure(Unit)
        }
        if (document.format != BackupDocument.FORMAT || document.version != BackupDocument.VERSION) {
            return Outcome.Failure(Unit)
        }
        val valid = document.accounts.mapNotNull { entry -> toNewAccount(entry)?.let { it to entry.group?.trim()?.ifEmpty { null } } }
        return Outcome.Success(
            DecodedBackup(valid.map { it.first }, valid.map { it.second }, document.accounts.size - valid.size),
        )
    }

    private fun toNewAccount(entry: BackupEntry): NewAccount? {
        val issuer = entry.issuer.trim()
        val name = entry.accountName.trim()
        if (issuer.isEmpty() && name.isEmpty()) return null
        if (issuer.length > AccountLimits.MAX_LABEL_LENGTH || name.length > AccountLimits.MAX_LABEL_LENGTH) return null
        val algorithm = OtpAlgorithm.fromUriName(entry.algorithm) ?: return null
        val parameters = OtpParameters.create(algorithm, entry.digits, entry.period) ?: return null
        val bytes = (Base32.decode(entry.secret) as? Outcome.Success)?.value ?: return null
        try {
            if (bytes.size !in OtpSecret.MIN_BYTES..OtpSecret.MAX_BYTES) return null
            return NewAccount(issuer, name, OtpSecret(bytes), parameters, isPinned = entry.pinned, source = AccountSource.Backup)
        } finally {
            bytes.fill(0)
        }
    }
}
