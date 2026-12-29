package org.telegram.divo.common.utils

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import org.telegram.divo.dal.network.DivoApiConfig
import java.io.File

enum class DivoShareType(val pathSegment: String) {
    PROFILE("profile"),
    EVENT("event"),
    CHANNEL("channel");

    fun buildUrl(id: Int? = null): String {
        val webUrl = DivoApiConfig.WEB_URL

        return buildString {
            append(webUrl)
            append(pathSegment)
            if (id != null) {
                append("/")
                append(id)
            }
        }
    }
}

object DivoSharingHelper {
    fun share(
        context: Context,
        scope: CoroutineScope,
        type: DivoShareType,
        id: Int? = null,
        imageUrl: String? = null,
        customMessage: String? = null
    ) {
        val shareUrl = type.buildUrl(id)
        val textBody = listOfNotNull(customMessage?.takeIf { it.isNotBlank() }, shareUrl).joinToString("\n")
        
        org.telegram.divo.analytics.DivoAnalytics.logEvent(org.telegram.divo.analytics.AnalyticsEvent.ContentShared(type.name.lowercase(), id?.toLong() ?: -1L))

        openShareSheet(context, textBody, null)
//        if (imageUrl.isNullOrBlank()) {
//            openShareSheet(context, textBody, null)
//        } else {
//            scope.launch(Dispatchers.IO) {
//                val downloadedFile = ImageCacheHelper.getLocalUri(context, imageUrl)
//                    ?.let { File(context.cacheDir, "share_preview_temp.jpg") }
//                withContext(Dispatchers.Main) {
//                    openShareSheet(context, textBody, downloadedFile)
//                }
//            }
//        }
    }

    private fun openShareSheet(
        context: Context,
        textBody: String,
        imageFile: File?
    ) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, textBody)

            if (imageFile != null && imageFile.exists()) {
                val imageUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.provider",
                    imageFile
                )

                clipData = ClipData.newUri(context.contentResolver, "Preview", imageUri)
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
        }

        val shareIntent = Intent.createChooser(sendIntent, org.telegram.messenger.LocaleController.getString("ShareFile", org.telegram.messenger.R.string.ShareFile))
        // DIVO: Compose may hand over a wrapped or non-Activity context; starting the chooser
        // from it without NEW_TASK throws, so resolve the Activity and never crash on share
        val activity = context.findActivity()
        if (activity == null) {
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            (activity ?: context).startActivity(shareIntent)
        } catch (e: Exception) {
            org.telegram.messenger.FileLog.e(e)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
