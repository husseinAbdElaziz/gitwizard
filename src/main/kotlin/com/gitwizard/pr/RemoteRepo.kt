package com.gitwizard.pr

/** Example: host = github.com, path = owner/name. */
data class RemoteRepo(val kind: GitHost, val host: String, val path: String) {
    fun pullRequest(number: Int, title: String = "") = PullRequest(kind.label(number), title, kind.url(this, number))

    companion object {
        // https://host/owner/name.git or ssh://git@host:22/owner/name.git
        private val URL = Regex("^(https?|ssh|git)://(?:[^@/]+@)?([\\w.-]+)(:\\d+)?/(.+)$")

        // git@host:owner/name.git
        private val SCP = Regex("^(?:[^@/:]+@)?([\\w.-]+):(.+)$")

        private val SAFE_PATH = Regex("^[\\w.~-]+(/[\\w.~-]+)+$")

        /** Null = not GitHub or GitLab. */
        fun parse(remoteUrl: String): RemoteRepo? {
            val (host, rawPath) = split(remoteUrl.trim()) ?: return null
            val path = rawPath.trim('/').removeSuffix(".git")
            if (!SAFE_PATH.matches(path) || host.startsWith("-")) return null
            val kind = GitHost.of(host) ?: return null
            return RemoteRepo(kind, host, path)
        }

        private fun split(url: String): Pair<String, String>? {
            URL.find(url)?.let {
                val (scheme, host, port, path) = it.destructured
                // The ssh port does not work in a web link, so drop it.
                return (if (scheme.startsWith("http")) host + port else host) to path
            }
            return SCP.find(url)?.let { it.groupValues[1] to it.groupValues[2] }
        }
    }
}
