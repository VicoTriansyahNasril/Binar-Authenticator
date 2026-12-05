package dev.binar.core.model

/** HMAC hash functions allowed by RFC 6238 §1.2. */
enum class OtpAlgorithm(val uriName: String) {
    SHA1("SHA1"),
    SHA256("SHA256"),
    SHA512("SHA512");

    companion object {
        fun fromUriName(name: String): OtpAlgorithm? =
            entries.firstOrNull { it.uriName.equals(name.trim(), ignoreCase = true) }
    }
}
