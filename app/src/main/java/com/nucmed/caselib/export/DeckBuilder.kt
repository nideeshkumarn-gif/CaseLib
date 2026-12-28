package com.nucmed.caselib.export

import com.nucmed.caselib.export.Pptx.Para
import com.nucmed.caselib.export.Pptx.Picture
import com.nucmed.caselib.export.Pptx.Rect
import com.nucmed.caselib.export.Pptx.Run
import com.nucmed.caselib.export.Pptx.Slide
import com.nucmed.caselib.export.Pptx.TextBox
import com.nucmed.caselib.export.Pptx.inch

/** Plain data for one image slide. [width]/[height] are the pixel size of the JPEG that [load] returns. */
class DeckImage(
    val width: Int,
    val height: Int,
    val study: String,
    val date: String,
    val note: String,
    val load: () -> ByteArray
)

class DeckStudy(val label: String, val date: String, val note: String, val imageCount: Int)

class DeckCase(
    val patient: String,      // "Ramesh K · 62 M" (may be blank)
    val diagnosis: String,
    val modality: String,
    val caseDate: String,
    val folders: String,
    val description: String,
    val labels: String,
    val studies: List<DeckStudy>,
    val images: List<DeckImage>
)

/** Builds a clean tumour-board deck: title slide, then per patient a summary slide and one slide per image. */
object DeckBuilder {
    private const val NAVY = "0F1B2D"
    private const val TEAL = "0B6E6E"
    private const val TEAL_SOFT = "7FD6D2"
    private const val INK = "2D3748"
    private const val MUTED = "5B6576"
    private const val LIGHT = "C5CCD8"
    private const val PANEL = "F5F6F8"
    private const val LINE = "E2E6EC"
    private const val DARK = "0A0F17"
    private const val AMBER = "F2B233"

    /** [imagesPerSlide] = 1 (full slide per image) or 2 (side by side, e.g. baseline vs follow-up). */
    fun build(
        title: String,
        subtitle: String,
        cases: List<DeckCase>,
        imagesPerSlide: Int = 1,
        hospital: String = ""
    ): List<Slide> {
        val slides = mutableListOf(titleSlide(title, subtitle, cases, hospital))
        cases.forEachIndexed { i, c ->
            slides += summarySlide(i + 1, cases.size, c)
            if (imagesPerSlide >= 2) {
                val pairs = c.images.chunked(2)
                pairs.forEachIndexed { k, pair -> slides += pairSlide(c, pair, k + 1, pairs.size) }
            } else {
                c.images.forEachIndexed { k, img -> slides += imageSlide(c, img, k + 1, c.images.size) }
            }
        }
        return slides
    }

    /** Image fitted (aspect kept) and centred inside the box. */
    private fun fitted(img: DeckImage, bx: Long, by: Long, bw: Long, bh: Long): Picture? {
        if (img.width <= 0 || img.height <= 0) return null
        val scale = minOf(bw.toDouble() / img.width, bh.toDouble() / img.height)
        val w = (img.width * scale).toLong()
        val h = (img.height * scale).toLong()
        return Picture(bx + (bw - w) / 2, by + (bh - h) / 2, w, h, img.load)
    }

    private fun pairSlide(c: DeckCase, pair: List<DeckImage>, k: Int, total: Int): Slide {
        val shapes = mutableListOf<Pptx.Shape>()
        val margin = inch(0.35); val gap = inch(0.25)
        val boxW = (Pptx.W - 2 * margin - gap) / 2
        val boxY = inch(0.3); val boxH = inch(5.75)
        pair.forEachIndexed { i, img ->
            val bx = margin + i * (boxW + gap)
            // When only one image is left, centre it
            val x = if (pair.size == 1) (Pptx.W - boxW) / 2 else bx
            fitted(img, x, boxY, boxW, boxH)?.let { shapes += it }
            shapes += TextBox(x, inch(6.15), boxW, inch(0.45), listOf(
                Para(listOf(
                    Run(img.study, 15.0, AMBER, bold = true),
                    Run("   ${img.date}", 13.0, LIGHT),
                    Run(if (img.note.isNotBlank()) "   ·   ${img.note}" else "", 13.0, LIGHT)
                ), align = "ctr")
            ), anchor = "ctr")
        }
        if (pair.size == 2) shapes += Rect((Pptx.W - inch(0.015)) / 2, inch(0.6), inch(0.015), inch(5.15), "2A3A52")
        shapes += TextBox(inch(0.5), inch(6.85), inch(10.5), inch(0.45),
            listOf(txt(header(c), 14.0, "FFFFFF", bold = true)), anchor = "ctr")
        shapes += TextBox(inch(11.0), inch(6.85), inch(1.85), inch(0.45),
            listOf(txt("$k / $total", 12.0, "9AA4B2", align = "r")), anchor = "ctr")
        return Slide(DARK, shapes)
    }

    private fun txt(text: String, size: Double, color: String, bold: Boolean = false, align: String = "l", before: Int = 0) =
        Para(listOf(Run(text, size, color, bold)), align, before)

    private fun header(c: DeckCase): String = c.patient.ifBlank { c.diagnosis }

    private fun titleSlide(title: String, subtitle: String, cases: List<DeckCase>, hospital: String): Slide {
        val shapes = mutableListOf<Pptx.Shape>()
        shapes += Rect(inch(0.8), inch(0.95), inch(0.9), inch(0.07), TEAL_SOFT)
        shapes += TextBox(inch(0.8), inch(1.15), inch(11.5), inch(0.4),
            listOf(txt(listOf("NUCLEAR MEDICINE", hospital.trim().uppercase()).filter { it.isNotBlank() }.joinToString("  ·  "), 13.0, TEAL_SOFT, bold = true)))
        shapes += TextBox(inch(0.8), inch(1.6), inch(11.7), inch(1.2),
            listOf(txt(title, 44.0, "FFFFFF", bold = true)), anchor = "b")
        shapes += TextBox(inch(0.8), inch(2.9), inch(11.7), inch(0.5),
            listOf(txt(subtitle, 20.0, LIGHT)))

        val shown = cases.take(12)
        val left = shown.take(6)
        val right = shown.drop(6)
        fun column(list: List<DeckCase>, offset: Int): List<Para> = list.mapIndexed { idx, c ->
            Para(
                listOf(
                    Run("${offset + idx + 1}.  ", 15.0, TEAL_SOFT, bold = true),
                    Run(header(c), 15.0, "FFFFFF", bold = true),
                    Run(if (c.patient.isNotBlank()) "  —  ${c.diagnosis}" else "", 15.0, LIGHT)
                ), spaceBeforePt = if (idx == 0) 0 else 8
            )
        }
        shapes += Rect(inch(0.8), inch(3.75), inch(11.73), inch(0.015), "2A3A52")
        shapes += TextBox(inch(0.8), inch(4.0), inch(5.7), inch(3.0), column(left, 0))
        if (right.isNotEmpty()) shapes += TextBox(inch(6.8), inch(4.0), inch(5.7), inch(3.0), column(right, 6))
        if (cases.size > 12) {
            shapes += TextBox(inch(0.8), inch(6.85), inch(11.7), inch(0.35),
                listOf(txt("+ ${cases.size - 12} more", 13.0, LIGHT)))
        }
        return Slide(NAVY, shapes)
    }

    private fun summarySlide(n: Int, total: Int, c: DeckCase): Slide {
        val shapes = mutableListOf<Pptx.Shape>()
        shapes += Rect(0, 0, Pptx.W, inch(0.12), TEAL)
        shapes += TextBox(inch(0.7), inch(0.45), inch(8.0), inch(0.35),
            listOf(txt("PATIENT $n OF $total", 12.0, MUTED, bold = true)))
        if (c.folders.isNotBlank()) {
            shapes += TextBox(inch(6.6), inch(0.45), inch(6.0), inch(0.35),
                listOf(txt(c.folders, 12.0, TEAL, bold = true, align = "r")))
        }
        shapes += TextBox(inch(0.7), inch(0.85), inch(11.9), inch(0.8),
            listOf(txt(header(c), 34.0, NAVY, bold = true)), anchor = "b")
        if (c.patient.isNotBlank()) {
            shapes += TextBox(inch(0.7), inch(1.7), inch(11.9), inch(0.5),
                listOf(txt(c.diagnosis, 22.0, TEAL, bold = true)))
        }
        val meta = listOf(c.modality, c.caseDate, "${c.images.size} image${if (c.images.size == 1) "" else "s"}")
            .filter { it.isNotBlank() }.joinToString("   ·   ")
        val metaY = if (c.patient.isNotBlank()) 2.25 else 1.8
        shapes += TextBox(inch(0.7), inch(metaY), inch(11.9), inch(0.4), listOf(txt(meta, 14.0, MUTED)))
        shapes += Rect(inch(0.7), inch(2.8), inch(11.93), inch(0.015), LINE)

        // Clinical notes – only when there is something to show
        val desc = c.description.trim().let { if (it.length > 900) it.take(900).trimEnd() + "…" else it }
        val hasNotes = desc.isNotBlank() || c.labels.isNotBlank()
        val hasStudies = c.studies.isNotEmpty()
        if (hasNotes) {
            val notes = mutableListOf<Para>()
            if (desc.isNotBlank()) {
                notes += txt("CLINICAL NOTES", 12.0, MUTED, bold = true)
                desc.split("\n").filter { it.isNotBlank() }.forEachIndexed { i, line ->
                    notes += txt(line.trim(), 16.0, INK, before = if (i == 0) 8 else 6)
                }
            }
            if (c.labels.isNotBlank()) notes += txt(c.labels, 13.0, TEAL, before = if (desc.isNotBlank()) 14 else 0)
            val notesW = if (hasStudies) 6.9 else 11.9
            shapes += TextBox(inch(0.7), inch(3.05), inch(notesW), inch(4.0), notes)
        }

        // Study timeline panel – full width when there are no notes
        if (hasStudies) {
            val px = if (hasNotes) 8.0 else 0.7
            val pw = if (hasNotes) 4.63 else 11.93
            val shown = c.studies.take(8)
            val ph = (0.75 + shown.size * 0.42 + shown.count { it.note.isNotBlank() } * 0.27).coerceAtMost(4.0)
            shapes += Rect(inch(px), inch(3.05), inch(pw), inch(ph), PANEL, rounded = true)
            val tl = mutableListOf(txt("STUDY TIMELINE", 12.0, MUTED, bold = true))
            shown.forEach { s ->
                tl += Para(
                    listOf(Run("●  ", 12.0, TEAL), Run(s.label, 15.0, NAVY, bold = true), Run("   ${s.date}", 13.0, MUTED)),
                    spaceBeforePt = 10
                )
                if (s.note.isNotBlank()) tl += Para(listOf(Run("     " + s.note, 13.0, INK)))
            }
            shapes += TextBox(inch(px + 0.3), inch(3.3), inch(pw - 0.5), inch(3.6), tl)
        }
        return Slide("FFFFFF", shapes)
    }

    private fun imageSlide(c: DeckCase, img: DeckImage, k: Int, total: Int): Slide {
        val shapes = mutableListOf<Pptx.Shape>()
        // Fit image into the area above the caption bar, keeping its aspect ratio
        val ax = inch(0.35); val ay = inch(0.3); val aw = Pptx.W - 2 * ax; val ah = inch(6.25)
        fitted(img, ax, ay, aw, ah)?.let { shapes += it }
        shapes += TextBox(inch(0.5), inch(6.75), inch(10.5), inch(0.5), listOf(
            Para(listOf(
                Run(header(c), 16.0, "FFFFFF", bold = true),
                Run("   ${img.study}", 16.0, AMBER, bold = true),
                Run("   ${img.date}", 14.0, LIGHT),
                Run(if (img.note.isNotBlank()) "   ·   ${img.note}" else "", 14.0, LIGHT)
            ))
        ), anchor = "ctr")
        shapes += TextBox(inch(11.0), inch(6.75), inch(1.85), inch(0.5),
            listOf(txt("$k / $total", 13.0, "9AA4B2", align = "r")), anchor = "ctr")
        return Slide(DARK, shapes)
    }
}
