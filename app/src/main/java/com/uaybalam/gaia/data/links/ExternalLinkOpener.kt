package com.uaybalam.gaia.data.links

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.uaybalam.gaia.config.PlatformConfig

/**
 * Opens a URL with an ACTION_VIEW + CATEGORY_BROWSABLE intent, never inside the app (D-18). The 6.1 knowledge base
 * documents no special flags for launching another app from a spatial app, so it starts from the caller's Activity;
 * NEW_TASK is added only when the context isn't an Activity. The handler is resolved first (the manifest's `<queries>`
 * makes browsers visible) so the EVT can name it.
 */
class ExternalLinkOpener : LinkOpener {
    override fun open(context: Context, url: String): LinkResult {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        PlatformConfig.INTENT_FLAGS.forEach(intent::addFlags)
        val handler =
            context.packageManager
                .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
        return try {
            context.startActivity(intent)
            LinkResult(ok = true, handler = handler, reason = null)
        } catch (e: ActivityNotFoundException) {
            LinkResult(ok = false, handler = null, reason = "no_handler")
        } catch (e: SecurityException) {
            LinkResult(ok = false, handler = handler, reason = "error")
        }
    }
}
