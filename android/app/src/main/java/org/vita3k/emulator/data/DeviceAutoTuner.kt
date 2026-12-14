package org.vita3k.emulator.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.vita3k.emulator.NativeLib

object DeviceAutoTuner {
    private const val PREFS_NAME = "vita3k_auto_detect"
    private const val KEY_AUTO_TUNED = "device_auto_tuned_v1"

    data class TuneSummary(
        val profileName: String,
        val resolutionMultiplier: Float,
        val memoryMapping: String,
        val anisotropicFiltering: Int,
        val screenFilter: String,
        val asyncPipelineCompilation: Boolean,
        val turboMode: Boolean,
        val customDriverName: String
    )

    private val heavy3dKeywords = listOf(
        "need for speed", "most wanted", "killzone", "borderlands", "uncharted",
        "assassin", "gravity rush", "god of war", "metal gear", "wipeout",
        "fifa", "asphalt", "batman", "ninja gaiden", "resident evil", "ys ",
        "toukiden", "freedom wars", "soul sacrifice", "dragon quest", "atelier",
        "tales of", "trails of", "valkyria", "dynasty warriors", "samurai warriors"
    )

    private val turnipPreferredTitleIds = setOf(
        "PCSE00481", // FIFA 15
        "PCSB00607", // FIFA 15 EU
        "PCSE00283", // FIFA 14
        "PCSB00339"  // Active Soccer 2 DX / similar
    )

    private val light2dKeywords = listOf(
        "10 second ninja", "1001 spikes", "36 fragments", "7'scarlet",
        "hotline", "shovel knight", "celeste", "undertale", "stardew",
        "steins;gate", "danganronpa", "rayman", "guacamelee", "spelunky",
        "super meat boy", "binding of isaac", "crypt of the necrodancer",
        "axiom verge", "iconoclasts", "risk of rain", "shantae"
    )

    suspend fun applyIfFirstRun(context: Context): TuneSummary? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_AUTO_TUNED, false)) {
            return null
        }
        return applyOptimalSettings(context).also {
            if (it != null) {
                prefs.edit().putBoolean(KEY_AUTO_TUNED, true).apply()
            }
        }
    }

    suspend fun applyForGameIfUnconfigured(context: Context, app: AppInfo): TuneSummary? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val gameKey = "game_auto_${app.titleId}"
        if (prefs.getBoolean(gameKey, false) || NativeLib.hasCustomConfig(app.titleId)) {
            return@withContext null
        }
        runCatching {
            val snapshot = SettingsRepository.load(titleId = app.titleId)
            val summary = computeProfile(context, snapshot, app)
            val cfg = snapshot.config
            applySummaryToConfig(cfg, summary)
            SettingsRepository.save(routeTitleId = app.titleId, effectiveTitleId = app.titleId, config = cfg)
            prefs.edit().putBoolean(gameKey, true).apply()
            summary
        }.getOrNull()
    }

    suspend fun applyOptimalSettings(context: Context, app: AppInfo? = null): TuneSummary? = withContext(Dispatchers.IO) {
        runCatching {
            val titleId = app?.titleId
            val snapshot = SettingsRepository.load(titleId = titleId)
            val summary = computeProfile(context, snapshot, app)
            val cfg = snapshot.config
            applySummaryToConfig(cfg, summary)
            SettingsRepository.save(routeTitleId = titleId, effectiveTitleId = titleId, config = cfg)
            if (titleId == null) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_AUTO_TUNED, true)
                    .apply()
            }
            summary
        }.getOrNull()
    }

    private fun applySummaryToConfig(cfg: EmulatorConfig, summary: TuneSummary) {
        cfg.cpuOpt = true
        cfg.accurateThreadScheduling = true
        cfg.backendRenderer = "Vulkan"
        cfg.highAccuracy = true
        cfg.disableSurfaceSync = false
        cfg.asyncPipelineCompilation = summary.asyncPipelineCompilation
        cfg.shaderCache = true
        cfg.textureCache = true
        cfg.memoryMapping = summary.memoryMapping
        cfg.resolutionMultiplier = summary.resolutionMultiplier
        cfg.anisotropicFiltering = summary.anisotropicFiltering
        cfg.screenFilter = summary.screenFilter
        cfg.turboMode = summary.turboMode
        if (summary.customDriverName.isNotEmpty()) {
            cfg.customDriverName = summary.customDriverName
        }
    }

    private fun computeProfile(context: Context, snapshot: SettingsSnapshot, app: AppInfo?): TuneSummary {
        val memInfo = ActivityManager.MemoryInfo()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val isQualcomm = snapshot.showCustomDriverOptions ||
            Build.HARDWARE.contains("qcom", ignoreCase = true) ||
            Build.BOARD.contains("kona", ignoreCase = true) ||
            Build.BOARD.contains("lahaina", ignoreCase = true) ||
            Build.BOARD.contains("taro", ignoreCase = true) ||
            Build.BOARD.contains("kalama", ignoreCase = true)

        val mask = snapshot.supportedMemoryMappingMask
        val bestMapping = when {
            (mask and (1 shl 4)) != 0 -> "native-buffer"
            (mask and (1 shl 3)) != 0 -> "page-table"
            (mask and (1 shl 1)) != 0 -> "double-buffer"
            else -> "disabled"
        }

        val lowerTitle = app?.title?.lowercase().orEmpty()
        val isHeavy3d = heavy3dKeywords.any { lowerTitle.contains(it) }
        val isLight2d = light2dKeywords.any { lowerTitle.contains(it) }

        val bestRes = when {
            isHeavy3d && isQualcomm && totalRamGb >= 5.5 -> 1.5f
            isHeavy3d -> 1.0f
            isLight2d && totalRamGb >= 3.5 -> 2.0f
            isQualcomm && totalRamGb >= 5.5 -> 2.0f
            totalRamGb >= 3.5 -> 1.5f
            else -> 1.0f
        }

        val bestAniso = when {
            isQualcomm && totalRamGb >= 5.5 -> 4
            totalRamGb >= 3.5 -> 2
            else -> 1
        }

        val bestFilter = if (bestRes < 2.0f) "FSR" else "Bilinear"
        val asyncPipe = isLight2d && !isHeavy3d
        val enableTurbo = snapshot.showTurboModeOption && isQualcomm

        val installedTurnip = snapshot.installedCustomDrivers.firstOrNull {
            it.contains("turnip", ignoreCase = true)
        }.orEmpty()
        val preferredDriver = if (app != null && app.titleId in turnipPreferredTitleIds && installedTurnip.isNotEmpty()) {
            installedTurnip
        } else {
            ""
        }

        val tier = when {
            app == null -> if (isQualcomm) "Qualcomm Adreno (${"%.1f".format(totalRamGb)} GB)" else "Standard (${"%.1f".format(totalRamGb)} GB)"
            isHeavy3d -> "${app.title} (Heavy 3D)"
            isLight2d -> "${app.title} (2D / Crisp)"
            else -> "${app.title} (Balanced)"
        }

        return TuneSummary(
            profileName = tier,
            resolutionMultiplier = bestRes,
            memoryMapping = bestMapping,
            anisotropicFiltering = bestAniso,
            screenFilter = bestFilter,
            asyncPipelineCompilation = asyncPipe,
            turboMode = enableTurbo,
            customDriverName = preferredDriver
        )
    }
}
