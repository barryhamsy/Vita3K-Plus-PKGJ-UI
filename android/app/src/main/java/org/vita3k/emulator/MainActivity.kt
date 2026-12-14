package org.vita3k.emulator

import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.vita3k.emulator.data.AppInfo
import org.vita3k.emulator.data.AppStorage
import org.vita3k.emulator.ui.navigation.AppNavigation
import org.vita3k.emulator.ui.theme.Vita3KTheme
import org.vita3k.emulator.ui.vita.VitaControllerBus
import org.vita3k.emulator.ui.viewmodel.AppsListViewModel
import org.vita3k.emulator.ui.viewmodel.InstallViewModel
import org.vita3k.emulator.ui.viewmodel.SettingsViewModel
import org.vita3k.emulator.ui.viewmodel.UserManagementViewModel

class MainActivity : AppCompatActivity() {
    private val appsListViewModel: AppsListViewModel by viewModels()
    private val installViewModel: InstallViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val userManagementViewModel: UserManagementViewModel by viewModels()

    private val emulatorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (appsListViewModel.initialized) {
            appsListViewModel.reloadAppsList()
        }
    }

    private var pendingFolderCallback: ((String?) -> Unit)? = null
    private var pendingFileCallback: ((String?) -> Unit)? = null
    private var pendingArchiveFolderCallback: ((List<String>) -> Unit)? = null
    private var pendingInstallFileExtensions: Set<String>? = null
    private var pendingArchiveFolderExtensions: Set<String>? = null
    private var pendingStorageAction: (() -> Unit)? = null

    private val folderPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (StorageAccess.hasStorageAccess(this)) {
            launchPendingStorageAction()
        } else {
            cancelPendingStorageRequest()
        }
    }

    private val manageFolderAccessLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (StorageAccess.hasStorageAccess(this)) {
            launchPendingStorageAction()
        } else {
            cancelPendingStorageRequest()
        }
    }

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val selectedPath = if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri -> StorageAccess.resolveUriToPath(this, uri) }
        } else {
            null
        }
        val validatedPath = selectedPath?.takeIf { path ->
            pendingInstallFileExtensions?.let { allowed ->
                StorageAccess.matchesAllowedExtension(path, allowed)
            } ?: true
        }
        dispatchFileResult(validatedPath)
    }

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (pendingArchiveFolderCallback != null) {
            val selectedPaths = if (result.resultCode == RESULT_OK) {
                result.data?.data?.let { treeUri ->
                    StorageAccess.resolveTreeFilePaths(
                        context = this,
                        treeUri = treeUri,
                        allowedExtensions = pendingArchiveFolderExtensions ?: emptySet()
                    )
                } ?: emptyList()
            } else {
                emptyList()
            }
            dispatchArchiveFolderResult(selectedPaths)
            return@registerForActivityResult
        }

        val selectedPath = if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri -> StorageAccess.resolveTreeUriToPath(this, uri) }
        } else {
            null
        }
        dispatchFolderResult(selectedPath)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        applyImmersiveFullscreen()
        prepareFrontendRuntime()
        setTheme(R.style.Theme_Vita3K)

        val storagePath = AppStorage.storageRootPath(this)
        appsListViewModel.initialize(storagePath)

        setContent {
            Vita3KTheme {
                AppNavigation(
                    appsListViewModel = appsListViewModel,
                    installViewModel = installViewModel,
                    settingsViewModel = settingsViewModel,
                    userManagementViewModel = userManagementViewModel,
                    onAppLaunch = { app -> launchApp(app.titleId, app.title) },
                    onCreateAppShortcut = { app -> createAppShortcut(app) }
                )
            }
        }
    }

    fun requestStorageFolderChange(onResult: (String?) -> Unit) {
        requestFolderPath(onResult)
    }

    fun requestFolderPath(onResult: (String?) -> Unit) {
        pendingFolderCallback = onResult
        pendingFileCallback = null
        pendingArchiveFolderCallback = null
        pendingInstallFileExtensions = null
        pendingArchiveFolderExtensions = null
        pendingStorageAction = { launchFolderPicker() }
        ensureStorageAccess()
    }

    fun requestFilePath(mimeTypes: Array<String>, onResult: (String?) -> Unit) {
        pendingFileCallback = onResult
        pendingFolderCallback = null
        pendingArchiveFolderCallback = null
        pendingInstallFileExtensions = null
        pendingArchiveFolderExtensions = null
        pendingStorageAction = { launchFilePicker(mimeTypes) }
        ensureStorageAccess()
    }

    fun requestInstallFilePath(
        allowedExtensions: Set<String>,
        onResult: (String?) -> Unit
    ) {
        pendingFileCallback = onResult
        pendingFolderCallback = null
        pendingArchiveFolderCallback = null
        pendingInstallFileExtensions = allowedExtensions
        pendingArchiveFolderExtensions = null
        pendingStorageAction = { launchInstallFilePicker() }
        ensureStorageAccess()
    }

    fun requestArchiveFolderPaths(
        allowedExtensions: Set<String>,
        onResult: (List<String>) -> Unit
    ) {
        pendingFileCallback = null
        pendingFolderCallback = null
        pendingArchiveFolderCallback = onResult
        pendingInstallFileExtensions = null
        pendingArchiveFolderExtensions = allowedExtensions
        pendingStorageAction = { launchInstallFolderPicker() }
        ensureStorageAccess()
    }

    fun runWithStorageAccess(onGranted: () -> Unit) {
        pendingFileCallback = null
        pendingFolderCallback = null
        pendingArchiveFolderCallback = null
        pendingInstallFileExtensions = null
        pendingArchiveFolderExtensions = null
        pendingStorageAction = onGranted
        ensureStorageAccess()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
        prepareFrontendRuntime()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
        }
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private var lastMotionDx = 0
    private var lastMotionDy = 0

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (VitaControllerBus.isActive && VitaControllerBus.isHandledKey(event.keyCode)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                VitaControllerBus.dispatchKey(event.keyCode)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
        if (isJoystick && VitaControllerBus.isActive) {
            if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                lastMotionDx = 0
                lastMotionDy = 0
                return true
            }
            if (event.action == MotionEvent.ACTION_MOVE) {
                val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
                val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
                val stickX = event.getAxisValue(MotionEvent.AXIS_X)
                val stickY = event.getAxisValue(MotionEvent.AXIS_Y)

                val rawX = if (kotlin.math.abs(hatX) > 0.35f) hatX else stickX
                val rawY = if (kotlin.math.abs(hatY) > 0.35f) hatY else stickY
                val dx = when {
                    rawX < -0.5f -> -1
                    rawX > 0.5f -> 1
                    kotlin.math.abs(rawX) < 0.35f -> 0
                    else -> lastMotionDx
                }
                val dy = when {
                    rawY < -0.5f -> -1
                    rawY > 0.5f -> 1
                    kotlin.math.abs(rawY) < 0.35f -> 0
                    else -> lastMotionDy
                }
                if (dx != lastMotionDx || dy != lastMotionDy) {
                    lastMotionDx = dx
                    lastMotionDy = dy
                    if (VitaControllerBus.dispatchDirection(dx, dy)) {
                        return true
                    }
                }
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun ensureStorageAccess() {
        if (StorageAccess.hasStorageAccess(this)) {
            launchPendingStorageAction()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manageFolderAccessLauncher.launch(StorageAccess.createManageAllFilesIntent(this))
            return
        }

        folderPermissionLauncher.launch(StorageAccess.missingStoragePermissions(this))
    }

    private fun launchApp(titleId: String, appTitle: String) {
        emulatorLauncher.launch(Emulator.createLaunchIntent(this, titleId, appTitle))
    }

    private fun createAppShortcut(app: AppInfo) {
        val created = Emulator.createShortcut(this, app.titleId, app.title, app.iconFile)
        val messageResId = if (created) {
            R.string.shortcut_create_requested
        } else {
            R.string.shortcut_create_unsupported
        }
        Toast.makeText(this, getString(messageResId), Toast.LENGTH_SHORT).show()
    }

    private fun launchFilePicker(mimeTypes: Array<String>) {
        filePickerLauncher.launch(StorageAccess.createFilePickerIntent(mimeTypes))
    }

    private fun launchInstallFilePicker() {
        filePickerLauncher.launch(StorageAccess.createInstallFilePickerIntent())
    }

    private fun launchFolderPicker() {
        folderPickerLauncher.launch(StorageAccess.createFolderPickerIntent())
    }

    private fun launchInstallFolderPicker() {
        folderPickerLauncher.launch(StorageAccess.createInstallFolderPickerIntent())
    }

    private fun launchPendingStorageAction() {
        val action = pendingStorageAction ?: return
        pendingStorageAction = null
        action.invoke()
    }

    private fun cancelPendingStorageRequest() {
        pendingStorageAction = null
        dispatchFileResult(null)
        dispatchFolderResult(null)
        dispatchArchiveFolderResult(emptyList())
    }

    private fun dispatchFolderResult(path: String?) {
        val callback = pendingFolderCallback
        pendingFolderCallback = null
        callback?.invoke(path?.takeIf { it.isNotBlank() })
    }

    private fun dispatchFileResult(path: String?) {
        val callback = pendingFileCallback
        pendingFileCallback = null
        pendingInstallFileExtensions = null
        callback?.invoke(path?.takeIf { it.isNotBlank() })
    }

    private fun dispatchArchiveFolderResult(paths: List<String>) {
        val callback = pendingArchiveFolderCallback
        pendingArchiveFolderCallback = null
        pendingArchiveFolderExtensions = null
        callback?.invoke(paths)
    }

    private fun prepareFrontendRuntime() {
        NativeLib.prepareFrontend()
    }
}
