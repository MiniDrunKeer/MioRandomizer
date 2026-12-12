package mio.lock.kill.randomizer.demo

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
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
    private val roots = HashMap<String, File>()

    override fun onCreate(): Boolean = true

    override fun attachInfo(context: Context, info: ProviderInfo) {
        super.attachInfo(context, info)
        authority = info.authority
        loadRoots(context)
    }

    // 读取清单里 meta-data 指向的 XML，把 cache-path / files-path 等映射成实际目录
    private fun loadRoots(context: Context) {
        val resId = context.applicationInfo.metaData?.getInt(META_DATA) ?: return
        val parser = context.resources.getXml(resId)
        var path: String? = null

        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val tag = parser.name
                    // 每个标签上的 path 属性相对该目录
                    path = parser.getAttributeValue(null, "path")
                    val dir = when (tag) {
                        "cache-path" -> context.cacheDir
                        "files-path" -> context.filesDir
                        "external-path" -> android.os.Environment.getExternalStorageDirectory()
                        "external-files-path" -> context.getExternalFilesDir(null)
                        "external-cache-path" -> context.externalCacheDir
                        "external-media-path" -> context.getExternalMediaDirs()?.firstOrNull()
                        else -> null
                    }
                    if (dir != null) {
                        val full = if (path.isNullOrEmpty() || path == ".") dir
                                   else File(dir, path)
                        roots[tag] = full
                    }
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
    }

    // 内部文件 -> content uri。只用 cache-path，与 file_paths.xml 保持一致
    fun uriFor(file: File): Uri {
        val root = roots[ROOT_CACHE] ?: throw IllegalStateException("cache-path 未配置")
        val rootPath = root.absolutePath
        val filePath = file.absolutePath
        if (!filePath.startsWith(rootPath)) {
            throw IllegalArgumentException("文件不在 cache 目录下：$filePath")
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
        // 阻止 ../ 跳出目录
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

        // 安装器会读这两个字段，缺了容易出问题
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
        val flags = ParcelFileDescriptor.parseMode(mode)
        return ParcelFileDescriptor.open(file, flags)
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

        /** 生成 content uri，等价于 androidx 的 FileProvider.getUriForFile */
        fun getUriFor(context: Context, authority: String, file: File): Uri {
            val provider = SimpleFileProvider()
            provider.attachInfo(context, ProviderInfo().apply {
                this.authority = authority
            })
            return provider.uriFor(file)
        }
    }
}
