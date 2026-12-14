package org.pkgj.android

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

enum class PkgjCategory(val label: String, val tsvUrl: String, val cacheName: String) {
    GAMES("Games", "https://nopaystation.com/tsv/PSV_GAMES.tsv", "PSV_GAMES.tsv"),
    DLCS("DLC", "https://nopaystation.com/tsv/PSV_DLCS.tsv", "PSV_DLCS.tsv"),
    DEMOS("Demos", "https://nopaystation.com/tsv/PSV_DEMOS.tsv", "PSV_DEMOS.tsv"),
    THEMES("Themes", "https://nopaystation.com/tsv/PSV_THEMES.tsv", "PSV_THEMES.tsv")
}

data class PkgjItem(
    val category: PkgjCategory,
    val titleId: String,
    val contentId: String,
    val region: String,
    val title: String,
    val url: String,
    val sizeBytes: Long,
    val zrif: String,
    val version: String
)

object PkgjCatalog {
    suspend fun loadCategory(
        context: Context,
        category: PkgjCategory,
        forceRefresh: Boolean = false
    ): List<PkgjItem> = withContext(Dispatchers.IO) {
        val cacheDir = File(context.filesDir, "pkgj_cache").apply { mkdirs() }
        val cacheFile = File(cacheDir, category.cacheName)
        if (forceRefresh || !cacheFile.exists() || cacheFile.length() == 0L) {
            downloadTsv(category.tsvUrl, cacheFile)
        }
        cacheFile.inputStream().use { input ->
            parseTsv(BufferedReader(InputStreamReader(input, Charsets.UTF_8)), category)
        }
    }

    private fun downloadTsv(urlStr: String, dest: File) {
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 45_000
            setRequestProperty("User-Agent", "Vita3K-Plus-PKGj/1.5")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code fetching $urlStr")
            conn.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (dest.exists()) dest.delete()
            tmp.renameTo(dest)
        } finally {
            conn.disconnect()
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun parseTsv(reader: BufferedReader, category: PkgjCategory): List<PkgjItem> {
        val nameIdx = 2
        val urlIdx = 3
        val licenseIdx = 4
        val contentIdx = 5
        val regionIdx = 1
        val sizeIdx = if (category == PkgjCategory.GAMES || category == PkgjCategory.DEMOS) 8 else 7
        val versionIdx = if (category == PkgjCategory.GAMES || category == PkgjCategory.DEMOS) 11 else -1

        reader.readLine() // skip header
        val list = ArrayList<PkgjItem>(4096)
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) continue
            val fields = line.removeSuffix("\r").split('\t')
            if (fields.size <= maxOf(regionIdx, nameIdx, urlIdx, contentIdx)) continue
            val url = fields[urlIdx].trim()
            if (!url.startsWith("http", ignoreCase = true)) continue
            val title = fields[nameIdx].trim()
            val contentId = fields[contentIdx].trim()
            if (title.isEmpty() || contentId.length < 16) continue
            val titleId = contentId.substring(7, 16)
            val region = fields[regionIdx].trim()
            val zrif = fields.getOrNull(licenseIdx)?.trim().orEmpty()
            val sizeBytes = fields.getOrNull(sizeIdx)?.trim()?.toLongOrNull() ?: 0L
            val version = if (versionIdx >= 0) fields.getOrNull(versionIdx)?.trim().orEmpty() else ""
            list.add(
                PkgjItem(
                    category = category,
                    titleId = titleId,
                    contentId = contentId,
                    region = region,
                    title = title,
                    url = url,
                    sizeBytes = sizeBytes,
                    zrif = zrif,
                    version = version
                )
            )
        }
        return list.sortedBy { it.title.lowercase() }
    }
}
