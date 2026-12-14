package org.pkgj.android

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.vita3k.emulator.data.InstallRepository
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class PkgjItemStatus(
    val downloading: Boolean = false,
    val installing: Boolean = false,
    val progress: Int = 0,
    val error: String? = null
)

class PkgjManager(
    private val context: Context,
    private val onInstalledCallback: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var selectedCategory by mutableStateOf(PkgjCategory.GAMES)
        private set
    var items by mutableStateOf<List<PkgjItem>>(emptyList())
        private set
    var loadingCatalog by mutableStateOf(false)
        private set
    var catalogError by mutableStateOf<String?>(null)
        private set
    var searchQuery by mutableStateOf("")
        private set

    val itemStatuses = mutableStateMapOf<String, PkgjItemStatus>()

    fun selectCategory(category: PkgjCategory, forceRefresh: Boolean = false) {
        selectedCategory = category
        loadCatalog(forceRefresh)
    }

    fun updateSearch(query: String) {
        searchQuery = query
    }

    fun loadCatalog(forceRefresh: Boolean = false) {
        if (loadingCatalog) return
        loadingCatalog = true
        catalogError = null
        scope.launch {
            try {
                items = PkgjCatalog.loadCategory(context, selectedCategory, forceRefresh)
            } catch (e: Exception) {
                catalogError = e.message ?: "Failed to load catalog"
            } finally {
                loadingCatalog = false
            }
        }
    }

    fun downloadAndAutoInstall(item: PkgjItem) {
        val key = item.contentId
        val current = itemStatuses[key]
        if (current?.downloading == true || current?.installing == true) return

        itemStatuses[key] = PkgjItemStatus(downloading = true, progress = 0)
        scope.launch {
            try {
                val dest = VitaInstallTracker.pkgFileFor(context, item)
                withContext(Dispatchers.IO) {
                    downloadPkg(item.url, dest) { pct ->
                        itemStatuses[key] = PkgjItemStatus(downloading = true, progress = pct)
                    }
                }
                installDownloadedPkg(item, dest.absolutePath)
            } catch (e: Exception) {
                itemStatuses[key] = PkgjItemStatus(error = e.message ?: "Download failed")
            }
        }
    }

    fun installDownloaded(item: PkgjItem) {
        val pkgPath = VitaInstallTracker.resolvePkgPath(context, item) ?: return
        val key = item.contentId
        if (itemStatuses[key]?.installing == true) return
        scope.launch {
            installDownloadedPkg(item, pkgPath)
        }
    }

    fun autoInstallPending(installedTitleIds: Set<String>) {
        val dir = VitaInstallTracker.downloadDir(context)
        val pkgFiles = dir.listFiles()?.filter {
            it.isFile && it.extension.equals("pkg", ignoreCase = true) && it.length() > 0L
        }.orEmpty()
        if (pkgFiles.isEmpty()) return

        scope.launch {
            val cachedItems = withContext(Dispatchers.IO) {
                PkgjCategory.entries.flatMap { cat ->
                    runCatching { PkgjCatalog.loadCategory(context, cat, forceRefresh = false) }
                        .getOrDefault(emptyList())
                }
            }
            for (pkg in pkgFiles) {
                val matched = cachedItems.firstOrNull { item ->
                    pkg.name.contains(item.contentId, ignoreCase = true) ||
                        pkg.name.contains(item.titleId, ignoreCase = true)
                }
                if (matched != null && VitaInstallTracker.isInstalled(context, matched.titleId, installedTitleIds)) {
                    continue
                }
                val zrif = matched?.zrif?.takeIf { it.isNotBlank() }
                    ?: InstallRepository.findPkgZrif(pkg.absolutePath)
                if (zrif.isBlank()) continue
                val ok = InstallRepository.installPkg(pkg.absolutePath, zrif) { _, _ -> }
                if (ok) {
                    runCatching { pkg.delete() }
                    onInstalledCallback()
                }
            }
        }
    }

    private suspend fun installDownloadedPkg(item: PkgjItem, pkgPath: String) {
        val key = item.contentId
        itemStatuses[key] = PkgjItemStatus(installing = true, progress = 0)
        try {
            val zrif = item.zrif.ifBlank { InstallRepository.findPkgZrif(pkgPath) }
            val ok = InstallRepository.installPkg(pkgPath, zrif) { pct, _ ->
                itemStatuses[key] = PkgjItemStatus(installing = true, progress = pct)
            }
            if (ok) {
                runCatching { File(pkgPath).delete() }
                itemStatuses.remove(key)
                onInstalledCallback()
            } else {
                itemStatuses[key] = PkgjItemStatus(error = "Install failed (check zRIF/storage)")
            }
        } catch (e: Exception) {
            itemStatuses[key] = PkgjItemStatus(error = e.message ?: "Install failed")
        }
    }

    private fun downloadPkg(urlStr: String, dest: File, onPercent: (Int) -> Unit) {
        val tmp = File(dest.parentFile, "${dest.name}.part")
        var currentUrl = urlStr
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "Vita3K-Plus-PKGj/1.5")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location")
                conn.disconnect()
                currentUrl = URL(URL(currentUrl), loc).toString()
                redirects++
                if (redirects > 8) error("Too many redirects")
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                error("HTTP $code")
            }
            break
        }

        val total = conn.contentLengthLong
        var downloaded = 0L
        var lastPct = -1
        try {
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onPercent(pct)
                            }
                        }
                    }
                }
            }
            if (dest.exists()) dest.delete()
            tmp.renameTo(dest)
        } finally {
            conn.disconnect()
            if (tmp.exists()) tmp.delete()
        }
    }
}
