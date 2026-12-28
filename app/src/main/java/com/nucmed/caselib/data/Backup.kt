package com.nucmed.caselib.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup = one .zip containing data.json + images/.
 * The user saves it anywhere through the system file picker – choosing
 * Google Drive there uploads it straight to Drive.
 */
object Backup {

    suspend fun export(context: Context, uri: Uri, dao: CaseDao): Int = withContext(Dispatchers.IO) {
        val cases = dao.allCases()
        val images = dao.allImages()

        val root = JSONObject()
        root.put("version", 1)
        root.put("cases", JSONArray().apply {
            cases.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("title", c.title); put("patientName", c.patientName)
                    put("categories", c.categories)
                    put("modality", c.modality); put("patientInfo", c.patientInfo)
                    put("description", c.description); put("tags", c.tags)
                    put("caseDate", c.caseDate); put("createdAt", c.createdAt)
                })
            }
        })
        root.put("images", JSONArray().apply {
            images.forEach { i ->
                put(JSONObject().apply {
                    put("caseId", i.caseId); put("file", File(i.path).name)
                    put("original", i.originalPath?.let { File(it).name } ?: "")
                    put("studyLabel", i.studyLabel); put("studyDate", i.studyDate)
                    put("note", i.note); put("addedAt", i.addedAt)
                    put("annotations", i.annotations ?: "")
                    put("sortOrder", i.sortOrder)
                })
            }
        })

        val out = context.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot write backup")
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            val written = HashSet<String>()
            images.forEach { i ->
                listOfNotNull(i.path, i.originalPath).forEach { p ->
                    val f = File(p)
                    if (f.exists() && written.add(f.name)) {
                        zip.putNextEntry(ZipEntry("images/${f.name}"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
        cases.size
    }

    /** Merges a backup into the library. Cases already present are skipped. Returns cases added. */
    suspend fun restore(context: Context, uri: Uri, dao: CaseDao): Int = withContext(Dispatchers.IO) {
        val dir = ImageStore.dir(context)
        var json: String? = null
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open backup")
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "data.json") {
                    json = zip.readBytes().toString(Charsets.UTF_8)
                } else if (entry.name.startsWith("images/") && !entry.isDirectory) {
                    val target = File(dir, File(entry.name).name) // name only: no path tricks
                    if (!target.exists()) target.outputStream().use { zip.copyTo(it) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val root = JSONObject(json ?: throw IOException("Not a CaseLib backup"))
        val existing = dao.allCases().map { it.title to it.createdAt }.toHashSet()

        val imagesByCase = HashMap<Long, MutableList<JSONObject>>()
        val imgs = root.optJSONArray("images") ?: JSONArray()
        for (k in 0 until imgs.length()) {
            val o = imgs.getJSONObject(k)
            imagesByCase.getOrPut(o.getLong("caseId")) { mutableListOf() }.add(o)
        }

        var added = 0
        val cases = root.optJSONArray("cases") ?: JSONArray()
        for (k in 0 until cases.length()) {
            val o = cases.getJSONObject(k)
            val title = o.getString("title")
            val createdAt = o.getLong("createdAt")
            if ((title to createdAt) in existing) continue
            val newId = dao.insertCase(
                CaseEntity(
                    title = title,
                    patientName = o.optString("patientName"),
                    categories = o.optString("categories"),
                    modality = o.optString("modality"),
                    patientInfo = o.optString("patientInfo"),
                    description = o.optString("description"),
                    tags = o.optString("tags"),
                    caseDate = o.getLong("caseDate"),
                    createdAt = createdAt
                )
            )
            imagesByCase[o.getLong("id")]?.forEach { im ->
                val original = im.optString("original")
                dao.insertImage(
                    ImageEntity(
                        caseId = newId,
                        path = File(dir, im.getString("file")).path,
                        originalPath = if (original.isBlank()) null else File(dir, original).path,
                        studyLabel = im.optString("studyLabel", "Study"),
                        studyDate = im.getLong("studyDate"),
                        note = im.optString("note"),
                        addedAt = im.getLong("addedAt"),
                        annotations = im.optString("annotations").ifBlank { null },
                        sortOrder = im.optInt("sortOrder", 0)
                    )
                )
            }
            added++
        }
        added
    }
}
