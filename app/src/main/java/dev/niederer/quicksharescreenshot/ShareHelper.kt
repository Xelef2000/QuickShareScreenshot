package dev.niederer.quicksharescreenshot

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareHelper {

    fun sendImage(context: Context, imagePath: String, settings: SettingsManager): Boolean {
        val file = File(imagePath)
        if (!file.exists()) {
            Toast.makeText(context, R.string.send_failed, Toast.LENGTH_SHORT).show()
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val mimeType = if (settings.isPng) "image/png" else "image/jpeg"

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val targetPackage = settings.targetAppPackage
        if (!targetPackage.isNullOrEmpty()) {
            sendIntent.setPackage(targetPackage)
        }

        return try {
            if (targetPackage.isNullOrEmpty()) {
                val chooser = Intent.createChooser(sendIntent, null)
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            } else {
                sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(sendIntent)
            }

            if (settings.deleteAfterSend) {
                file.delete()
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, R.string.send_failed, Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun saveImage(context: Context, imagePath: String, settings: SettingsManager): String? {
        val sourceFile = File(imagePath)
        if (!sourceFile.exists()) {
            Toast.makeText(context, R.string.save_failed, Toast.LENGTH_SHORT).show()
            return null
        }

        val saveFolder = File(settings.saveFolder)
        if (!saveFolder.exists()) {
            saveFolder.mkdirs()
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val extension = if (settings.isPng) "png" else "jpg"
        val destFile = File(saveFolder, "quickshare_${timestamp}.${extension}")

        return try {
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (settings.deleteAfterSave) {
                sourceFile.delete()
            }

            notifyMediaScanner(context, destFile)

            Toast.makeText(
                context,
                context.getString(R.string.saved_to, saveFolder.name),
                Toast.LENGTH_SHORT
            ).show()

            destFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, R.string.save_failed, Toast.LENGTH_SHORT).show()
            null
        }
    }

    fun deleteTempFile(settings: SettingsManager) {
        val tempFile = File(settings.tempFilePath)
        if (tempFile.exists()) {
            tempFile.delete()
        }
    }

    private fun notifyMediaScanner(context: Context, file: File) {
        val uri = Uri.fromFile(file)
        val intent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, uri)
        context.sendBroadcast(intent)
    }

    fun getShareableApps(context: Context): List<AppInfo> {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
        }

        val packageManager = context.packageManager
        val resolveInfos = packageManager.queryIntentActivities(intent, 0)

        return resolveInfos.map { resolveInfo ->
            AppInfo(
                packageName = resolveInfo.activityInfo.packageName,
                appName = resolveInfo.loadLabel(packageManager).toString(),
                icon = resolveInfo.loadIcon(packageManager)
            )
        }.sortedBy { it.appName.lowercase() }
    }

    data class AppInfo(
        val packageName: String,
        val appName: String,
        val icon: android.graphics.drawable.Drawable
    )
}
