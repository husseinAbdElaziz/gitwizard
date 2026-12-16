package com.gitwizard.branches

import com.gitwizard.config.GitWizardConfig
import com.gitwizard.git.GitService
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import git4idea.branch.GitBrancher
import git4idea.commands.GitCommand
import kotlinx.coroutines.CoroutineScope
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

internal data class BranchInfo(val name: String, val date: String, val hash: String)

/** Old = already merged, and no commits for a long time. */
@Service(Service.Level.PROJECT)
internal class OutdatedBranches(private val project: Project, val scope: CoroutineScope) {
    suspend fun find(): List<BranchInfo> {
        val git = project.service<GitService>()
        val repo = git.mainRepository ?: return emptyList()
        val output = git.run(
            repo,
            GitCommand.FOR_EACH_REF,
            "--format=%(refname:short)\t%(committerdate:iso8601-strict)\t%(objectname)",
            "--merged", "HEAD", "refs/heads",
        ) ?: return emptyList()
        val maxAge = Duration.ofDays(GitWizardConfig.getInstance().outdatedBranchDays)
        return parseOutdatedBranches(output, repo.currentBranch?.name, Instant.now().minus(maxAge))
    }

    /** We use the IDE delete, because it shows errors and can restore the branch. */
    fun delete(branches: List<BranchInfo>) {
        val repo = project.service<GitService>().mainRepository ?: return
        GitBrancher.getInstance(project).deleteBranches(branches.associate { it.name to listOf(repo) }, null)
    }
}

/** We never show these, so nobody deletes them by mistake. */
private val PROTECTED_BRANCHES = setOf("main", "master", "develop")

/** One line from git: name, tab, date, tab, hash. */
internal fun parseOutdatedBranches(output: List<String>, current: String?, cutoff: Instant): List<BranchInfo> =
    output.mapNotNull { line ->
        val (name, dateText, hash) = line.split('\t').takeIf { it.size == 3 } ?: return@mapNotNull null
        if (name == current || name in PROTECTED_BRANCHES) return@mapNotNull null
        val date = try {
            OffsetDateTime.parse(dateText).toInstant()
        } catch (_: DateTimeParseException) {
            return@mapNotNull null
        }
        if (date.isBefore(cutoff)) BranchInfo(name, date.toString().take(10), hash.take(8)) else null
    }.sortedBy { it.date }
