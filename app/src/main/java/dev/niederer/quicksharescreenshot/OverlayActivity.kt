package dev.niederer.quicksharescreenshot

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class OverlayActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private val handler = Handler(Looper.getMainLooper())

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            startScreenCapture(result.resultCode, result.data!!)
        } else {
            Toast.makeText(this, R.string.permission_media_projection, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(this)) {
            checkMediaProjectionPermission()
        } else {
            Toast.makeText(this, R.string.permission_overlay_required, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make activity completely invisible
        supportActionBar?.hide()
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_FULLSCREEN
        )
        window.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        )

        settings = SettingsManager.getInstance(this)

        if (!Settings.canDrawOverlays(this)) {
            // Need to be touchable for permission dialog
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            requestOverlayPermission()
        } else {
            handler.postDelayed({
                checkMediaProjectionPermission()
            }, settings.captureDelay.toLong())
        }
    }

    private fun requestOverlayPermission() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_overlay_required)
            .setMessage(R.string.permission_overlay_rationale)
            .setPositiveButton(R.string.grant_permission) { _, _ ->
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                overlayPermissionLauncher.launch(intent)
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun checkMediaProjectionPermission() {
        // Need to be touchable for permission dialog
        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun startScreenCapture(resultCode: Int, data: Intent) {
        ScreenCaptureService.captureCallback = { capturedPath ->
            runOnUiThread {
                if (capturedPath != null) {
                    launchCropActivity(capturedPath)
                } else {
                    Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }

        ScreenCaptureService.startCapture(this, resultCode, data)
    }

    private fun launchCropActivity(imagePath: String) {
        val intent = Intent(this, CropActivity::class.java).apply {
            putExtra(CropActivity.EXTRA_IMAGE_PATH, imagePath)
        }
        startActivity(intent)
        finish()
    }
}
