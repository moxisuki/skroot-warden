package dev.skroot.warden.core.adapter

import android.content.Context
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.DisguiseCert
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 伪装副本的稳定签名身份。
 *
 * ApkGenerator 每次都会生成随机密钥且不返回私钥；如果直接使用它的输出，伪装副本
 * 永远无法原地更新。这里把首次生成的 RSA 私钥/自签名证书持久化，后续所有副本与
 * 更新都复用同一身份。
 */
internal class DisguiseIdentity(
    val privateKey: PrivateKey,
    val certificate: X509Certificate,
) {
    fun encode(): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { data ->
            data.write(MAGIC)
            val privateBytes = privateKey.encoded
            data.writeInt(privateBytes.size)
            data.write(privateBytes)
            val certBytes = certificate.encoded
            data.writeInt(certBytes.size)
            data.write(certBytes)
        }
        return out.toByteArray()
    }

    companion object {
        private val MAGIC = byteArrayOf(0x44, 0x49, 0x44, 0x31) // DID1

        fun decode(bytes: ByteArray): DisguiseIdentity {
            DataInputStream(ByteArrayInputStream(bytes)).use { data ->
                val magic = ByteArray(4)
                data.readFully(magic)
                require(magic.contentEquals(MAGIC)) { "签名身份文件头无效" }
                val privateBytes = ByteArray(data.readInt())
                data.readFully(privateBytes)
                val certBytes = ByteArray(data.readInt())
                data.readFully(certBytes)
                val privateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(PKCS8EncodedKeySpec(privateBytes))
                val certificate = CertificateFactory.getInstance("X.509")
                    .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
                return DisguiseIdentity(privateKey, certificate)
            }
        }
    }
}

internal object DisguiseIdentityFactory {

    fun generate(cert: DisguiseCert): DisguiseIdentity {
        val random = SecureRandom()
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048, random)
        val keyPair = generator.generateKeyPair()
        val subject = encodeSubject(cert)

        val signatureAlgorithm = Der.sequence(
            Der.value(
                0x06,
                byteArrayOf(
                    0x2a, 0x86.toByte(), 0x48, 0x86.toByte(),
                    0xf7.toByte(), 0x0d, 0x01, 0x01, 0x0b,
                ),
            ),
            Der.value(0x05, byteArrayOf()),
        )

        val serialBytes = ByteArray(16).also(random::nextBytes)
        serialBytes[0] = ((serialBytes[0].toInt() and 0x7f) or 0x01).toByte()
        val serial = BigInteger(1, serialBytes)

        val now = System.currentTimeMillis()
        val notBefore = Date(now - DAY_MILLIS)
        val notAfter = Date(now + 30L * 365L * DAY_MILLIS)
        val validity = Der.sequence(Der.time(notBefore), Der.time(notAfter))
        val tbsCertificate = Der.sequence(
            Der.value(0xa0, Der.value(0x02, BigInteger.valueOf(2).toByteArray())),
            Der.value(0x02, serial.toByteArray()),
            signatureAlgorithm,
            subject,
            validity,
            subject,
            keyPair.public.encoded,
        )

        val signature = Signature.getInstance("SHA256withRSA")
        signature.initSign(keyPair.private, random)
        signature.update(tbsCertificate)
        val signed = signature.sign()
        val bitString = ByteArray(signed.size + 1).also {
            System.arraycopy(signed, 0, it, 1, signed.size)
        }
        val encodedCertificate = Der.sequence(
            tbsCertificate,
            signatureAlgorithm,
            Der.value(0x03, bitString),
        )
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(encodedCertificate)) as X509Certificate
        certificate.checkValidity()
        certificate.verify(keyPair.public)
        return DisguiseIdentity(keyPair.private, certificate)
    }

    private fun encodeSubject(cert: DisguiseCert): ByteArray {
        val out = ByteArrayOutputStream()
        val country = cert.c.trim().uppercase(Locale.ROOT).takeIf { it.matches(Regex("[A-Z]{2}")) }
        appendRdn(out, 0x06, country, true)
        appendRdn(out, 0x08, cert.st.trim().ifEmpty { null }, false)
        appendRdn(out, 0x07, cert.l.trim().ifEmpty { null }, false)
        appendRdn(out, 0x0a, cert.o.trim().ifEmpty { null }, false)
        appendRdn(out, 0x0b, cert.ou.trim().ifEmpty { null }, false)
        appendRdn(out, 0x03, cert.cn.trim().ifEmpty { "Android" }, false)
        return Der.value(0x30, out.toByteArray())
    }

    private fun appendRdn(
        out: ByteArrayOutputStream,
        oidLastByte: Int,
        value: String?,
        printable: Boolean,
    ) {
        if (value.isNullOrEmpty()) return
        val bytes = value.toByteArray(if (printable) StandardCharsets.US_ASCII else StandardCharsets.UTF_8)
        val rdn = Der.value(
            0x31,
            Der.sequence(
                Der.value(0x06, byteArrayOf(0x55, 0x04, oidLastByte.toByte())),
                Der.value(if (printable) 0x13 else 0x0c, bytes),
            ),
        )
        out.write(rdn)
    }

    private object Der {
        fun sequence(vararg parts: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            parts.forEach(out::write)
            return value(0x30, out.toByteArray())
        }

        fun value(tag: Int, data: ByteArray): ByteArray {
            val out = ByteArrayOutputStream(data.size + 8)
            out.write(tag)
            val length = data.size
            if (length < 128) {
                out.write(length)
            } else {
                var count = 0
                var n = length
                while (n != 0) {
                    count++
                    n = n ushr 8
                }
                out.write(0x80 or count)
                for (shift in (count - 1) * 8 downTo 0 step 8) {
                    out.write((length ushr shift) and 0xff)
                }
            }
            out.write(data)
            return out.toByteArray()
        }

        fun time(date: Date): ByteArray {
            val yearFormat = SimpleDateFormat("yyyy", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val year = yearFormat.format(date).toInt()
            val generalized = year < 1950 || year >= 2050
            val format = SimpleDateFormat(
                if (generalized) "yyyyMMddHHmmss'Z'" else "yyMMddHHmmss'Z'",
                Locale.US,
            ).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return value(
                if (generalized) 0x18 else 0x17,
                format.format(date).toByteArray(StandardCharsets.US_ASCII),
            )
        }
    }

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
}

@Singleton
class DisguiseSigningStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val file: File
        get() = File(context.filesDir, FILE_NAME)

    internal fun load(): WardenResult<DisguiseIdentity> = try {
        if (!file.isFile) {
            WardenResult.Failure(WardenError.Native("当前副本缺少更新签名，请重新生成伪装副本"))
        } else {
            WardenResult.Success(DisguiseIdentity.decode(file.readBytes()))
        }
    } catch (t: Throwable) {
        WardenResult.Failure(WardenError.Native(t.message ?: "读取伪装签名失败"))
    }

    internal fun loadOrCreate(cert: DisguiseCert): WardenResult<DisguiseIdentity> {
        val existing = load()
        if (existing is WardenResult.Success) return existing
        return try {
            val identity = DisguiseIdentityFactory.generate(cert)
            file.parentFile?.mkdirs()
            file.writeBytes(identity.encode())
            file.setReadable(true, true)
            file.setWritable(true, true)
            WardenResult.Success(identity)
        } catch (t: Throwable) {
            WardenResult.Failure(WardenError.Native(t.message ?: "生成伪装签名失败"))
        }
    }

    private companion object {
        const val FILE_NAME = "update-signing.bin"
    }
}

internal object DisguiseApkSigner {

    fun sign(input: File, output: File, identity: DisguiseIdentity) {
        val config = ApkSigner.SignerConfig.Builder(
            "warden-disguise",
            identity.privateKey,
            listOf(identity.certificate),
        ).build()
        ApkSigner.Builder(java.util.Collections.singletonList(config))
            .setInputApk(input)
            .setOutputApk(output)
            .setMinSdkVersion(26)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .setOtherSignersSignaturesPreserved(false)
            .build()
            .sign()

        val result = ApkVerifier.Builder(output).build().verify()
        if (!result.isVerified) {
            throw java.io.IOException("伪装 APK 重新签名失败: ${result.errors}")
        }
    }
}
