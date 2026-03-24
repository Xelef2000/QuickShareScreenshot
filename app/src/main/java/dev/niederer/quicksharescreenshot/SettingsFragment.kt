package dev.niederer.quicksharescreenshot

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat

class SettingsFragment : PreferenceFragmentCompat() {

    private lateinit var settings: SettingsManager

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                handleFolderSelection(uri)
            }
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        settings = SettingsManager.getInstance(requireContext())
        setPreferencesFromResource(R.xml.preferences, rootKey)
        setupPreferences()
    }

    private fun setupPreferences() {
        // Auto-send after crop
        findPreference<SwitchPreferenceCompat>("auto_send_after_crop")?.apply {
            isChecked = settings.autoSendAfterCrop
            setOnPreferenceChangeListener { _, newValue ->
                settings.autoSendAfterCrop = newValue as Boolean
                true
            }
        }

        // Target app
        findPreference<Preference>("target_app")?.apply {
            updateTargetAppSummary(this)
            setOnPreferenceClickListener {
                showTargetAppDialog()
                true
            }
        }

        // Delete after send
        findPreference<SwitchPreferenceCompat>("delete_after_send")?.apply {
            isChecked = settings.deleteAfterSend
            setOnPreferenceChangeListener { _, newValue ->
                settings.deleteAfterSend = newValue as Boolean
                true
            }
        }

        // Delete after save
        findPreference<SwitchPreferenceCompat>("delete_after_save")?.apply {
            isChecked = settings.deleteAfterSave
            setOnPreferenceChangeListener { _, newValue ->
                settings.deleteAfterSave = newValue as Boolean
                true
            }
        }

        // Save folder
        findPreference<Preference>("save_folder")?.apply {
            summary = settings.saveFolder
            setOnPreferenceClickListener {
                openFolderPicker()
                true
            }
        }

        // Capture delay
        findPreference<SeekBarPreference>("capture_delay")?.apply {
            min = 100
            max = 2000
            value = settings.captureDelay
            summary = getString(R.string.capture_delay_summary, settings.captureDelay)
            setOnPreferenceChangeListener { pref, newValue ->
                val delay = newValue as Int
                settings.captureDelay = delay
                pref.summary = getString(R.string.capture_delay_summary, delay)
                true
            }
        }

        // Image format
        findPreference<ListPreference>("image_format")?.apply {
            value = settings.imageFormat
            setOnPreferenceChangeListener { _, newValue ->
                settings.imageFormat = newValue as String
                updateJpegQualityVisibility()
                true
            }
        }

        // JPEG quality
        findPreference<SeekBarPreference>("jpeg_quality")?.apply {
            min = 1
            max = 100
            value = settings.jpegQuality
            summary = getString(R.string.jpeg_quality_summary, settings.jpegQuality)
            setOnPreferenceChangeListener { pref, newValue ->
                val quality = newValue as Int
                settings.jpegQuality = quality
                pref.summary = getString(R.string.jpeg_quality_summary, quality)
                true
            }
        }

        updateJpegQualityVisibility()
    }

    private fun updateTargetAppSummary(preference: Preference) {
        preference.summary = if (settings.hasTargetApp()) {
            settings.targetAppName ?: settings.targetAppPackage
        } else {
            getString(R.string.target_app_chooser)
        }
    }

    private fun showTargetAppDialog() {
        val apps = ShareHelper.getShareableApps(requireContext())
        val appNames = listOf(getString(R.string.target_app_chooser)) + apps.map { it.appName }

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.target_app)
            .setItems(appNames.toTypedArray()) { _, which ->
                if (which == 0) {
                    settings.clearTargetApp()
                } else {
                    val selectedApp = apps[which - 1]
                    settings.targetAppPackage = selectedApp.packageName
                    settings.targetAppName = selectedApp.appName
                }
                findPreference<Preference>("target_app")?.let { updateTargetAppSummary(it) }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun openFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        folderPickerLauncher.launch(intent)
    }

    private fun handleFolderSelection(uri: Uri) {
        requireContext().contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )

        val docId = DocumentsContract.getTreeDocumentId(uri)
        val path = docId.substringAfter("primary:")
        val fullPath = "/storage/emulated/0/$path"

        settings.saveFolder = fullPath
        findPreference<Preference>("save_folder")?.summary = fullPath
    }

    private fun updateJpegQualityVisibility() {
        findPreference<SeekBarPreference>("jpeg_quality")?.isVisible = settings.isJpeg
    }
}
