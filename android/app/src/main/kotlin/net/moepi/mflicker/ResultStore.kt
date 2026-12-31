package net.moepi.mflicker

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import java.io.File

/** Keeps the results in the private file results.csv of the app. */
class ResultStore(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "results.csv"))
    var results by mutableStateOf(runCatching { ResultFile.read(file.readFully().decodeToString()) }.getOrDefault(emptyList()))
        private set

    fun add(result: TestResult) = save(results + result)
    fun delete(result: TestResult) = save(results - result)

    /** Compares this result with the ones from before it. */
    fun assessment(result: TestResult) = Assessment(result, results.filter { it.date < result.date })

    private fun save(new: List<TestResult>) {
        results = new
        val stream = file.startWrite()
        runCatching { stream.write(ResultFile.write(new).toByteArray()) }.onSuccess { file.finishWrite(stream) }.onFailure { file.failWrite(stream) }
    }

    /** A copy of the file that another app may read, only after the user has chosen that app. */
    fun copyToShare(name: String): Uri {
        val folder = File(context.cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
        val copy = File(folder, name).apply { writeText(ResultFile.write(results)) }
        return FileProvider.getUriForFile(context, "net.moepi.mflicker.files", copy)
    }
}

/**
 * Optional: the user sends the results to the developer as a normal mail from their own account.
 * The app only fills in the mail. It sends nothing by itself.
 */
class Mail(private val context: Context) {
    /** A random ID for this installation, made at the first start and kept in updates. It says nothing about the person or
     * the phone; with it, several mails can be put together. Deleting the app deletes the ID. */
    val appID: String = context.getSharedPreferences("app", Context.MODE_PRIVATE).run {
        getString("appID", null) ?: List(3) { List(4) { "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".random() }.joinToString("") }.joinToString("-")
            .also { edit().putString("appID", it).apply() }
    }
    val version: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    /** Values from different displays cannot be compared, so the model belongs to them. */
    val model = "${Build.MANUFACTURER} ${Build.MODEL}"

    private val text get() = "App ID: $appID\nmFlicker $version, $model, Android ${Build.VERSION.RELEASE}\n\n" +
        "The attached file mflicker-$appID.csv has one line per test: date and time, value in Hz, uncertainty, reaction time, taps without flicker, clear flickers missed, repeated flickers, and the frequency of every flicker with y (seen) or n (not seen).\n\n" +
        "I agree that the developer uses it to check and improve the test.\n"

    /** Opens the mail in the user's mail app, or a choice if there are several. False if there is none. */
    fun open(store: ResultStore): Boolean {
        val file = store.copyToShare("mflicker-$appID.csv")
        val mails = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), 0)
            .map { it.activityInfo.packageName }.distinct().map { app ->
                sending(file).apply {
                    setPackage(app)
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(ADDRESS))
                    putExtra(Intent.EXTRA_SUBJECT, "mFlicker $appID")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            }.filter { it.resolveActivity(context.packageManager) != null }
        if (mails.isEmpty()) return false
        context.startActivity(if (mails.size == 1) mails[0] else
            Intent.createChooser(mails[0], null).putExtra(Intent.EXTRA_INITIAL_INTENTS, mails.drop(1).toTypedArray()))
        return true
    }

    companion object {
        const val ADDRESS = "mflicker@moepi.net"

        fun sending(file: Uri) = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, file)
            clipData = android.content.ClipData.newRawUri(null, file)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
