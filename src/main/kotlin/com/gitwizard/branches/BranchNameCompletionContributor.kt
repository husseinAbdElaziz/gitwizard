package com.gitwizard.branches

import com.gitwizard.config.GitWizardConfig
import com.gitwizard.git.GitService
import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.vcs.ui.CommitMessage

/** Works only in the commit message box. */
class BranchNameCompletionContributor : CompletionContributor(), DumbAware {
    override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
        if (!GitWizardConfig.getInstance().branchCompletionEnabled) return
        val document = parameters.editor.document
        if (!CommitMessage.isCommitMessage(document)) return
        val repo = parameters.editor.project?.service<GitService>()?.mainRepository ?: return

        // Branch names can have "/" and "-", so take all the text after the last space.
        val typed = document.charsSequence.subSequence(0, parameters.offset).takeLastWhile { !it.isWhitespace() }
        val matching = result.withPrefixMatcher(typed.toString())
        for (branch in repo.branches.localBranches + repo.branches.remoteBranches) {
            matching.addElement(LookupElementBuilder.create(branch.name).withIcon(AllIcons.Vcs.Branch))
        }
    }
}
