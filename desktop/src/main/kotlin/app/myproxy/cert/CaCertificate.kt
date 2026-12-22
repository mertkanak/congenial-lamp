package app.myproxy.cert

import java.nio.file.Path
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import kotlin.io.path.inputStream
import kotlin.io.path.isRegularFile

/** The public half of the mitmproxy CA. The private key file is never read or copied. */
class CaCertificate(val file: Path, private val certificate: X509Certificate) {
    /** Android looks CAs up by OpenSSL's `subject_hash_old`: the first MD5 bytes, little endian. */
    val androidFileName: String
        get() {
            val md5 = digest("MD5", certificate.subjectX500Principal.encoded)
            return (3 downTo 0).joinToString("") { "%02x".format(md5[it]) } + ".0"
        }

    val sha1: String
        get() = digest("SHA-1", certificate.encoded).joinToString("") { "%02x".format(it) }

    val publicKeyPin: String
        get() = Base64.getEncoder().encodeToString(digest("SHA-256", certificate.publicKey.encoded))

    private fun digest(algorithm: String, bytes: ByteArray) =
        MessageDigest.getInstance(algorithm).digest(bytes)

    companion object {
        val defaultFile: Path =
            Path.of(System.getProperty("user.home"), ".mitmproxy", "mitmproxy-ca-cert.pem")

        /** Null until mitmdump has created its CA on first start. */
        fun load(file: Path = defaultFile): CaCertificate? {
            if (!file.isRegularFile()) return null
            return runCatching {
                file.inputStream().use {
                    CaCertificate(file, CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate)
                }
            }.getOrNull()
        }
    }
}
