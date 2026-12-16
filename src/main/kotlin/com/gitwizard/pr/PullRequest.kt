package com.gitwizard.pr

/** [label] is like "PR #12" or "MR !12". */
data class PullRequest(val label: String, val title: String, val url: String)

sealed interface PullRequestResult {
    data class Found(val pullRequest: PullRequest) : PullRequestResult

    data object NotFound : PullRequestResult

    /** We could not check. [hint] tells the user what to do. */
    data class Unavailable(val hint: String) : PullRequestResult
}

internal fun pullRequestFromMessage(message: String, remote: RemoteRepo): PullRequest? =
    remote.kind.numberFromMessage(message)?.let { remote.pullRequest(it) }
