package com.gitwizard.branches

import com.gitwizard.git.onGitOrConfigChange
import com.intellij.icons.AllIcons
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBLabel
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.table.TableView
import com.intellij.util.ui.ColumnInfo
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.ListTableModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.awt.BorderLayout
import javax.swing.JPanel

class OutdatedBranchesToolWindow : ToolWindowFactory, DumbAware {
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = OutdatedBranchesPanel(project)
        val content = ContentFactory.getInstance().createContent(panel, "Outdated branches", false)
        content.setDisposer(panel)
        toolWindow.contentManager.addContent(content)
    }
}

private class OutdatedBranchesPanel(project: Project) : JPanel(BorderLayout()), Disposable {
    private val branches = project.service<OutdatedBranches>()
    private val model = ListTableModel<BranchInfo>(
        column("Branch") { it.name },
        column("Last commit") { it.date },
        column("Hash") { it.hash },
    )
    private val table = TableView(model).apply { emptyText.text = "No outdated branches" }
    private var loading: Job? = null

    init {
        val title = JBLabel("Merged branches with no commits for a long time")
        title.border = JBUI.Borders.empty(4, 8)
        add(title, BorderLayout.NORTH)
        add(
            ToolbarDecorator.createDecorator(table)
                .disableAddAction()
                .disableUpDownActions()
                .setRemoveAction { branches.delete(table.selectedObjects) }
                .addExtraAction(DumbAwareAction.create("Refresh", AllIcons.Actions.Refresh) { refresh() })
                .createPanel(),
            BorderLayout.CENTER,
        )
        project.onGitOrConfigChange(this) { branches.scope.launch(Dispatchers.EDT) { refresh() } }
        refresh()
    }

    private fun refresh() {
        loading?.cancel()
        loading = branches.scope.launch(Dispatchers.EDT) { model.items = branches.find() }
    }

    override fun dispose() {
        loading?.cancel()
    }

    private fun column(name: String, value: (BranchInfo) -> String) = object : ColumnInfo<BranchInfo, String>(name) {
        override fun valueOf(item: BranchInfo): String = value(item)
    }
}
