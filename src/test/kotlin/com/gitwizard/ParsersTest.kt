package com.gitwizard

import com.gitwizard.blame.blameText
import com.gitwizard.blame.toRanges
import com.gitwizard.branches.BranchStatus
import com.gitwizard.branches.parseBehindAhead
import com.gitwizard.branches.parseOutdatedBranches
import com.gitwizard.git.BlameCommit
import com.gitwizard.git.parseBlame
import com.gitwizard.pr.GitHost
import com.gitwizard.pr.PullRequestResult
import com.gitwizard.pr.RemoteRepo
import com.gitwizard.pr.pullRequestFromJson
import com.gitwizard.pr.pullRequestFromMessage
import com.gitwizard.pr.resultFromError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ParsersTest {
    private val github = RemoteRepo(GitHost.GITHUB, "github.com", "me/app")
    private val gitlab = RemoteRepo(GitHost.GITLAB, "gitlab.com", "team/web/app")

    @Test
    fun `blame reads every line and knows my commits`() {
        val hash = "a".repeat(40)
        val none = "0".repeat(40)
        val output = listOf(
            "$hash 1 1 2", "author Sam", "author-mail <Sam@x.com>", "author-time 100", "summary first", "\tauthor fake",
            // Same commit again, so git does not print the details again.
            "$hash 2 2", "\t",
            "$none 3 3 1", "author Not Committed Yet", "author-mail <not.committed.yet>", "author-time 200", "summary x", "\tc",
        )
        val lines = parseBlame(output, "sam@x.com")
        assertEquals(setOf(1, 2, 3), lines.keys)
        assertEquals(BlameCommit(hash, "Sam", 100, "first", isMine = true), lines[1])
        assertEquals("You", lines[2]!!.displayAuthor)
        assertSame(lines[1], lines[2])
        assertTrue(lines[3]!!.isUncommitted)
    }

    @Test
    fun `remote urls`() {
        val expected = github
        for (url in listOf(
            "git@github.com:me/app.git",
            "https://github.com/me/app.git",
            "https://token@github.com/me/app",
            "ssh://git@github.com:22/me/app.git",
        )) assertEquals(url, expected, RemoteRepo.parse(url))
        assertEquals(gitlab, RemoteRepo.parse("git@gitlab.com:team/web/app.git"))
        assertEquals("gitlab.my.org:8443", RemoteRepo.parse("https://gitlab.my.org:8443/a/b.git")!!.host)
        assertNull(RemoteRepo.parse("git@example.com:me/app.git"))
        assertNull(RemoteRepo.parse("/home/me/github/app"))
        assertNull(RemoteRepo.parse("https://github.com/me/app?x=1"))
    }

    @Test
    fun `pr number from message`() {
        assertEquals("https://github.com/me/app/pull/12", pullRequestFromMessage("fix: login (#12)", github)?.url)
        assertEquals("PR #7", pullRequestFromMessage("Merge pull request #7 from me/x\n\ntitle", github)?.label)
        assertNull(pullRequestFromMessage("fix #12 in login", github))
        assertNull(pullRequestFromMessage("", github))
        assertEquals(
            "https://gitlab.com/team/web/app/-/merge_requests/34",
            pullRequestFromMessage("Merge branch 'x' into 'main'\n\nfix\n\nSee merge request team/web/app!34", gitlab)?.url,
        )
    }

    @Test
    fun `pr from api json`() {
        val pulls = """[{"number":1,"title":"old","merged_at":null},{"number":2,"title":"good","merged_at":"2026-01-01"}]"""
        assertEquals("PR #2", pullRequestFromJson(pulls, github)?.label)
        assertEquals("MR !5", pullRequestFromJson("""[{"iid":5,"id":99,"title":"t","merged_at":null}]""", gitlab)?.label)
        assertNull(pullRequestFromJson("[]", github))
        assertNull(pullRequestFromJson("""{"message":"Not Found"}""", github))
        assertNull(pullRequestFromJson("not json {", github))
    }

    @Test
    fun `cli errors`() {
        assertEquals(PullRequestResult.NotFound, resultFromError("gh: No commit found for SHA: abc (HTTP 422)", GitHost.GITHUB))
        assertEquals(PullRequestResult.NotFound, resultFromError("glab: 404 Commit Not Found (HTTP 404)", GitHost.GITLAB))
        assertEquals(
            PullRequestResult.Unavailable("Run \"gh auth login\" to see the PR"),
            resultFromError("To get started with GitHub CLI, please run:  gh auth login", GitHost.GITHUB),
        )
        assertEquals(PullRequestResult.Unavailable("Could not reach GitLab"), resultFromError("no such host", GitHost.GITLAB))
    }

    @Test
    fun `branch status text`() {
        assertEquals(2 to 1, parseBehindAhead(listOf("2\t1")))
        assertEquals(0 to 0, parseBehindAhead(emptyList()))
        val status = BranchStatus("a&b", "origin/a&b", behind = 2, ahead = 1)
        assertEquals("a&b ↓2 ↑1", status.text(showCounts = true))
        assertEquals("a&b", status.text(showCounts = false))
        assertTrue(status.tooltip().startsWith("<html>Branch: a&amp;b<br>Tracking: origin/a&amp;b<br>Behind: 2<br>Ahead: 1<br>"))
    }

    @Test
    fun `inline text looks like vscode`() {
        val commit = BlameCommit("a".repeat(40), "Sam", 1_000, "feat: create plugin", isMine = true)
        val now = (1_000 + 4 * 60) * 1000L
        assertEquals("You, 4 minutes ago • feat: create plugin", blameText(commit, true, true, now))
        assertEquals("feat: create plugin", blameText(commit, false, false, now))
        assertEquals("You • Uncommitted changes", blameText(commit.copy(hash = "0".repeat(40)), true, true, now))
    }

    @Test
    fun `neighbour lines are joined`() {
        assertEquals(listOf(1..3, 7..7), toRanges(setOf(7, 2, 1, 3)))
    }

    @Test
    fun `outdated branches skip new, current and protected ones`() {
        val old = "2020-01-02T03:04:05+02:00"
        val output = listOf("old\t$old\tabcdef1234", "cur\t$old\ta", "main\t$old\ta", "new\t2026-12-01T00:00:00Z\ta", "bad")
        val result = parseOutdatedBranches(output, "cur", Instant.parse("2026-01-01T00:00:00Z"))
        assertEquals(listOf("old"), result.map { it.name })
        assertEquals("abcdef12", result.single().hash)
    }
}
