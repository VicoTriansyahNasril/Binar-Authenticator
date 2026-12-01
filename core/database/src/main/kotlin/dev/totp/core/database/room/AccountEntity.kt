package dev.totp.core.database.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One account row. Everything that identifies the account (issuer, name, secret,
 * parameters) lives only inside [ciphertext]; the plaintext columns are the minimum
 * needed for ordering and carry no secret material.
 */
@Entity(
    tableName = "accounts",
    indices = [Index(value = ["is_pinned", "created_at"])],
)
class AccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    /** AES-GCM nonce produced by the Keystore. */
    @ColumnInfo(name = "iv", typeAffinity = ColumnInfo.BLOB)
    val iv: ByteArray,
    /** AES-GCM ciphertext + tag of the encoded account payload, AAD = row id. */
    @ColumnInfo(name = "ciphertext", typeAffinity = ColumnInfo.BLOB)
    val ciphertext: ByteArray,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAtMillis: Long,
)
