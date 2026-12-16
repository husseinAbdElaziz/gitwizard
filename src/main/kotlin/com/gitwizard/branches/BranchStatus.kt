package com.gitwizard.branches

import com.gitwizard.git.GitService
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.util.text.DateFormatUtil
import git4idea.commands.GitCommand
import git4idea.repo.GitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class BranchStatus(
    val branch: String = "",
    val upstream: String = "",
    val behind: Int = 0,
    val ahead: Int = 0,
    /** In milliseconds. Null = no fetch yet. */
    val lastFetch: Long? = null,
) {
    fun text(showCounts: Boolean): String = buildString {
        append(branch)
        if (!showCounts) return@buildString
        if (behind > 0) append(" ↓").append(behind)
        if (ahead > 0) append(" ↑").append(ahead)
    }

    fun tooltip(): String {
        if (branch.isBlank()) return "Git Wizard: no branch"
        val lines = buildList {
            add("Branch: $branch")
            if (upstream.isNotBlank()) add("Tracking: $upstream")
            if (behind > 0) add("Behind: $behind")
            if (ahead > 0) add("Ahead: $ahead")
            if (lastFetch != null) add("Last fetch: ${DateFormatUtil.formatPrettyDateTime(lastFetch)}")
            add("")
            add("Click to fetch")
        }
        // Tooltips need HTML to show more than one line.
        return lines.joinToString("<br>", "<html>", "</html>") { StringUtil.escapeXmlEntities(it) }
    }
}

internal suspend fun loadBranchStatus(project: Project): BranchStatus {
    val git = project.service<GitService>()
    val repo = git.mainRepository ?: return BranchStatus()
    val branch = repo.currentBranch?.name ?: return BranchStatus()
    val upstream = repo.getBranchTrackInfo(branch)?.remoteBranch?.name.orEmpty()
    val counts = if (upstream.isEmpty()) null
    else git.run(repo, GitCommand.REV_LIST, "--left-right", "--count", "$upstream...HEAD")
    val (behind, ahead) = parseBehindAhead(counts.orEmpty())
    return BranchStatus(branch, upstream, behind, ahead, lastFetch(repo))
}

/** One line from git: behind, tab, ahead. */
internal fun parseBehindAhead(output: List<String>): Pair<Int, Int> {
    val numbers = output.firstOrNull()?.split('\t')?.mapNotNull { it.trim().toIntOrNull() }
    return if (numbers?.size == 2) numbers[0] to numbers[1] else 0 to 0
}

/** Git writes the FETCH_HEAD file on every fetch, so its date is the last fetch. */
private suspend fun lastFetch(repo: GitRepository): Long? = withContext(Dispatchers.IO) {
    File(repo.repositoryFiles.headFile.parentFile, "FETCH_HEAD").lastModified().takeIf { it > 0 }
}
