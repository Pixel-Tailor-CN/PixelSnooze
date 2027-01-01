package vip.mystery0.pixel.snooze.ui.component

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

fun Context.openExternalUrl(url: String) = openExternalPage(Intent(Intent.ACTION_VIEW, url.toUri()))

fun Context.openExternalPage(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(this, "未找到可打开此链接的应用", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(this, "无法打开外部页面", Toast.LENGTH_SHORT).show()
    }
}
