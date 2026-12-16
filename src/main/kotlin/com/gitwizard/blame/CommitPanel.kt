package com.gitwizard.blame

import com.gitwizard.git.BlameCommit
import com.gitwizard.pr.PullRequest
import com.gitwizard.pr.PullRequestResult
import com.intellij.icons.AllIcons
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.BrowserLink
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.panels.HorizontalLayout
import com.intellij.ui.components.panels.VerticalLayout
import com.intellij.util.text.DateFormatUtil
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import com.intellij.vcs.log.impl.HashImpl
import com.intellij.vcs.log.impl.VcsProjectLog
import java.awt.datatransfer.StringSelection
import javax.swing.JComponent
import javax.swing.JPanel

/** The content of the popup. */
class CommitPanel(private val project: Project, commit: BlameCommit) : JPanel(VerticalLayout(JBUI.scale(8))) {
    private val pullRequestSlot = JPanel(HorizontalLayout(0)).apply { isOpaque = false }

    init {
        isOpaque = false
        border = JBUI.Borders.empty(8, 12)
        add(title(commit))
        add(JBLabel("<html>${StringUtil.escapeXmlEntities(shorten(commit.summary, MAX_SUMMARY))}</html>"))
        add(links(commit))
    }

    fun showSearching() = fillSlot(grey("Looking for PR…"))

    fun showPullRequest(result: PullRequestResult) = fillSlot(
        when (result) {
            is PullRequestResult.Found -> BrowserLink(linkText(result.pullRequest), result.pullRequest.url)
            is PullRequestResult.NotFound -> grey("No PR found")
            is PullRequestResult.Unavailable -> grey(result.hint)
        },
    )

    private fun title(commit: BlameCommit): JComponent {
        val author = StringUtil.escapeXmlEntities(commit.displayAuthor)
        val date = DateFormatUtil.formatDateTime(commit.time * 1000)
        return JBLabel("<html><b>$author</b>&nbsp; ${timeAgo(commit)} <i>($date)</i></html>")
    }

    private fun links(commit: BlameCommit): JComponent {
        val openInLog = ActionLink(commit.hash.take(7)) {
            VcsProjectLog.showRevisionInMainLog(project, HashImpl.build(commit.hash))
        }
        openInLog.icon = AllIcons.Vcs.CommitNode
        openInLog.toolTipText = "Show in Git log"

        val copy = ActionLink("Copy") {
            CopyPasteManager.getInstance().setContents(StringSelection(commit.hash))
        }
        copy.toolTipText = "Copy commit hash"

        return JPanel(HorizontalLayout(JBUI.scale(12))).apply {
            isOpaque = false
            add(openInLog)
            add(copy)
            add(pullRequestSlot)
        }
    }

    private fun linkText(pr: PullRequest): String =
        if (pr.title.isBlank()) pr.label else "${pr.label}: ${shorten(pr.title, MAX_PR_TITLE)}"

    private fun fillSlot(view: JComponent) {
        pullRequestSlot.removeAll()
        pullRequestSlot.add(view)
        pullRequestSlot.revalidate()
    }

    private fun shorten(text: String, max: Int) = StringUtil.shortenTextWithEllipsis(text, max, 0, true)

    private fun grey(text: String) = JBLabel(text).apply { foreground = UIUtil.getContextHelpForeground() }

    private companion object {
        const val MAX_SUMMARY = 100
        const val MAX_PR_TITLE = 50
    }
}
