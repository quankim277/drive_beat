package com.drivebeat.player.data.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class JwtTest {
    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    /** The same shape as "private_key" in a service-account JSON file, line breaks included. */
    private val pem = "-----BEGIN PRIVATE KEY-----\n" +
        Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(pair.private.encoded) +
        "\n-----END PRIVATE KEY-----\n"

    @Test fun `pem key is read back`() {
        assertEquals(pair.private, privateKeyFromPem(pem))
        assertEquals(pair.private, privateKeyFromPem(pem.replace("\n", "\r\n")))
    }

    @Test fun `assertion has the claims Google expects and a valid signature`() {
        val jwt = serviceAccountAssertion(
            privateKeyFromPem(pem), "sync@demo.iam.gserviceaccount.com", "https://oauth2.googleapis.com/token",
            "https://www.googleapis.com/auth/drive.readonly", nowSeconds = 1_000,
        )
        val (header, claims, signature) = jwt.split('.')
        val decode = { s: String -> String(Base64.getUrlDecoder().decode(s)) }
        assertEquals("""{"alg":"RS256","typ":"JWT"}""", decode(header))
        assertEquals(
            """{"iss":"sync@demo.iam.gserviceaccount.com","scope":"https://www.googleapis.com/auth/drive.readonly",""" +
                """"aud":"https://oauth2.googleapis.com/token","iat":1000,"exp":4600}""",
            decode(claims),
        )
        assertTrue(!jwt.contains('=') && !jwt.contains('+') && !jwt.contains('/'))
        val verifier = Signature.getInstance("SHA256withRSA").apply {
            initVerify(pair.public)
            update("$header.$claims".toByteArray())
        }
        assertTrue(verifier.verify(Base64.getUrlDecoder().decode(signature)))
    }
}
