package com.gitwizard.pr

/** All GitHub and GitLab differences are here. New host? Add it here. */
enum class GitHost(val displayName: String, val cli: String) {
    GITHUB("GitHub", "gh") {
        private val merge = Regex("^Merge pull request #(\\d+) from ")
        private val squash = Regex("\\(#(\\d+)\\)\\s*$")

        override val numberField = "number"

        override fun label(number: Int) = "PR #$number"

        override fun url(repo: RemoteRepo, number: Int) = "https://${repo.host}/${repo.path}/pull/$number"

        override fun lookupPath(repo: RemoteRepo, hash: String) = "repos/${repo.path}/commits/$hash/pulls"

        override fun findNumber(message: String): MatchResult? {
            val subject = message.lineSequence().first()
            return merge.find(subject) ?: squash.find(subject)
        }
    },

    GITLAB("GitLab", "glab") {
        private val merge = Regex("^See merge request \\S*!(\\d+)\\s*$", RegexOption.MULTILINE)
        private val squash = Regex("\\(!(\\d+)\\)\\s*$")

        override val numberField = "iid"

        override fun label(number: Int) = "MR !$number"

        override fun url(repo: RemoteRepo, number: Int) = "https://${repo.host}/${repo.path}/-/merge_requests/$number"

        // GitLab wants "/" as "%2F" in the project path.
        override fun lookupPath(repo: RemoteRepo, hash: String) =
            "projects/${repo.path.replace("/", "%2F")}/repository/commits/$hash/merge_requests"

        override fun findNumber(message: String): MatchResult? =
            merge.find(message) ?: squash.find(message.lineSequence().first())
    };

    abstract val numberField: String

    abstract fun label(number: Int): String

    abstract fun url(repo: RemoteRepo, number: Int): String

    /** The API path that gives the PRs of a commit. */
    abstract fun lookupPath(repo: RemoteRepo, hash: String): String

    /** The PR number must be in group 1. */
    protected abstract fun findNumber(message: String): MatchResult?

    fun numberFromMessage(message: String): Int? = findNumber(message)?.groupValues?.get(1)?.toIntOrNull()

    companion object {
        /** Also works for company hosts, like gitlab.my.org. */
        fun of(hostName: String): GitHost? = entries.find { hostName.contains(it.name, ignoreCase = true) }
    }
}
