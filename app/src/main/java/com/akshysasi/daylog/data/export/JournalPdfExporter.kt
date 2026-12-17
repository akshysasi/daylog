package com.akshysasi.daylog.data.export

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.ui.formatFullDate
import com.akshysasi.daylog.ui.parseJournalDate
import java.io.File
import java.io.OutputStream
import java.time.LocalDate

/**
 * Print-friendly PDF journal export (light page, dark text, restrained grey
 * rules) rendered with the platform [PdfDocument] and [StaticLayout] text
 * layout. StaticLayout performs proper complex-script shaping, and the body
 * typeface resolution prefers an on-device Noto Malayalam font file when one
 * is present, falling back to the platform default typeface (whose fallback
 * chain includes Malayalam on stock Android). Pagination itself is pure
 * logic in [PdfPaginator] and is unit-tested; this renderer only measures
 * (StaticLayout) and draws whole lines onto pages.
 */
object JournalPdfExporter {
    private const val PAGE_WIDTH = 595 // A4 in points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f
    private const val CONTENT_TOP = 72f
    private const val CONTENT_BOTTOM = PAGE_HEIGHT - 56f
    private const val HEADER_BASELINE_Y = 42f
    private const val FOOTER_BASELINE_Y = PAGE_HEIGHT - 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val InkText = 0xFF26262A.toInt()
    private val HeadingText = 0xFF1B1B1E.toInt()
    private val MutedText = 0xFF6A6A70.toInt()
    private val RuleColor = 0xFFD9D9DE.toInt()

    private class RenderBlock(
        val layout: StaticLayout,
        val spaceAfterPx: Int,
        val keepWithNext: Boolean = false
    )

    fun export(entries: List<JournalEntry>, output: OutputStream, exportDate: LocalDate) {
        val sorted = JournalExportFilter.filter(entries, null, null)
        val blocks = buildBlocks(sorted)
        val capacityPx = (CONTENT_BOTTOM - CONTENT_TOP).toInt()
        val specs = blocks.mapIndexed { index, block ->
            val lineHeight = if (block.layout.lineCount > 0) {
                (block.layout.height.toFloat() / block.layout.lineCount).toInt().coerceAtLeast(1)
            } else 1
            BlockSpec(
                lineCount = block.layout.lineCount,
                lineHeightPx = lineHeight,
                spaceAfterPx = block.spaceAfterPx,
                keepWithNext = block.keepWithNext,
                index = index
            )
        }
        val pages = PdfPaginator.paginate(specs, capacityPx)

        val document = PdfDocument()
        try {
            pages.forEachIndexed { pageIndex, segments ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create())
                val canvas = page.canvas
                drawHeader(canvas, exportDate)
                drawFooter(canvas, pageIndex + 1)

                var cursorY = CONTENT_TOP
                for (segment in segments) {
                    val block = blocks[segment.blockIndex]
                    val layout = block.layout
                    if (segment.fromLine >= layout.lineCount) continue
                    val segmentTop = layout.getLineTop(segment.fromLine)
                    val segmentBottom = layout.getLineBottom(segment.toLineExclusive - 1)
                    val segmentHeight = (segmentBottom - segmentTop).toFloat()

                    canvas.save()
                    canvas.clipRect(RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + segmentHeight))
                    canvas.translate(MARGIN, cursorY - segmentTop)
                    layout.draw(canvas)
                    canvas.restore()

                    cursorY += segmentHeight
                    if (segment.toLineExclusive >= layout.lineCount) {
                        cursorY += block.spaceAfterPx
                    }
                }
                document.finishPage(page)
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun buildBlocks(entries: List<JournalEntry>): List<RenderBlock> {
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HeadingText
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val moodPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MutedText
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = InkText
            textSize = 12f
            typeface = resolveBodyTypeface()
        }
        val separatorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MutedText
            textSize = 9f
        }

        val blocks = mutableListOf<RenderBlock>()
        if (entries.isEmpty()) {
            blocks.add(RenderBlock(staticLayout("No journal entries yet.", bodyPaint), spaceAfterPx = 0))
            return blocks
        }

        entries.forEachIndexed { entryIndex, entry ->
            val dateLabel = parseJournalDate(entry.date)?.let { formatFullDate(it) } ?: entry.date
            blocks.add(
                RenderBlock(
                    layout = staticLayout(dateLabel, headingPaint),
                    spaceAfterPx = 4,
                    keepWithNext = true
                )
            )
            Mood.fromName(entry.mood)?.let { mood ->
                blocks.add(RenderBlock(staticLayout("Mood: ${mood.label}", moodPaint), spaceAfterPx = 6))
            }

            val paragraphs = entry.text.replace("\r\n", "\n").replace("\r", "\n").split("\n")
            val visibleParagraphs = if (paragraphs.all { it.isBlank() }) listOf("") else paragraphs
            visibleParagraphs.forEachIndexed { paragraphIndex, paragraph ->
                val isLastInEntry = paragraphIndex == visibleParagraphs.lastIndex
                val text = if (paragraph.isBlank()) " " else paragraph
                blocks.add(
                    RenderBlock(
                        layout = staticLayout(text, bodyPaint),
                        spaceAfterPx = if (isLastInEntry) 0 else 6
                    )
                )
            }

            if (entryIndex < entries.lastIndex) {
                blocks.add(
                    RenderBlock(
                        layout = staticLayout("----------------------------------------", separatorPaint),
                        spaceAfterPx = 0
                    )
                )
                // Add the gap after the separator via the paragraph spacing above by
                // pushing the next heading down with extra space is handled by keepWithNext;
                // simplest reliable gap: append an empty-ish spacer block.
                blocks.add(RenderBlock(staticLayout(" ", bodyPaint), spaceAfterPx = 10))
            }
        }
        return blocks
    }

    private fun staticLayout(text: String, paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, CONTENT_WIDTH.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.35f)
            .setIncludePad(false)
            .build()

    /**
     * Prefers an on-device Noto Malayalam font file (present on stock Android)
     * so Malayalam conjuncts shape correctly; otherwise the platform default
     * typeface, whose fallback chain serves Malayalam on stock devices.
     */
    private fun resolveBodyTypeface(): Typeface {
        val candidates = listOf(
            "/system/fonts/NotoSansMalayalam-VF.ttf",
            "/system/fonts/NotoSansMalayalamUI-VF.ttf",
            "/system/fonts/NotoSansMalayalam-Regular.ttf",
            "/system/fonts/NotoSansMalayalamUI-Regular.ttf",
            "/system/fonts/NotoSerifMalayalam-Regular.ttf"
        )
        for (path in candidates) {
            try {
                val file = File(path)
                if (file.canRead()) return Typeface.createFromFile(file)
            } catch (error: Exception) {
                // Fall through to the platform default below.
            }
        }
        return Typeface.DEFAULT
    }

    private fun drawHeader(canvas: android.graphics.Canvas, exportDate: LocalDate) {
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HeadingText
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DAYLOG", MARGIN, HEADER_BASELINE_Y, headerPaint)
        headerPaint.textAlign = Paint.Align.RIGHT
        headerPaint.typeface = Typeface.DEFAULT
        headerPaint.textSize = 10.5f
        headerPaint.color = MutedText
        canvas.drawText("Exported ${formatFullDate(exportDate)}", PAGE_WIDTH - MARGIN, HEADER_BASELINE_Y, headerPaint)

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RuleColor
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN, HEADER_BASELINE_Y + 12f, PAGE_WIDTH - MARGIN, HEADER_BASELINE_Y + 12f, rulePaint)
    }

    private fun drawFooter(canvas: android.graphics.Canvas, pageNumber: Int) {
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MutedText
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Page $pageNumber", PAGE_WIDTH / 2f, FOOTER_BASELINE_Y, footerPaint)
    }
}
