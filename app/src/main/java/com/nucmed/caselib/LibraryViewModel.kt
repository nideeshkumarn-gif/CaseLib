package com.nucmed.caselib

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nucmed.caselib.data.AppDatabase
import com.nucmed.caselib.data.Backup
import com.nucmed.caselib.data.CaseEntity
import com.nucmed.caselib.data.CaseWithImages
import com.nucmed.caselib.data.Category
import com.nucmed.caselib.data.ImageEntity
import com.nucmed.caselib.data.ImageStore
import com.nucmed.caselib.data.categoryList
import com.nucmed.caselib.data.inOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

enum class TimeFilter { ALL, MONTH, YEAR, RANGE }

class LibraryViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).dao()

    val query = MutableStateFlow("")
    val category = MutableStateFlow<Category?>(null)
    val timeFilter = MutableStateFlow(TimeFilter.ALL)
    val range = MutableStateFlow<Pair<Long, Long>?>(null)

    /** Set when the library can't be read; shown on the home screen instead of closing the app. */
    val loadError = MutableStateFlow<String?>(null)

    private val all: StateFlow<List<CaseWithImages>> =
        dao.observeAll()
            .catch { e ->
                loadError.value = e.stackTraceToString()
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val total: StateFlow<Int> = all.map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val counts: StateFlow<Map<Category, Int>> = all.map { list ->
        val m = HashMap<Category, Int>()
        list.forEach { c -> c.item.categoryList().forEach { m[it] = (m[it] ?: 0) + 1 } }
        m as Map<Category, Int>
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val filtered: StateFlow<List<CaseWithImages>> =
        combine(all, query, category, timeFilter, range) { list, q, cat, tf, r ->
            val (from, to) = window(tf, r)
            val needle = q.trim().lowercase()
            list.filter { c ->
                val e = c.item
                (cat == null || cat in e.categoryList()) &&
                    e.caseDate in from..to &&
                    (needle.isEmpty() || listOf(
                        e.title, e.patientName, e.description, e.tags, e.modality, e.patientInfo,
                        c.images.joinToString(" ") { it.studyLabel + " " + it.note }
                    ).any { it.lowercase().contains(needle) })
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun window(tf: TimeFilter, r: Pair<Long, Long>?): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        return when (tf) {
            TimeFilter.ALL -> Long.MIN_VALUE to Long.MAX_VALUE
            TimeFilter.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val start = cal.timeInMillis
                cal.add(Calendar.MONTH, 1)
                start to cal.timeInMillis - 1
            }
            TimeFilter.YEAR -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                val start = cal.timeInMillis
                cal.add(Calendar.YEAR, 1)
                start to cal.timeInMillis - 1
            }
            TimeFilter.RANGE -> r ?: (Long.MIN_VALUE to Long.MAX_VALUE)
        }
    }

    fun setRange(start: Long, end: Long) {
        range.value = start to end
        timeFilter.value = TimeFilter.RANGE
    }

    /** Cases for the given ids, in the same order as the ids (selection order). */
    fun casesByIds(ids: Collection<Long>): List<CaseWithImages> {
        val byId = all.value.associateBy { it.item.id }
        return ids.mapNotNull { byId[it] }
    }

    // ---- Cases ----

    fun observeCase(id: Long): Flow<CaseWithImages?> = dao.observeCase(id)

    suspend fun getCase(id: Long): CaseEntity? = dao.getCase(id)

    /** Quick add: makes an empty case now, so photos can be added first and details after. */
    fun quickCase(uris: List<Uri> = emptyList(), onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = dao.insertCase(
                CaseEntity(
                    title = "", categories = Category.OTHERS.name, modality = "", patientInfo = "",
                    description = "", tags = "", caseDate = now, createdAt = now
                )
            )
            if (uris.isNotEmpty()) {
                val files = withContext(Dispatchers.IO) { uris.mapNotNull { ImageStore.copyFromUri(getApplication(), it) } }
                files.forEachIndexed { i, f ->
                    dao.insertImage(
                        ImageEntity(
                            caseId = id, path = f.path, studyLabel = "Baseline", studyDate = now,
                            addedAt = now + i, sortOrder = i + 1
                        )
                    )
                }
            }
            onCreated(id)
        }
    }

    fun saveCase(c: CaseEntity, onDone: (Long) -> Unit) {
        viewModelScope.launch {
            val id = if (c.id == 0L) dao.insertCase(c) else {
                dao.updateCase(c); c.id
            }
            onDone(id)
        }
    }

    fun deleteCase(c: CaseEntity) {
        viewModelScope.launch {
            val imgs = dao.imagesFor(c.id)
            dao.deleteCase(c)
            withContext(Dispatchers.IO) { imgs.forEach { deleteFiles(it) } }
        }
    }

    // ---- Images ----

    suspend fun getImage(id: Long): ImageEntity? = dao.getImage(id)

    fun observeImage(id: Long): Flow<ImageEntity?> = dao.observeImage(id)

    /** All images of a case in display order (newest study first). */
    suspend fun imagesFor(caseId: Long): List<ImageEntity> = dao.imagesFor(caseId).inOrder()

    /** Moves an image one place up (-1) or down (+1); the new order is saved for every image of the case. */
    fun moveImage(caseId: Long, imageId: Long, by: Int) {
        viewModelScope.launch {
            val list = dao.imagesFor(caseId).inOrder().toMutableList()
            val from = list.indexOfFirst { it.id == imageId }
            val to = from + by
            if (from < 0 || to !in list.indices) return@launch
            val item = list.removeAt(from)
            list.add(to, item)
            list.forEachIndexed { i, img -> if (img.sortOrder != i + 1) dao.setSortOrder(img.id, i + 1) }
        }
    }

    fun addImagesFromUris(caseId: Long, uris: List<Uri>, label: String, date: Long, note: String) {
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                uris.mapNotNull { ImageStore.copyFromUri(getApplication(), it) }
            }
            val start = dao.maxSortOrder(caseId) + 1
            files.forEachIndexed { i, f ->
                dao.insertImage(
                    ImageEntity(
                        caseId = caseId, path = f.path, studyLabel = label,
                        studyDate = date, note = note, addedAt = System.currentTimeMillis() + i,
                        sortOrder = start + i
                    )
                )
            }
        }
    }

    fun addImageFile(caseId: Long, file: File, label: String, date: Long, note: String) {
        viewModelScope.launch {
            dao.insertImage(
                ImageEntity(
                    caseId = caseId, path = file.path, studyLabel = label,
                    studyDate = date, note = note, addedAt = System.currentTimeMillis(),
                    sortOrder = dao.maxSortOrder(caseId) + 1
                )
            )
        }
    }

    suspend fun updateImageNow(i: ImageEntity) = dao.updateImage(i)

    fun revertImage(i: ImageEntity) {
        val original = i.originalPath ?: return
        viewModelScope.launch {
            val annotated = i.path
            dao.updateImage(i.copy(path = original, originalPath = null, annotations = null))
            withContext(Dispatchers.IO) { File(annotated).delete() }
        }
    }

    fun deleteImage(i: ImageEntity) {
        viewModelScope.launch {
            dao.deleteImage(i)
            withContext(Dispatchers.IO) { deleteFiles(i) }
        }
    }

    private fun deleteFiles(i: ImageEntity) {
        File(i.path).delete()
        i.originalPath?.let { File(it).delete() }
    }

    // ---- Backup ----

    suspend fun backup(uri: Uri): Int = Backup.export(getApplication(), uri, dao)

    suspend fun restore(uri: Uri): Int = Backup.restore(getApplication(), uri, dao)

    suspend fun stats(): Triple<Int, Int, Double> = withContext(Dispatchers.IO) {
        Triple(dao.allCases().size, dao.allImages().size, ImageStore.folderSizeMb(getApplication()))
    }
}
