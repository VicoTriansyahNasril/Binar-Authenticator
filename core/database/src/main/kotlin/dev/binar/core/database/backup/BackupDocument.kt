package dev.binar.core.database.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Plaintext schema inside the encrypted backup container. */
@Serializable
internal data class BackupDocument(
    @SerialName("format") val format: String = FORMAT,
    @SerialName("version") val version: Int = VERSION,
    @SerialName("exported_at") val exportedAtMillis: Long,
    @SerialName("accounts") val accounts: List<BackupEntry>,
) {
    companion object {
        const val FORMAT = "totp-authenticator-backup"
        const val VERSION = 1
    }
}

@Serializable
internal data class BackupEntry(
    @SerialName("issuer") val issuer: String,
    @SerialName("account_name") val accountName: String,
    /** RFC 4648 Base32, unpadded — same representation as an otpauth:// URI. */
    @SerialName("secret") val secret: String,
    @SerialName("algorithm") val algorithm: String,
    @SerialName("digits") val digits: Int,
    @SerialName("period") val period: Int,
    @SerialName("pinned") val pinned: Boolean = false,
    /** Group label; absent in backups made before groups existed. Order = list order. */
    @SerialName("group") val group: String? = null,
)
