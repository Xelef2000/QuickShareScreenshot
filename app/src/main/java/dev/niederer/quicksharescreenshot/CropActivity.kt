package dev.niederer.quicksharescreenshot

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class CropActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private var originalImagePath: String? = null
    private var pendingAction: PendingAction = PendingAction.NONE

    private lateinit var cropImageView: CropImageView
    private lateinit var statusText: TextView
    private lateinit var sendButton: Button
    private lateinit var saveButton: Button
    private lateinit var resetButton: Button
    private lateinit var settingsButton: ImageButton
    private lateinit var closeButton: ImageButton

    private enum class PendingAction {
        NONE, SEND, SAVE
    }

    companion object {
        const val EXTRA_IMAGE_PATH = "image_path"
    }

    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        // Settings closed
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hide action bar / title bar
        supportActionBar?.hide()

        setContentView(R.layout.activity_crop)

        settings = SettingsManager.getInstance(this)

        originalImagePath = intent.getStringExtra(EXTRA_IMAGE_PATH)

        if (originalImagePath == null) {
            finish()
            return
        }

        initViews()
        setupClickListeners()

        cropImageView.onSelectionFinalized = {
            if (settings.autoSendAfterCrop) {
                pendingAction = PendingAction.NONE
                performCropAndHandle()
            }
        }

        if (savedInstanceState == null) {
            cropImageView.loadImage(originalImagePath!!)
        }
    }

    private fun initViews() {
        cropImageView = findViewById(R.id.crop_image_view)
        statusText = findViewById(R.id.status_text)
        sendButton = findViewById(R.id.btn_send)
        saveButton = findViewById(R.id.btn_save)
        resetButton = findViewById(R.id.btn_reset)
        settingsButton = findViewById(R.id.btn_settings)
        closeButton = findViewById(R.id.btn_close)
    }

    private fun setupClickListeners() {
        sendButton.setOnClickListener {
            pendingAction = PendingAction.SEND
            performCropAndHandle()
        }

        saveButton.setOnClickListener {
            pendingAction = PendingAction.SAVE
            performCropAndHandle()
        }

        resetButton.setOnClickListener {
            cropImageView.clearSelection()
        }

        settingsButton.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            settingsLauncher.launch(intent)
        }

        closeButton.setOnClickListener {
            deleteTempFiles()
            finish()
        }
    }

    private fun performCropAndHandle() {
        val extension = if (settings.isPng) "png" else "jpg"
        val destFile = File(cacheDir, "cropped_${System.currentTimeMillis()}.$extension")

        val format = if (settings.isPng) Bitmap.CompressFormat.PNG
                     else Bitmap.CompressFormat.JPEG
        val quality = if (settings.isPng) 100 else settings.jpegQuality

        statusText.visibility = View.VISIBLE
        statusText.text = getString(R.string.processing)

        val croppedPath = cropImageView.cropAndSave(destFile, format, quality)

        statusText.visibility = View.GONE

        if (croppedPath != null) {
            handleCropResult(croppedPath)
        } else {
            pendingAction = PendingAction.NONE
        }
    }

    private fun handleCropResult(croppedPath: String) {
        when (pendingAction) {
            PendingAction.SEND -> {
                if (ShareHelper.sendImage(this, croppedPath, settings)) {
                    finish()
                }
            }
            PendingAction.SAVE -> {
                ShareHelper.saveImage(this, croppedPath, settings)
                // Stay open after save
            }
            PendingAction.NONE -> {
                // Auto-send after crop if enabled
                if (settings.autoSendAfterCrop) {
                    if (ShareHelper.sendImage(this, croppedPath, settings)) {
                        finish()
                    }
                }
            }
        }
        pendingAction = PendingAction.NONE
    }

    private fun deleteTempFiles() {
        // Delete temp capture file
        originalImagePath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
        // Delete cropped files in cache
        cacheDir.listFiles()?.filter { it.name.startsWith("cropped_") }?.forEach { it.delete() }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        deleteTempFiles()
        super.onBackPressed()
    }
}
