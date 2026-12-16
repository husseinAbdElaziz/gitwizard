package com.gitwizard.blame

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.markup.EffectType
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.ui.JBColor

/** The grey wave under the lines you did not commit yet. */
class UncommittedLineMarker(private val editor: Editor) {
    private var highlighters: List<RangeHighlighter> = emptyList()

    /** [lines] start from 1, not 0. */
    fun show(lines: Set<Int>) {
        highlighters.forEach { it.dispose() }
        val document = editor.document
        highlighters = toRanges(lines).filter { it.last <= document.lineCount }.map { range ->
            editor.markupModel.addRangeHighlighter(
                document.getLineStartOffset(range.first - 1),
                document.getLineEndOffset(range.last - 1),
                HighlighterLayer.SELECTION - 2,
                WAVE,
                HighlighterTargetArea.EXACT_RANGE,
            )
        }
    }

    private companion object {
        val WAVE = TextAttributes().apply {
            effectType = EffectType.WAVE_UNDERSCORE
            effectColor = JBColor.GRAY
        }
    }
}

/** Example: 1, 2, 3, 7 becomes 1..3 and 7..7. */
internal fun toRanges(lines: Set<Int>): List<IntRange> {
    val ranges = ArrayList<IntRange>()
    for (line in lines.sorted()) {
        val last = ranges.lastOrNull()
        if (last != null && last.last == line - 1) ranges[ranges.lastIndex] = last.first..line
        else ranges += line..line
    }
    return ranges
}
