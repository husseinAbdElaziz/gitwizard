package com.gitwizard.git

import com.gitwizard.config.GitWizardConfigListener
import com.intellij.dvcs.repo.VcsRepositoryManager
import com.intellij.dvcs.repo.VcsRepositoryMappingListener
import com.intellij.openapi.Disposable
import com.intellij.openapi.project.Project
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener

/** Careful: [refresh] can run on any thread, not only the UI thread. */
internal fun Project.onGitOrConfigChange(parent: Disposable, refresh: () -> Unit) {
    val bus = messageBus.connect(parent)
    bus.subscribe(GitRepository.GIT_REPO_CHANGE, GitRepositoryChangeListener { refresh() })
    bus.subscribe(VcsRepositoryManager.VCS_REPOSITORY_MAPPING_UPDATED, VcsRepositoryMappingListener { refresh() })
    bus.subscribe(GitWizardConfigListener.TOPIC, GitWizardConfigListener { refresh() })
}
