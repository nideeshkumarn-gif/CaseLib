package com.nucmed.caselib.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.nucmed.caselib.data.CaseWithImages
import com.nucmed.caselib.data.ImageEntity
import com.nucmed.caselib.data.ImageStore
import com.nucmed.caselib.data.categoryList
import com.nucmed.caselib.data.inOrder
import com.nucmed.caselib.data.patientLine
import com.nucmed.caselib.data.tagList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds a tumour-board .pptx from selected cases and shares it (WhatsApp, Gmail, Drive …). */
object TumourBoardExport {

    const val PPTX_MIME = "application/vnd.openxmlformats-officedocument.presentationml.presentation"

    private const val PREFS = "caselib_prefs"
    private const val KEY_HOSPITAL = "hospital_name"

    /** Hospital name is remembered once entered and filled in automatically next time. */
    fun savedHospital(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_HOSPITAL, "") ?: ""

    fun saveHospital(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_HOSPITAL, name.trim()).apply()
    }

    private fun fmt(ms: Long) = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ms))

    /** Images are re-encoded (EXIF rotation applied, max 1600 px) to keep the file small for WhatsApp. */
    private fun encode(path: String): Triple<ByteArray, Int, Int>? {
        val bmp = ImageStore.loadBitmap(path, maxDim = 1600) ?: return null
        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, bos)
        return Triple(bos.toByteArray(), bmp.width, bmp.height)
    }

    suspend fun create(
        context: Context,
        cases: List<CaseWithImages>,
        title: String,
        includeNames: Boolean,
        includeNotes: Boolean,
        imagesPerSlide: Int = 1,
        hospital: String = "",
        fileName: String = title
    ): File = withContext(Dispatchers.IO) {
        val deckCases = cases.map { cw ->
            val e = cw.item
            val newestFirst = cw.images.sortedWith(
                compareByDescending<ImageEntity> { it.studyDate }.thenBy { it.addedAt }
            )
            // Study timeline (newest first), grouping images of the same study
            val studies = mutableListOf<DeckStudy>()
            newestFirst.forEach { img ->
                val last = studies.lastOrNull()
                if (last != null && last.label == img.studyLabel && last.date == fmt(img.studyDate)) {
                    studies[studies.lastIndex] = DeckStudy(
                        last.label, last.date,
                        last.note.ifBlank { if (includeNotes) img.note else "" },
                        last.imageCount + 1
                    )
                } else {
                    studies += DeckStudy(img.studyLabel, fmt(img.studyDate), if (includeNotes) img.note else "", 1)
                }
            }
            // Image slides in chronological order: baseline → latest
            // Image slides follow the order arranged on the case page
            val images = cw.images.inOrder().mapNotNull { img ->
                val enc = encode(img.path) ?: return@mapNotNull null
                DeckImage(
                    enc.second, enc.third, img.studyLabel, fmt(img.studyDate),
                    if (includeNotes) img.note else ""
                ) { enc.first }
            }
            DeckCase(
                patient = if (includeNames) e.patientLine() else e.patientInfo.trim(),
                diagnosis = e.title.ifBlank { "Untitled case" },
                modality = e.modality,
                caseDate = fmt(e.caseDate),
                folders = e.categoryList().joinToString(", ") { it.label },
                description = if (includeNotes) e.description else "",
                labels = if (includeNotes) e.tagList().joinToString("  ") { "#$it" } else "",
                studies = studies,
                images = images
            )
        }

        // Show the date under the title only if the title doesn't already contain it
        val today = fmt(System.currentTimeMillis())
        val count = "${cases.size} patient${if (cases.size == 1) "" else "s"}"
        val subtitle = if (title.contains(today)) count else "$today  ·  $count"
        val slides = DeckBuilder.build(title, subtitle, deckCases, imagesPerSlide, hospital)

        // Kept inside the app (not deleted on share), so it can be shared or saved later
        val dir = presentationsDir(context)
        val file = File(dir, "${cleanName(fileName)}.pptx")
        file.outputStream().buffered().use { Pptx.write(title, slides, it) }
        file
    }

    fun presentationsDir(context: Context): File = File(context.filesDir, "presentations").apply { mkdirs() }

    /** Simple, readable file name: keeps letters, numbers, spaces, - and _ only. */
    fun cleanName(name: String): String =
        name.removeSuffix(".pptx").replace(Regex("[^A-Za-z0-9 _-]"), " ")
            .replace(Regex("\\s+"), " ").trim().take(60).ifBlank { "Presentation" }

    fun open(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, PPTX_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Open presentation"))
        } catch (e: Exception) {
            Toast.makeText(context, "No app can open PowerPoint files. Install PowerPoint or WPS Office.", Toast.LENGTH_LONG).show()
        }
    }

    /** Copies the presentation to a place the user picks (Downloads, Drive …). */
    suspend fun saveCopy(context: Context, file: File, target: android.net.Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(target)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            ?: throw java.io.IOException("Cannot write file")
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = PPTX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share presentation"))
        } catch (e: Exception) {
            Toast.makeText(context, "No app available to share", Toast.LENGTH_SHORT).show()
        }
    }
}
