package com.akshysasi.daylog.data.export

/**
 * Pure pagination for PDF export: packs text blocks (measured in pixels by the
 * Android renderer) into pages without cutting a line in half.
 *
 * - A block that does not fit the remaining page space is split by whole lines.
 * - A [BlockSpec.keepWithNext] block (an entry heading) is moved to the next
 *   page when fewer than heading + one following line would fit, so headings
 *   are never stranded at a page bottom.
 * - [BlockSpec.spaceAfter] is consumed only when the block finishes on a page
 *   with room to spare; it never forces a blank page by itself.
 */
data class BlockSpec(
    val lineCount: Int,
    val lineHeightPx: Int,
    val spaceAfterPx: Int = 0,
    val keepWithNext: Boolean = false,
    val index: Int = 0
)

data class BlockSegment(val blockIndex: Int, val fromLine: Int, val toLineExclusive: Int)

object PdfPaginator {

    fun paginate(blocks: List<BlockSpec>, pageCapacityPx: Int): List<List<BlockSegment>> {
        if (blocks.isEmpty() || pageCapacityPx <= 0) return listOf(emptyList())

        val pages = mutableListOf<MutableList<BlockSegment>>()
        var currentPage = mutableListOf<BlockSegment>()
        pages.add(currentPage)
        var usedPx = 0

        fun newPage() {
            currentPage = mutableListOf()
            pages.add(currentPage)
            usedPx = 0
        }

        blocks.forEachIndexed { blockPosition, block ->
            val lineHeight = block.lineHeightPx.coerceAtLeast(1)
            var line = 0

            // Keep-with-next: a heading alone at the bottom of a page moves on.
            if (block.keepWithNext && usedPx > 0) {
                val nextLineHeight = blocks.getOrNull(blockPosition + 1)?.lineHeightPx ?: lineHeight
                val headingHeight = block.lineCount * lineHeight
                if (usedPx + headingHeight + nextLineHeight > pageCapacityPx) newPage()
            }

            while (line < block.lineCount) {
                val spaceLeft = pageCapacityPx - usedPx
                val fitLines = (spaceLeft / lineHeight).coerceAtLeast(0)
                if (fitLines == 0) {
                    if (usedPx == 0) {
                        // Degenerate capacity smaller than one line: force one line to progress.
                        currentPage.add(BlockSegment(block.index, line, line + 1))
                        line++
                        newPage()
                    } else {
                        newPage()
                    }
                    continue
                }
                val take = minOf(fitLines, block.lineCount - line)
                currentPage.add(BlockSegment(block.index, line, line + take))
                line += take
                usedPx += take * lineHeight
                if (line < block.lineCount) {
                    newPage()
                } else {
                    val after = usedPx + block.spaceAfterPx
                    if (after <= pageCapacityPx) usedPx = after
                }
            }
        }

        return pages.filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }
    }
}
