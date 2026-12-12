package mio.lock.kill.randomizer.demo

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileNotFoundException
import java.util.HashMap

/**
 * 自己实现的 FileProvider。
 *
 * 不用 androidx.core 的版本，是因为它在 R8 下会被混淆，导致解析 XML 时空指针。
 * 这里只用系统自带 API，路径映射自己维护，行为可预期。
 */
class SimpleFileProvider : ContentProvider() {

    private var authority: String = ""

    // 用 object 共享，避免静态调用时拿到另一个空实例
    private val roots = HashMap<String, File>()

    override fun onCreate(): Boolean {
        context?.let { loadRoots(it) }
        return true
    }

    override fun attachInfo(context: Context, info: ProviderInfo) {
        super.attachInfo(context, info)
        authority = info.authority
        loadRoots(context)
    }

    /**
     * 读取清单 meta-data 指向的 XML。
     *
     * FILE_PROVIDER_PATHS 是挂在 <provider> 下的，不是 <application> 下，
     * 所以必须拿 ProviderInfo.metaData；静态调用时没有 ProviderInfo，
     * 就用 PackageManager 按 authority 反查一份。
     */
    private fun loadRoots(context: Context, providerMeta: android.os.Bundle? = null) {
        var meta = providerMeta
        if (meta == null) {
            meta = queryProviderMeta(context)
        }
        if (meta == null) return

        var resId = meta.getInt(META_DATA, 0)
        if (resId == 0) {
            // 兼容被当成字符串打包的情况
            when (val s = meta.get(META_DATA)) {
                is Int -> resId = s
                is String -> resId = s.toIntOrNull() ?: 0
            }
        }
        if (resId == 0) return
        parsePaths(context, resId)
    }

    private fun queryProviderMeta(context: Context): android.os.Bundle? {
        return try {
            val pm = context.packageManager
            // Android 8+ 用 authority 反查，低版本遍历兜底
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                pm.resolveContentProvider(authority, 0)?.metaData
            } else {
                pm.getProviderInfo(android.content.ComponentName(context, SimpleFileProvider::class.java), 0)?.metaData
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parsePaths(context: Context, resId: Int) {
        val parser = context.resources.getXml(resId)
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val tag = parser.name
                    val path = parser.getAttributeValue(null, "path")
                    val base = when (tag) {
                        "cache-path" -> context.cacheDir
                        "files-path" -> context.filesDir
                        "external-path" -> Environment.getExternalStorageDirectory()
                        "external-files-path" -> context.getExternalFilesDir(null)
                        "external-cache-path" -> context.externalCacheDir
                        "external-media-path" -> context.getExternalMediaDirs()?.firstOrNull()
                        else -> null
                    }
                    if (base != null) {
                        val dir = if (path.isNullOrEmpty() || path == ".") base
                                  else File(base, path)
                        roots[tag] = dir
                    }
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
    }

    // 内部文件 -> content uri。fallback 提供兜底 cache 目录，静态调用时用
    fun uriFor(file: File, fallback: (() -> File)? = null): Uri {
        var root = roots[ROOT_CACHE]
        if (root == null && fallback != null) {
            root = fallback()
            if (root != null) roots[ROOT_CACHE] = root
        }
        if (root == null) {
            throw IllegalStateException("cache-path 未配置，roots=${roots.keys}")
        }
        val rootPath = root.absolutePath
        val filePath = file.absolutePath
        if (!filePath.startsWith(rootPath)) {
            throw IllegalArgumentException("文件不在 cache 目录下：$filePath（root=$rootPath）")
        }
        val relative = filePath.substring(rootPath.length).removePrefix("/")
        return Uri.Builder()
            .scheme("content")
            .authority(authority)
            .appendEncodedPath(relative)
            .build()
    }

    // content uri -> 实际文件
    private fun fileFor(uri: Uri): File {
        val root = roots[ROOT_CACHE] ?: throw FileNotFoundException("cache-path 未配置")
        val relative = uri.path?.removePrefix("/") ?: ""
        if (relative.isEmpty()) throw FileNotFoundException("空路径")
        if (relative.contains("..")) throw FileNotFoundException("非法路径")
        val target = File(root, relative)
        if (!target.canonicalPath.startsWith(root.canonicalPath)) {
            throw FileNotFoundException("越界路径")
        }
        return target
    }

    override fun getType(uri: Uri): String? {
        val name = fileFor(uri).name
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val file = fileFor(uri)
        if (!file.exists()) throw FileNotFoundException(file.absolutePath)

        // 安装器会读这两个字段
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val row = arrayOfNulls<Any>(cols.size)
        for ((i, col) in cols.withIndex()) {
            when (col) {
                OpenableColumns.DISPLAY_NAME -> row[i] = file.name
                OpenableColumns.SIZE -> row[i] = file.length()
            }
        }
        return MatrixCursor(cols, 1).apply { addRow(row) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = fileFor(uri)
        if (!file.exists()) throw FileNotFoundException(file.absolutePath)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        private const val META_DATA = "android.support.FILE_PROVIDER_PATHS"
        private const val ROOT_CACHE = "cache-path"

        /**
         * 生成 content uri。
         *
         * 不构造临时 ProviderInfo（那里面没有 metaData，会导致读不到路径配置），
         * 直接把 context 和 authority 给实例。
         */
        fun getUriFor(context: Context, authority: String, file: File): Uri {
            val provider = SimpleFileProvider()
            provider.authority = authority
            provider.loadRoots(context)
            // URI 生成不需要 Context，兜底直接用传入的 cacheDir
            return provider.uriFor(file) { context.cacheDir }
        }
    }
}
