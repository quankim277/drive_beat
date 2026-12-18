package com.drivebeat.player.data.drive

import java.security.KeyFactory
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/** Reads the "-----BEGIN PRIVATE KEY-----" block of a service-account key. */
fun privateKeyFromPem(pem: String): PrivateKey {
    val body = pem.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("-----") }
        .joinToString("")
    val der = Base64.getDecoder().decode(body)
    return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der))
}

/** Signed RS256 assertion that a service account trades for an access token (RFC 7523). */
fun serviceAccountAssertion(
    key: PrivateKey,
    clientEmail: String,
    audience: String,
    scope: String,
    nowSeconds: Long,
): String {
    val header = """{"alg":"RS256","typ":"JWT"}"""
    val claims = buildString {
        append("{\"iss\":").append(jsonString(clientEmail))
        append(",\"scope\":").append(jsonString(scope))
        append(",\"aud\":").append(jsonString(audience))
        append(",\"iat\":").append(nowSeconds)
        append(",\"exp\":").append(nowSeconds + ASSERTION_LIFETIME_SECONDS)
        append('}')
    }
    val unsigned = base64Url(header.toByteArray()) + "." + base64Url(claims.toByteArray())
    val signature = Signature.getInstance("SHA256withRSA").run {
        initSign(key)
        update(unsigned.toByteArray())
        sign()
    }
    return unsigned + "." + base64Url(signature)
}

/** Google accepts at most one hour. */
const val ASSERTION_LIFETIME_SECONDS = 3600L

internal fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

private fun jsonString(value: String) = buildString {
    append('"')
    for (c in value) {
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}
