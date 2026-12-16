package com.gitwizard.git

import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.coroutineToIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Service(Service.Level.PROJECT)
class GitService(private val project: Project) {
    /** If the project has many repositories, we use only the first one. */
    val mainRepository: GitRepository?
        get() = GitRepositoryManager.getInstance(project).repositories.firstOrNull()

    fun repositoryFor(file: VirtualFile): GitRepository? =
        GitRepositoryManager.getInstance(project).getRepositoryForFileQuick(file)

    /** Null = git failed. If you cancel the coroutine, git stops too. */
    suspend fun run(
        repo: GitRepository,
        command: GitCommand,
        vararg args: String,
        stdin: ByteArray? = null,
    ): List<String>? {
        val handler = GitLineHandler(project, repo.root, command)
        handler.setSilent(true)
        handler.addParameters(*args)
        if (stdin != null) handler.setInputProcessor { out -> out.use { it.write(stdin) } }

        val result = withContext(Dispatchers.IO) {
            coroutineToIndicator { Git.getInstance().runCommand(handler) }
        }
        if (result.success()) return result.output
        LOG.debug("git $command failed: ${result.errorOutputAsJoinedString}")
        return null
    }

    private companion object {
        val LOG = logger<GitService>()
    }
}
