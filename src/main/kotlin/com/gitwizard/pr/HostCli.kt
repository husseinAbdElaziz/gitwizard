package com.gitwizard.pr

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.GeneralCommandLine.ParentEnvironmentType
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.openapi.diagnostic.logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TIMEOUT_MS = 10_000

private val LOG = logger<PullRequestService>()

/** Uses your own `gh` or `glab` login. It only reads. */
internal suspend fun askHost(remote: RemoteRepo, hash: String): PullRequestResult = withContext(Dispatchers.IO) {
    val host = remote.kind
    val command = GeneralCommandLine(host.cli, "api", "--hostname", remote.host, host.lookupPath(remote, hash))
        .withParentEnvironmentType(ParentEnvironmentType.CONSOLE)
        .withEnvironment(mapOf("GH_PROMPT_DISABLED" to "1", "NO_PROMPT" to "1", "NO_COLOR" to "1"))
        .withCharset(Charsets.UTF_8)
    val output = try {
        CapturingProcessHandler(command).runProcess(TIMEOUT_MS, true)
    } catch (e: ExecutionException) {
        LOG.debug("${host.cli} did not start", e)
        return@withContext PullRequestResult.Unavailable("Install ${host.cli} to see the PR")
    }
    if (output.isTimeout || output.exitCode != 0) {
        LOG.debug("${host.cli} failed: ${output.stderr}")
        return@withContext resultFromError(output.stderr, host)
    }
    pullRequestFromJson(output.stdout, remote)?.let { PullRequestResult.Found(it) } ?: PullRequestResult.NotFound
}

private val LOGGED_OUT = Regex("auth login|\\b401\\b")
private val UNKNOWN_COMMIT = Regex("\\b(404|422)\\b")

/** 404 and 422 are normal: the commit is not pushed yet. */
internal fun resultFromError(stderr: String, host: GitHost): PullRequestResult = when {
    LOGGED_OUT.containsMatchIn(stderr) -> PullRequestResult.Unavailable("Run \"${host.cli} auth login\" to see the PR")
    UNKNOWN_COMMIT.containsMatchIn(stderr) -> PullRequestResult.NotFound
    else -> PullRequestResult.Unavailable("Could not reach ${host.displayName}")
}

/** One commit can have many PRs. We take the merged one first. */
internal fun pullRequestFromJson(json: String, remote: RemoteRepo): PullRequest? {
    val root = try {
        JsonParser.parseString(json)
    } catch (_: JsonParseException) {
        return null
    }
    if (!root.isJsonArray) return null
    val items = root.asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
    val best = items.firstOrNull { it.text("merged_at") != null } ?: items.firstOrNull() ?: return null
    val number = best.text(remote.kind.numberField)?.toIntOrNull() ?: return null
    return remote.pullRequest(number, best.text("title").orEmpty())
}

private fun JsonObject.text(name: String): String? =
    get(name)?.takeIf(JsonElement::isJsonPrimitive)?.asString
