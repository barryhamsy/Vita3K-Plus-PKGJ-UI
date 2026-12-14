package org.pkgj.android

import android.content.Context
import org.vita3k.emulator.data.AppStorage
import java.io.File

object VitaInstallTracker {
    fun downloadDir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "pkgj_downloads").apply { mkdirs() }
    }

    fun pkgFileFor(context: Context, item: PkgjItem): File {
        val safeName = item.contentId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(downloadDir(context), "$safeName.pkg")
    }

    fun resolvePkgPath(context: Context, item: PkgjItem): String? {
        val direct = pkgFileFor(context, item)
        if (direct.isFile && direct.length() > 0L) return direct.absolutePath
        val dir = downloadDir(context)
        val match = dir.listFiles()?.firstOrNull { file ->
            file.isFile &&
                file.extension.equals("pkg", ignoreCase = true) &&
                (file.name.contains(item.contentId, ignoreCase = true) ||
                    file.name.contains(item.titleId, ignoreCase = true))
        }
        return match?.absolutePath
    }

    fun isInstalled(context: Context, titleId: String, installedIds: Set<String>): Boolean {
        if (titleId in installedIds) return true
        val root = AppStorage.storageRootPath(context)
        val appDir = File(root, "vita/ux0/app/$titleId")
        return appDir.isDirectory && File(appDir, "eboot.bin").exists()
    }
}
