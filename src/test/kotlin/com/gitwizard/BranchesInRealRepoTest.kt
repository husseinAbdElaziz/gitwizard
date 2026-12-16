package com.gitwizard

import com.gitwizard.branches.OutdatedBranches
import com.gitwizard.branches.fetchMainRepository
import com.gitwizard.branches.loadBranchStatus
import com.intellij.codeInsight.completion.CodeCompletionHandlerBase
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vcs.ui.CommitMessage

class BranchesInRealRepoTest : RealRepoTestCase() {
    private val longAgo = mapOf("GIT_COMMITTER_DATE" to "2020-01-02T03:04:05Z", "GIT_AUTHOR_DATE" to "2020-01-02T03:04:05Z")

    fun `test fetch updates the behind and ahead counts`() {
        commit("a.txt", "1", "first")
        val remote = createTempDirectory().path
        git("clone", "--bare", root.path, remote)
        git("remote", "add", "origin", remote)
        // The remote has a new commit, and we do not know it before the fetch.
        commit("a.txt", "2", "from a friend")
        git("push", remote, "main")
        git("reset", "--hard", "HEAD~1")
        git("update-ref", "refs/remotes/origin/main", "HEAD")
        git("branch", "--set-upstream-to=origin/main")
        commit("b.txt", "1", "mine")
        openRepo()

        val before = background { loadBranchStatus(project) }
        assertEquals("main ↑1", before.text(showCounts = true))
        assertNull(before.lastFetch)

        background { fetchMainRepository(project) }
        val after = background { loadBranchStatus(project) }
        assertEquals("main ↓1 ↑1", after.text(showCounts = true))
        assertEquals("origin/main", after.upstream)
        assertNotNull(after.lastFetch)
    }

    fun `test finds and deletes an outdated branch`() {
        git("commit", "--allow-empty", "-m", "old", env = longAgo)
        git("branch", "feature/old")
        commit("a.txt", "1", "new")
        git("branch", "feature/new")
        openRepo()

        val outdated = project.service<OutdatedBranches>()
        val found = background { outdated.find() }
        assertEquals(listOf("feature/old"), found.map { it.name })

        outdated.delete(found)
        waitFor("delete") { repo.branches.findLocalBranch("feature/old") == null }
        assertEquals(emptyList<Any>(), background { outdated.find() })
        assertNotNull(repo.branches.findLocalBranch("feature/new"))
    }

    fun `test completion replaces the whole branch name`() {
        commit("a.txt", "1", "first")
        git("branch", "feature/login-page")
        openRepo()
        val message = CommitMessage(project)
        Disposer.register(testRootDisposable, message)
        message.text = "merge feature/log"
        // No real screen in tests, so the message box has no editor. We open one.
        val editor = EditorFactory.getInstance().createEditor(message.editorField.document, project)
        Disposer.register(testRootDisposable) { EditorFactory.getInstance().releaseEditor(editor) }
        editor.caretModel.moveToOffset(message.text.length)

        CodeCompletionHandlerBase(CompletionType.BASIC).invokeCompletion(project, editor)
        waitFor("completion") { message.text == "merge feature/login-page" }
    }
}
