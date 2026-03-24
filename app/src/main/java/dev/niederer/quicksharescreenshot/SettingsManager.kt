package dev.niederer.quicksharescreenshot

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import androidx.core.content.edit
import java.io.File

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "quickshare_settings"

        // Send behavior
        private const val KEY_AUTO_SEND_AFTER_CROP = "auto_send_after_crop"
        private const val KEY_TARGET_APP_PACKAGE = "target_app_package"
        private const val KEY_TARGET_APP_NAME = "target_app_name"

        // File handling
        private const val KEY_DELETE_AFTER_SEND = "delete_after_send"
        private const val KEY_DELETE_AFTER_SAVE = "delete_after_save"
        private const val KEY_SAVE_FOLDER = "save_folder"

        // Screenshot
        private const val KEY_CAPTURE_DELAY = "capture_delay"
        private const val KEY_IMAGE_FORMAT = "image_format"
        private const val KEY_JPEG_QUALITY = "jpeg_quality"

        // Defaults
        private const val DEFAULT_AUTO_SEND = false
        private const val DEFAULT_DELETE_AFTER_SEND = false
        private const val DEFAULT_DELETE_AFTER_SAVE = false
        private const val DEFAULT_CAPTURE_DELAY = 300
        private const val DEFAULT_IMAGE_FORMAT = "PNG"
        private const val DEFAULT_JPEG_QUALITY = 90

        const val FORMAT_PNG = "PNG"
        const val FORMAT_JPEG = "JPEG"

        @Volatile
        private var instance: SettingsManager? = null

        fun getInstance(context: Context): SettingsManager {
            return instance ?: synchronized(this) {
                instance ?: SettingsManager(context.applicationContext).also { instance = it }
            }
        }
    }

    // Send behavior
    var autoSendAfterCrop: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SEND_AFTER_CROP, DEFAULT_AUTO_SEND)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_SEND_AFTER_CROP, value) }

    var targetAppPackage: String?
        get() = prefs.getString(KEY_TARGET_APP_PACKAGE, null)
        set(value) = prefs.edit { putString(KEY_TARGET_APP_PACKAGE, value) }

    var targetAppName: String?
        get() = prefs.getString(KEY_TARGET_APP_NAME, null)
        set(value) = prefs.edit { putString(KEY_TARGET_APP_NAME, value) }

    // File handling
    var deleteAfterSend: Boolean
        get() = prefs.getBoolean(KEY_DELETE_AFTER_SEND, DEFAULT_DELETE_AFTER_SEND)
        set(value) = prefs.edit { putBoolean(KEY_DELETE_AFTER_SEND, value) }

    var deleteAfterSave: Boolean
        get() = prefs.getBoolean(KEY_DELETE_AFTER_SAVE, DEFAULT_DELETE_AFTER_SAVE)
        set(value) = prefs.edit { putBoolean(KEY_DELETE_AFTER_SAVE, value) }

    var saveFolder: String
        get() = prefs.getString(KEY_SAVE_FOLDER, defaultSaveFolder) ?: defaultSaveFolder
        set(value) = prefs.edit { putString(KEY_SAVE_FOLDER, value) }

    // Screenshot
    var captureDelay: Int
        get() = prefs.getInt(KEY_CAPTURE_DELAY, DEFAULT_CAPTURE_DELAY)
        set(value) = prefs.edit { putInt(KEY_CAPTURE_DELAY, value.coerceIn(100, 2000)) }

    var imageFormat: String
        get() = prefs.getString(KEY_IMAGE_FORMAT, DEFAULT_IMAGE_FORMAT) ?: DEFAULT_IMAGE_FORMAT
        set(value) = prefs.edit { putString(KEY_IMAGE_FORMAT, value) }

    var jpegQuality: Int
        get() = prefs.getInt(KEY_JPEG_QUALITY, DEFAULT_JPEG_QUALITY)
        set(value) = prefs.edit { putInt(KEY_JPEG_QUALITY, value.coerceIn(1, 100)) }

    // Computed properties
    val defaultSaveFolder: String
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "QuickShare"
        ).absolutePath

    val tempFolder: String
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "QuickShare/.temp"
        ).absolutePath

    val tempFilePath: String
        get() = File(tempFolder, ".temp_capture.${imageFormat.lowercase()}").absolutePath

    val isPng: Boolean
        get() = imageFormat == FORMAT_PNG

    val isJpeg: Boolean
        get() = imageFormat == FORMAT_JPEG

    fun hasTargetApp(): Boolean = !targetAppPackage.isNullOrEmpty()

    fun clearTargetApp() {
        targetAppPackage = null
        targetAppName = null
    }
}
