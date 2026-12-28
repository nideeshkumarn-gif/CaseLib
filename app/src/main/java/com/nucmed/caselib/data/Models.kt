package com.nucmed.caselib.data

import androidx.compose.ui.graphics.Color
import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Case folders. A case can belong to several at once (e.g. Follow-up + Tumour board). */
enum class Category(val label: String, val color: Color, val container: Color) {
    FOLLOW_UP("Follow-up", Color(0xFF1D4E89), Color(0xFFE4EDF7)),
    SPECIAL("Special", Color(0xFF4A2FA3), Color(0xFFEEE9FB)),
    TUMOUR_BOARD("Tumour board", Color(0xFF8F3A0B), Color(0xFFFDEEE4)),
    PUBLICATION("Publication", Color(0xFF17603A), Color(0xFFE3F2EA)),
    OTHERS("Others", Color(0xFF3F4A5A), Color(0xFFE9ECF1));

    companion object {
        fun from(name: String): Category = entries.firstOrNull { it.name == name.trim() } ?: OTHERS
    }
}

@Entity(tableName = "cases")
data class CaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val patientName: String = "",
    /** Comma-separated Category names */
    val categories: String,
    val modality: String,
    /** Age / sex */
    val patientInfo: String,
    val description: String,
    /** Comma-separated labels */
    val tags: String,
    val caseDate: Long,
    val createdAt: Long
)

fun CaseEntity.categoryList(): List<Category> =
    categories.split(",").filter { it.isNotBlank() }.map { Category.from(it) }.distinct()

/** "Ramesh K · 62 M", or just the age/sex if no name was entered */
fun CaseEntity.patientLine(): String =
    listOf(patientName.trim(), patientInfo.trim()).filter { it.isNotBlank() }.joinToString(" · ")

fun CaseEntity.tagList(): List<String> =
    tags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }

@Entity(
    tableName = "images",
    foreignKeys = [ForeignKey(
        entity = CaseEntity::class,
        parentColumns = ["id"],
        childColumns = ["caseId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("caseId")]
)
data class ImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val path: String,
    /** Set once the image has been annotated, so it can be reverted */
    val originalPath: String? = null,
    /** Baseline, Interim, Restaging … */
    val studyLabel: String,
    val studyDate: Long,
    val note: String = "",
    val addedAt: Long,
    /** Annotation layers as JSON (editable later). Null = never annotated with layers. */
    val annotations: String? = null,
    /** Position chosen by the user (Arrange). Same order is used in the case page and the PPT. */
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0
)

/** The one image order used everywhere: the user's arrangement, then oldest study first. */
fun List<ImageEntity>.inOrder(): List<ImageEntity> =
    sortedWith(compareBy<ImageEntity> { it.sortOrder }.thenBy { it.studyDate }.thenBy { it.addedAt })

data class CaseWithImages(
    @Embedded val item: CaseEntity,
    @Relation(parentColumn = "id", entityColumn = "caseId")
    val images: List<ImageEntity>
)
