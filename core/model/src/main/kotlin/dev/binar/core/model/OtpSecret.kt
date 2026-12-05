package dev.binar.core.model

/**
 * Raw shared secret (already Base32-decoded).
 *
 * - The backing array is defensively copied in and out so callers can wipe their copies.
 * - [toString] never prints key material (safe for logs / crash reports).
 * - Equality is by content, so duplicate detection works.
 */
class OtpSecret(bytes: ByteArray) {
    private val value: ByteArray = bytes.copyOf()

    init {
        require(value.size in MIN_BYTES..MAX_BYTES) { "Secret length out of range" }
    }

    val size: Int get() = value.size

    /** Returns a fresh copy; the caller owns it and should wipe it when done. */
    fun copyBytes(): ByteArray = value.copyOf()

    override fun equals(other: Any?): Boolean =
        this === other || (other is OtpSecret && value.contentEquals(other.value))

    override fun hashCode(): Int = value.contentHashCode()

    override fun toString(): String = "OtpSecret(<redacted>)"

    companion object {
        /** 80 bits: the smallest secret still issued by mainstream providers. */
        const val MIN_BYTES = 10

        /** Generous upper bound (SHA-512 block size is 128 bytes). */
        const val MAX_BYTES = 128
    }
}
