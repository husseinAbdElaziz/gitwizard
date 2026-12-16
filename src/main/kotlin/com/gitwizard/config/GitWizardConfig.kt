package com.gitwizard.config

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.util.xmlb.XmlSerializerUtil

@Service
@State(name = "GitWizardConfig", storages = [Storage("gitWizard.xml")])
class GitWizardConfig : PersistentStateComponent<GitWizardConfig> {
    var inlineBlameEnabled = true

    var blameIgnoreWhitespace = true

    var showAuthor = true

    var showDate = true

    var showUncommittedAuthor = true

    /** Ask `gh` or `glab` when the commit message has no PR number. */
    var pullRequestOnlineLookup = true

    var outdatedBranchDays = 90L

    /** The ↓2 ↑1 counts, not the branch name. */
    var showBranchStatus = true

    var showBranchStatusTooltip = true

    var branchCompletionEnabled = true

    override fun getState(): GitWizardConfig = this

    override fun loadState(state: GitWizardConfig) {
        XmlSerializerUtil.copyBean(state, this)
    }

    companion object {
        fun getInstance(): GitWizardConfig = service()
    }
}
