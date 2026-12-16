package com.gitwizard.pr

import com.gitwizard.config.GitWizardConfig
import com.gitwizard.git.GitService
import com.gitwizard.lruCache
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import git4idea.commands.GitCommand
import git4idea.repo.GitRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import java.util.concurrent.ConcurrentHashMap

/** Looks in the commit message first. No number there? Then it asks `gh` or `glab`. */
@Service(Service.Level.PROJECT)
class PullRequestService(private val project: Project, private val scope: CoroutineScope) {
    private data class Question(val remote: RemoteRepo, val hash: String, val online: Boolean)

    private class Answer(val result: PullRequestResult) {
        private val createdAt = System.currentTimeMillis()

        /** Someone can open the PR later, so we forget "not found" after 5 minutes. */
        val isFresh: Boolean
            get() = result is PullRequestResult.Found || System.currentTimeMillis() - createdAt < RETRY_AFTER_MS
    }

    private val answers = lruCache<Question, Answer>(MAX_ANSWERS)
    private val running = ConcurrentHashMap<Question, Deferred<PullRequestResult>>()

    /** In a fork, the PR is on "upstream", not on "origin". */
    fun remoteFor(repo: GitRepository): RemoteRepo? {
        val remotes = repo.remotes
        val remote = remotes.find { it.name == "upstream" }
            ?: remotes.find { it.name == "origin" }
            ?: remotes.firstOrNull()
        return remote?.firstUrl?.let(RemoteRepo::parse)
    }

    /** If you hover twice, the second one waits for the first search. */
    suspend fun find(repo: GitRepository, remote: RemoteRepo, hash: String): PullRequestResult {
        val question = Question(remote, hash, GitWizardConfig.getInstance().pullRequestOnlineLookup)
        answers[question]?.let { if (it.isFresh) return it.result }
        return running.computeIfAbsent(question) {
            scope.async {
                try {
                    search(repo, question).also {
                        // Do not save "could not check". Maybe you log in and try again.
                        if (it !is PullRequestResult.Unavailable) answers[question] = Answer(it)
                    }
                } finally {
                    running.remove(question)
                }
            }
        }.await()
    }

    private suspend fun search(repo: GitRepository, question: Question): PullRequestResult {
        val message = project.service<GitService>()
            .run(repo, GitCommand.SHOW, "-s", "--format=%B", question.hash)
            ?.joinToString("\n").orEmpty()
        val local = pullRequestFromMessage(message, question.remote)
        return when {
            local != null -> PullRequestResult.Found(local)
            question.online -> askHost(question.remote, question.hash)
            else -> PullRequestResult.NotFound
        }
    }

    private companion object {
        const val MAX_ANSWERS = 500
        const val RETRY_AFTER_MS = 5 * 60_000L
    }
}
