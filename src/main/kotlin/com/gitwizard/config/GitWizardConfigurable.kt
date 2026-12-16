package com.gitwizard.config

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.bindIntText
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.messages.Topic

fun interface GitWizardConfigListener {
    fun configChanged()

    companion object {
        val TOPIC: Topic<GitWizardConfigListener> =
            Topic.create("Git Wizard settings", GitWizardConfigListener::class.java)
    }
}

/** The page in Settings > Tools > Git Wizard. */
class GitWizardConfigurable : BoundConfigurable("Git Wizard") {
    override fun createPanel(): DialogPanel {
        val config = GitWizardConfig.getInstance()
        return panel {
            group("Blame") {
                row { checkBox("Show blame next to the caret line").bindSelected(config::inlineBlameEnabled) }
                row { checkBox("Show author").bindSelected(config::showAuthor) }
                row { checkBox("Show date").bindSelected(config::showDate) }
                row { checkBox("Ignore whitespace changes").bindSelected(config::blameIgnoreWhitespace) }
                row { checkBox("Underline uncommitted lines").bindSelected(config::showUncommittedAuthor) }
            }
            group("Pull Requests") {
                row {
                    checkBox("Ask GitHub/GitLab when the commit message has no PR number")
                        .bindSelected(config::pullRequestOnlineLookup)
                        .comment("Uses your logged-in <code>gh</code> or <code>glab</code>. Runs only when you hover the blame text.")
                }
            }
            group("Branches") {
                row { checkBox("Show ahead/behind counts in the status bar").bindSelected(config::showBranchStatus) }
                row { checkBox("Show branch tooltip").bindSelected(config::showBranchStatusTooltip) }
                row { checkBox("Suggest branch names in the commit message").bindSelected(config::branchCompletionEnabled) }
                row("Branch is outdated after (days):") {
                    intTextField(1..3650).bindIntText(
                        { config.outdatedBranchDays.toInt() },
                        { config.outdatedBranchDays = it.toLong() },
                    )
                }
            }
        }
    }

    override fun apply() {
        super.apply()
        ApplicationManager.getApplication().messageBus.syncPublisher(GitWizardConfigListener.TOPIC).configChanged()
    }
}
