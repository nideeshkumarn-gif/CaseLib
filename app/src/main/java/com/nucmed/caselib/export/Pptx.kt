package com.nucmed.caselib.export

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A small, dependency-free PowerPoint (.pptx) writer.
 * Pure Kotlin/JVM (no Android code) so it can be unit-tested anywhere.
 * Positions and sizes are in EMU (914 400 per inch).
 */
object Pptx {
    const val W = 12_192_000L // 13.333 in – 16:9
    const val H = 6_858_000L  // 7.5 in
    const val INCH = 914_400L

    fun inch(v: Double): Long = (v * INCH).toLong()

    data class Run(val text: String, val sizePt: Double, val color: String, val bold: Boolean = false)
    data class Para(val runs: List<Run>, val align: String = "l", val spaceBeforePt: Int = 0)

    sealed interface Shape
    data class TextBox(
        val x: Long, val y: Long, val w: Long, val h: Long,
        val paras: List<Para>,
        val anchor: String = "t"
    ) : Shape

    data class Rect(
        val x: Long, val y: Long, val w: Long, val h: Long,
        val fill: String, val rounded: Boolean = false
    ) : Shape

    /** [load] is called once, while writing, and must return JPEG bytes. */
    data class Picture(
        val x: Long, val y: Long, val w: Long, val h: Long,
        val load: () -> ByteArray
    ) : Shape

    data class Slide(val background: String, val shapes: List<Shape>)

    fun write(title: String, slides: List<Slide>, out: OutputStream) {
        val zip = ZipOutputStream(out)
        fun put(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        put("[Content_Types].xml", contentTypes(slides.size))
        put("_rels/.rels", ROOT_RELS)
        put("docProps/core.xml", core(title))
        put("docProps/app.xml", app(slides.size))
        put("ppt/presentation.xml", presentation(slides.size))
        put("ppt/_rels/presentation.xml.rels", presentationRels(slides.size))
        put("ppt/slideMasters/slideMaster1.xml", MASTER)
        put("ppt/slideMasters/_rels/slideMaster1.xml.rels", MASTER_RELS)
        put("ppt/slideLayouts/slideLayout1.xml", LAYOUT)
        put("ppt/slideLayouts/_rels/slideLayout1.xml.rels", LAYOUT_RELS)
        put("ppt/theme/theme1.xml", THEME)

        var imageNo = 0
        slides.forEachIndexed { i, slide ->
            val n = i + 1
            val media = mutableListOf<Pair<String, String>>() // rId -> target
            val sb = StringBuilder()
            var shapeId = 2
            slide.shapes.forEach { shape ->
                when (shape) {
                    is TextBox -> sb.append(textBox(shapeId++, shape))
                    is Rect -> sb.append(rect(shapeId++, shape))
                    is Picture -> {
                        imageNo++
                        val rId = "rId${media.size + 2}"
                        val file = "image$imageNo.jpeg"
                        zip.putNextEntry(ZipEntry("ppt/media/$file"))
                        zip.write(shape.load())
                        zip.closeEntry()
                        media.add(rId to "../media/$file")
                        sb.append(picture(shapeId++, shape, rId))
                    }
                }
            }
            put("ppt/slides/slide$n.xml", slideXml(slide.background, sb.toString()))
            put("ppt/slides/_rels/slide$n.xml.rels", slideRels(media))
        }
        zip.finish()
        zip.flush()
    }

    // ---------------- XML pieces ----------------

    private const val NS =
        """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
            """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
            """xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main""""

    private const val HEAD = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" + "\n"

    private const val GRP =
        """<p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>""" +
            """<p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/>""" +
            """<a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>"""

    fun esc(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (ch in s) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t' -> sb.append(' ')
                else -> if (ch >= ' ' || ch == '\n') sb.append(ch) // drop other control chars
            }
        }
        return sb.toString()
    }

    private fun xfrm(x: Long, y: Long, w: Long, h: Long) =
        """<a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$w" cy="$h"/></a:xfrm>"""

    private fun textBox(id: Int, t: TextBox): String {
        val paras = t.paras.joinToString("") { p ->
            val spc = if (p.spaceBeforePt > 0) """<a:spcBef><a:spcPts val="${p.spaceBeforePt * 100}"/></a:spcBef>""" else ""
            val runs = p.runs.joinToString("") { r ->
                val b = if (r.bold) " b=\"1\"" else ""
                """<a:r><a:rPr lang="en-US" sz="${(r.sizePt * 100).toInt()}"$b dirty="0">""" +
                    """<a:solidFill><a:srgbClr val="${r.color}"/></a:solidFill>""" +
                    """<a:latin typeface="Calibri"/><a:cs typeface="Calibri"/></a:rPr>""" +
                    """<a:t>${esc(r.text)}</a:t></a:r>"""
            }
            val endSize = (p.runs.firstOrNull()?.sizePt ?: 12.0) * 100
            """<a:p><a:pPr algn="${p.align}">$spc</a:pPr>$runs<a:endParaRPr lang="en-US" sz="${endSize.toInt()}" dirty="0"/></a:p>"""
        }
        return """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="Text $id"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>""" +
            """<p:spPr>${xfrm(t.x, t.y, t.w, t.h)}<a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:noFill/></p:spPr>""" +
            """<p:txBody><a:bodyPr wrap="square" lIns="0" tIns="0" rIns="0" bIns="0" anchor="${t.anchor}" rtlCol="0">""" +
            """<a:normAutofit/></a:bodyPr><a:lstStyle/>$paras</p:txBody></p:sp>"""
    }

    private fun rect(id: Int, r: Rect): String {
        val geom = if (r.rounded) """<a:prstGeom prst="roundRect"><a:avLst><a:gd name="adj" fmla="val 6000"/></a:avLst></a:prstGeom>"""
        else """<a:prstGeom prst="rect"><a:avLst/></a:prstGeom>"""
        return """<p:sp><p:nvSpPr><p:cNvPr id="$id" name="Shape $id"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>""" +
            """<p:spPr>${xfrm(r.x, r.y, r.w, r.h)}$geom<a:solidFill><a:srgbClr val="${r.fill}"/></a:solidFill><a:ln><a:noFill/></a:ln></p:spPr></p:sp>"""
    }

    private fun picture(id: Int, p: Picture, rId: String): String =
        """<p:pic><p:nvPicPr><p:cNvPr id="$id" name="Picture $id"/><p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>""" +
            """<p:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>""" +
            """<p:spPr>${xfrm(p.x, p.y, p.w, p.h)}<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr></p:pic>"""

    private fun slideXml(bg: String, shapes: String) =
        HEAD + """<p:sld $NS><p:cSld><p:bg><p:bgPr><a:solidFill><a:srgbClr val="$bg"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>""" +
            """<p:spTree>$GRP$shapes</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>"""

    private fun slideRels(media: List<Pair<String, String>>): String {
        val img = media.joinToString("") { (id, target) ->
            """<Relationship Id="$id" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="$target"/>"""
        }
        return HEAD + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>""" +
            img + "</Relationships>"
    }

    private fun contentTypes(n: Int): String {
        val slides = (1..n).joinToString("") {
            """<Override PartName="/ppt/slides/slide$it.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        }
        return HEAD + """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Default Extension="jpeg" ContentType="image/jpeg"/>""" +
            """<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""" +
            """<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""" +
            """<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""" +
            """<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""" +
            """<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>""" +
            """<Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>""" +
            slides + "</Types>"
    }

    private const val ROOT_RELS = HEAD +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>""" +
        """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>""" +
        """<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>""" +
        "</Relationships>"

    private fun core(title: String) = HEAD +
        """<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" """ +
        """xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" """ +
        """xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">""" +
        """<dc:title>${esc(title)}</dc:title></cp:coreProperties>"""

    private fun app(n: Int) = HEAD +
        """<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties">""" +
        """<Slides>$n</Slides></Properties>"""

    private fun presentation(n: Int): String {
        val ids = (1..n).joinToString("") { """<p:sldId id="${255 + it}" r:id="rId${it + 2}"/>""" }
        return HEAD + """<p:presentation $NS saveSubsetFonts="1">""" +
            """<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>""" +
            """<p:sldIdLst>$ids</p:sldIdLst>""" +
            """<p:sldSz cx="$W" cy="$H"/><p:notesSz cx="6858000" cy="9144000"/></p:presentation>"""
    }

    private fun presentationRels(n: Int): String {
        val slides = (1..n).joinToString("") {
            """<Relationship Id="rId${it + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$it.xml"/>"""
        }
        return HEAD + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""" +
            """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>""" +
            slides + "</Relationships>"
    }

    private const val MASTER = HEAD +
        """<p:sldMaster $NS><p:cSld><p:bg><p:bgRef idx="1001"><a:schemeClr val="bg1"/></p:bgRef></p:bg>""" +
        """<p:spTree>$GRP</p:spTree></p:cSld>""" +
        """<p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" """ +
        """accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>""" +
        """<p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>""" +
        """<p:txStyles><p:titleStyle><a:lvl1pPr><a:defRPr sz="4400"/></a:lvl1pPr></p:titleStyle>""" +
        """<p:bodyStyle><a:lvl1pPr><a:defRPr sz="2000"/></a:lvl1pPr></p:bodyStyle>""" +
        """<p:otherStyle><a:lvl1pPr><a:defRPr sz="1800"/></a:lvl1pPr></p:otherStyle></p:txStyles></p:sldMaster>"""

    private const val MASTER_RELS = HEAD +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>""" +
        """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>""" +
        "</Relationships>"

    private const val LAYOUT = HEAD +
        """<p:sldLayout $NS type="blank" preserve="1"><p:cSld name="Blank"><p:spTree>$GRP</p:spTree></p:cSld>""" +
        """<p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"""

    private const val LAYOUT_RELS = HEAD +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>""" +
        "</Relationships>"

    private const val SOLID = """<a:solidFill><a:schemeClr val="phClr"/></a:solidFill>"""
    private const val LINE = """<a:ln w="9525">$SOLID</a:ln>"""
    private const val FONT = """<a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/>"""

    private const val THEME = HEAD +
        """<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Office Theme"><a:themeElements>""" +
        """<a:clrScheme name="Custom">""" +
        """<a:dk1><a:srgbClr val="0F1B2D"/></a:dk1><a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>""" +
        """<a:dk2><a:srgbClr val="1F2A3C"/></a:dk2><a:lt2><a:srgbClr val="F5F6F8"/></a:lt2>""" +
        """<a:accent1><a:srgbClr val="0B6E6E"/></a:accent1><a:accent2><a:srgbClr val="1D4E89"/></a:accent2>""" +
        """<a:accent3><a:srgbClr val="8F3A0B"/></a:accent3><a:accent4><a:srgbClr val="4A2FA3"/></a:accent4>""" +
        """<a:accent5><a:srgbClr val="17603A"/></a:accent5><a:accent6><a:srgbClr val="F2B233"/></a:accent6>""" +
        """<a:hlink><a:srgbClr val="0B6E6E"/></a:hlink><a:folHlink><a:srgbClr val="4A2FA3"/></a:folHlink>""" +
        """</a:clrScheme>""" +
        """<a:fontScheme name="Custom"><a:majorFont>$FONT</a:majorFont><a:minorFont>$FONT</a:minorFont></a:fontScheme>""" +
        """<a:fmtScheme name="Custom">""" +
        """<a:fillStyleLst>$SOLID$SOLID$SOLID</a:fillStyleLst>""" +
        """<a:lnStyleLst>$LINE$LINE$LINE</a:lnStyleLst>""" +
        """<a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>""" +
        """<a:bgFillStyleLst>$SOLID$SOLID$SOLID</a:bgFillStyleLst>""" +
        """</a:fmtScheme></a:themeElements><a:objectDefaults/><a:extraClrSchemeLst/></a:theme>"""
}
