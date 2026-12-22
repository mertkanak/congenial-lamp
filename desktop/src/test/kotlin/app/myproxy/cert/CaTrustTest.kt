package app.myproxy.cert

import app.myproxy.runtime.CommandResult
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CaTrustTest {
    private val ca = assertNotNull(CaCertificate.load(Path.of("src/test/resources/test-ca.crt")))
    private val commands = mutableListOf<List<String>>()

    private fun trust(os: HostOs, exitCode: Int = 0) =
        CaTrust({ command, _ -> commands += command; CommandResult(exitCode, "") }, os, Path.of("/home/me"))

    @Test
    fun matchesOpenSslHashes() {
        // openssl x509 -subject_hash_old, -fingerprint -sha1, and the SPKI SHA-256 of test-ca.crt
        assertEquals("c8750f0d.0", ca.androidFileName)
        assertEquals("a6973d2dc78e22b032414d09e338214d7fadb12f", ca.sha1)
        assertEquals("6iYSdnOiEFYfwVJJGcbxXlI61fO+4wwE4g8QoIcrSo4=", ca.publicKeyPin)
    }

    @Test
    fun missingCertificateIsNull() {
        assertNull(CaCertificate.load(Path.of("does-not-exist.pem")))
    }

    @Test
    fun macInstallsRootIntoLoginKeychain() {
        assertTrue(trust(HostOs.Mac).install(ca).ok)
        assertEquals("security", commands.single().first())
        assertTrue(commands.single().containsAll(listOf("add-trusted-cert", "trustRoot", "/home/me/Library/Keychains/login.keychain-db")))
    }

    @Test
    fun trustFollowsTheSystemAnswer() {
        assertEquals(true, trust(HostOs.Mac).isTrusted(ca))
        assertEquals(false, trust(HostOs.Windows, exitCode = 1).isTrusted(ca))
        assertNull(trust(HostOs.Other).isTrusted(ca))
    }
}
