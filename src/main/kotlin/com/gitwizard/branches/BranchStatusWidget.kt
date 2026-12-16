package com.gitwizard.branches

import com.gitwizard.config.GitWizardConfig
import com.gitwizard.git.GitService
import com.gitwizard.git.onGitOrConfigChange
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.coroutineToIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.CustomStatusBarWidget
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import git4idea.fetch.GitFetchSupport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.JLabel

private const val WIDGET_ID = "GitWizard.BranchStatus"

/** Example: "main ↓2 ↑1". Click it to fetch. */
class BranchStatusWidget(private val project: Project, private val scope: CoroutineScope) : CustomStatusBarWidget {
    private val label = JLabel().apply {
        font = JBFont.small()
        border = JBUI.Borders.empty(0, 6)
        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) = fetch()
        })
    }
    private var loading: Job? = null

    init {
        project.onGitOrConfigChange(this) { scope.launch(Dispatchers.EDT) { refresh() } }
        refresh()
    }

    override fun ID(): String = WIDGET_ID

    override fun getComponent(): JComponent = label

    private fun refresh() {
        loading?.cancel()
        loading = scope.launch(Dispatchers.EDT) { show(loadBranchStatus(project)) }
    }

    private fun show(status: BranchStatus) {
        val config = GitWizardConfig.getInstance()
        label.text = status.text(config.showBranchStatus)
        label.toolTipText = if (config.showBranchStatusTooltip) status.tooltip() else null
    }

    private fun fetch() {
        scope.launch(Dispatchers.EDT) {
            fetchMainRepository(project)
            // Nothing new? We still need to show the new fetch time.
            refresh()
        }
    }

    override fun dispose() {
        loading?.cancel()
    }
}

/** We use the IDE fetch, because it shows the errors. */
internal suspend fun fetchMainRepository(project: Project) {
    val fetcher = GitFetchSupport.fetchSupport(project)
    val repo = project.service<GitService>().mainRepository ?: return
    val tracked = repo.currentBranch?.let { repo.getBranchTrackInfo(it.name) }?.remote
    val remote = tracked ?: fetcher.getDefaultRemoteToFetch(repo) ?: return
    if (fetcher.isFetchRunning) return
    withBackgroundProgress(project, "Fetching ${remote.name}") {
        withContext(Dispatchers.IO) {
            coroutineToIndicator { fetcher.fetch(repo, remote) }.showNotificationIfFailed()
        }
    }
}

class BranchStatusBarWidgetFactory : StatusBarWidgetFactory {
    override fun getId(): String = WIDGET_ID

    override fun getDisplayName(): String = "Git Wizard: Branch Status"

    override fun isConfigurable(): Boolean = false

    override fun createWidget(project: Project, scope: CoroutineScope): StatusBarWidget =
        BranchStatusWidget(project, scope)
}
