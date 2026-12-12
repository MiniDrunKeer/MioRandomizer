package mio.lock.kill.randomizer

import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

// 签名材料。
// 两种模式：调试密钥首次生成后复用，保证多次改包能互相覆盖安装；
// 随机密钥每次重新生成，签名完全不同。
object SignKeys {

    const val ALIAS = "pkgrandomizer"
    const val PASS = "pkgrandomizer"

    data class Material(
        val privateKey: PrivateKey,
        val certificates: List<X509Certificate>
    )

    // 拿到签名材料。random 为 true 时每次都生成新密钥，不落盘。
    fun obtain(storeDir: File, random: Boolean): Material {
        if (random) {
            val pair = KeystoreGenerator.generateInMemory()
            return load(pair.keystore, pair.alias, pair.password, pair.password)
        }

        storeDir.mkdirs()
        val file = File(storeDir, "debug.p12")
        if (!file.exists()) {
            KeystoreGenerator.generateFile(file, ALIAS, PASS, PASS)
        }
        return load(file, ALIAS, PASS, PASS)
    }

    fun load(keystore: File, alias: String, storePass: String, keyPass: String): Material {
        require(keystore.exists()) { "keystore 不存在：${keystore.absolutePath}" }
        val ks = KeyStore.getInstance("PKCS12")
        FileInputStream(keystore).use { ks.load(it, storePass.toCharArray()) }

        val key = ks.getKey(alias, keyPass.toCharArray()) as? PrivateKey
            ?: throw IllegalStateException("别名 $alias 不是私钥")
        val chain = ks.getCertificateChain(alias)
            ?: throw IllegalStateException("别名 $alias 没有证书链")

        return Material(key, chain.map { it as X509Certificate })
    }
}
