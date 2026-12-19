package es.sermas.nominamir.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import es.sermas.nominamir.R

fun copyReceiptToClipboard(context: Context, text: String): String {
    if (text.isBlank()) {
        return context.getString(R.string.receipt_copy_empty)
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return context.getString(R.string.receipt_copy_empty)
    val clip = ClipData.newPlainText(context.getString(R.string.receipt_title), text)
    clipboard.setPrimaryClip(clip)
    return context.getString(R.string.receipt_copied)
}

fun shareReceiptText(context: Context, text: String): String? {
    if (text.isBlank()) {
        return context.getString(R.string.receipt_copy_empty)
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.receipt_title))
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, context.getString(R.string.receipt_share_chooser))
    return try {
        context.startActivity(chooser)
        null
    } catch (_: ActivityNotFoundException) {
        context.getString(R.string.receipt_no_share)
    }
}

fun openExternalUrl(context: Context, url: String): String? {
    val parsed = Uri.parse(url)
    if (parsed.scheme != "https" && parsed.scheme != "http") {
        return context.getString(R.string.receipt_no_browser)
    }
    val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    return try {
        context.startActivity(intent)
        null
    } catch (_: ActivityNotFoundException) {
        context.getString(R.string.receipt_no_browser)
    }
}
