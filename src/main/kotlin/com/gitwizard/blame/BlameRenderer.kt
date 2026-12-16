package com.gitwizard.blame

import com.gitwizard.git.BlameCommit
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorCustomElementRenderer
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.colors.EditorFontType
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.JBColor
import com.intellij.util.text.DateFormatUtil
import com.intellij.util.ui.UIUtil
import java.awt.Font
import java.awt.Graphics
import java.awt.Rectangle

private const val MAX_SUMMARY = 80

/** Like VS Code: "You, 4 minutes ago • fix login". */
internal fun blameText(
    commit: BlameCommit,
    showAuthor: Boolean,
    showDate: Boolean,
    now: Long = System.currentTimeMillis(),
): String {
    if (commit.isUncommitted) return "You • Uncommitted changes"
    val who = listOfNotNull(
        commit.displayAuthor.takeIf { showAuthor },
        timeAgo(commit, now).takeIf { showDate },
    ).joinToString(", ")
    val summary = StringUtil.shortenTextWithEllipsis(commit.summary, MAX_SUMMARY, 0, true)
    return listOf(who, summary).filter { it.isNotBlank() }.joinToString(" • ")
}

internal fun timeAgo(commit: BlameCommit, now: Long = System.currentTimeMillis()): String =
    DateFormatUtil.formatBetweenDates(commit.time * 1000, now)

/** Draws the grey text. The popup also takes [commit] and [file] from here. */
class BlameRenderer(
    val commit: BlameCommit,
    val file: VirtualFile,
    val text: String,
) : EditorCustomElementRenderer {
    override fun calcWidthInPixels(inlay: Inlay<*>): Int {
        val metrics = inlay.editor.contentComponent.getFontMetrics(font(inlay.editor))
        return gap(inlay.editor) + metrics.stringWidth(text)
    }

    override fun paint(inlay: Inlay<*>, g: Graphics, targetRegion: Rectangle, textAttributes: TextAttributes) {
        val editor = inlay.editor
        g.color = JBColor.GRAY
        g.font = font(editor)
        g.drawString(text, targetRegion.x + gap(editor), targetRegion.y + editor.ascent)
    }

    /** Code fonts cannot draw some names, like Arabic ones. The fallback font can. */
    private fun font(editor: Editor): Font =
        UIUtil.getFontWithFallback(editor.colorsScheme.getFont(EditorFontType.PLAIN))

    private fun gap(editor: Editor): Int = editor.lineHeight
}
