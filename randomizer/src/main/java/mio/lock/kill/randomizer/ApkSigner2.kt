package mio.lock.kill.randomizer

import com.android.apksig.ApkSigner
import java.io.File
import java.io.FileOutputStream

/**
 * APK 签名
 *
 * 改过包名的 APK 必须重新签名 否则装不上
 */
object ApkSigner2 {

    /**
     * 签名 APK
     *
     * @param input 待签名 APK
     * @param output 输出文件
     * @param material 签名材料
     * @param onProgress 进度回调 0..100
     */
    fun sign(
        input: File,
        output: File,
        material: SignKeys.Material,
        alias: String = SignKeys.ALIAS,
        onProgress: (Int) -> Unit = {}
    ): File {
        require(input.exists()) { "APK 不存在 ${input.absolutePath}" }
        onProgress(10)

        val signer = ApkSigner.SignerConfig.Builder(
            alias,
            material.privateKey,
            material.certificates
        ).build()

        val tmp = File(output.parentFile, "${output.name}.tmp")
        if (tmp.exists()) tmp.delete()

        FileOutputStream(tmp).use {
            ApkSigner.Builder(listOf(signer))
                .setInputApk(input)
                .setOutputApk(tmp)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .build()
                .sign()
        }
        onProgress(90)

        if (output.exists()) output.delete()
        if (!tmp.renameTo(output)) {
            tmp.copyTo(output, overwrite = true)
            tmp.delete()
        }
        onProgress(100)
        return output
    }
}
