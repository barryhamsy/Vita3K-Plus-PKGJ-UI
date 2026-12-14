package org.vita3k.emulator.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object FirmwareAutoInstaller {
    // Official Sony PS Vita 3.74 PUP + Vita3K preinstall/font packages
    private const val MAIN_FW_URL =
        "http://dus01.psp2.update.playstation.net/update/psp2/image/2022_0209/rel_f2c7b12fe85496ec88a0391b514d6e3b/PSP2UPDAT.PUP"

    suspend fun downloadAndInstallAll(
        context: Context,
        currentState: FirmwareInstallState,
        onProgress: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "auto_fw").apply { mkdirs() }
            try {
                if (!currentState.components.preinstalled) {
                    val preFile = File(cacheDir, "PSVUPDAT.PUP")
                    onProgress("Downloading preinstall firmware...")
                    downloadFile(FirmwareLinks.PREINSTALL_URL, preFile) { pct ->
                        onProgress("Downloading preinstall ($pct%)...")
                    }
                    onProgress("Installing preinstall firmware...")
                    val fwVer = InstallRepository.installFirmware(preFile.absolutePath) { pct, _ ->
                        onProgress("Installing preinstall ($pct%)...")
                    }
                    if (fwVer.isBlank()) error("Failed to install preinstall firmware")
                }

                if (!currentState.components.main) {
                    val mainFile = File(cacheDir, "PSP2UPDAT_MAIN.PUP")
                    onProgress("Downloading system firmware...")
                    downloadFile(MAIN_FW_URL, mainFile) { pct ->
                        onProgress("Downloading firmware ($pct%)...")
                    }
                    onProgress("Installing system firmware...")
                    val fwVer = InstallRepository.installFirmware(mainFile.absolutePath) { pct, _ ->
                        onProgress("Installing firmware ($pct%)...")
                    }
                    if (fwVer.isBlank()) error("Failed to install system firmware")
                }

                if (!currentState.components.fontPackage) {
                    val fontFile = File(cacheDir, "PSP2UPDAT_FONT.PUP")
                    onProgress("Downloading font package...")
                    downloadFile(FirmwareLinks.FONT_PACKAGE_URL, fontFile) { pct ->
                        onProgress("Downloading fonts ($pct%)...")
                    }
                    onProgress("Installing font package...")
                    val fwVer = InstallRepository.installFirmware(fontFile.absolutePath) { pct, _ ->
                        onProgress("Installing fonts ($pct%)...")
                    }
                    if (fwVer.isBlank()) error("Failed to install font package")
                }
            } finally {
                cacheDir.deleteRecursively()
            }
        }
    }

    private fun downloadFile(urlStr: String, dest: File, onPercent: (Int) -> Unit) {
        var currentUrl = urlStr
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "Vita3K-Plus/1.5")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: error("Redirect without Location")
                conn.disconnect()
                currentUrl = URL(URL(currentUrl), loc).toString()
                redirects++
                if (redirects > 8) error("Too many redirects")
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                error("HTTP $code downloading $currentUrl")
            }
            break
        }

        val total = conn.contentLengthLong
        var downloaded = 0L
        var lastPct = -1
        conn.inputStream.use { input ->
            dest.outputStream().use { output ->
                val buf = ByteArray(32 * 1024)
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
        conn.disconnect()
    }
}
