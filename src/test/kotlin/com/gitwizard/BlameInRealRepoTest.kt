package com.gitwizard

import com.gitwizard.blame.BlameRenderer
import com.gitwizard.blame.EditorBlames
import com.gitwizard.git.BlameService
import com.gitwizard.pr.PullRequestResult
import com.gitwizard.pr.PullRequestService
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile

class BlameInRealRepoTest : RealRepoTestCase() {
    private lateinit var file: VirtualFile

    override fun setUp() {
        super.setUp()
        git("remote", "add", "origin", "git@github.com:me/app.git")
        commit("src/a.txt", "one\ntwo\nthree\n", "feat: first (#12)")
        openRepo()
        file = virtualFile("src/a.txt")
    }

    fun `test blame on a saved file`() {
        val lines = background { project.service<BlameService>().blame(file, 1, null) }
        assertEquals(setOf(1, 2, 3), lines.keys)
        assertEquals("feat: first (#12)", lines[2]!!.summary)
        assertEquals("You", lines[2]!!.displayAuthor)
    }

    fun `test unsaved text moves the lines`() {
        val lines = background { project.service<BlameService>().blame(file, 2, "new\none\ntwo\nthree\n") }
        assertTrue(lines[1]!!.isUncommitted)
        assertFalse(lines[2]!!.isUncommitted)
        assertEquals(4, lines.size)
    }

    fun `test pr link comes from the commit message`() {
        val service = project.service<PullRequestService>()
        val result = background { service.find(repo, service.remoteFor(repo)!!, repo.currentRevision!!) }
        assertEquals("https://github.com/me/app/pull/12", (result as PullRequestResult.Found).pullRequest.url)
    }

    fun `test each editor shows blame and follows typing`() {
        val editor = openEditor()
        waitFor("blame text") { blame(editor)?.text?.endsWith("feat: first (#12)") == true }

        WriteCommandAction.runWriteCommandAction(project) { editor.document.insertString(0, "new\n") }
        editor.caretModel.moveToOffset(0)
        waitFor("uncommitted text") { blame(editor)?.text == "You • Uncommitted changes" }
        assertEquals(1, editor.markupModel.allHighlighters.size)

        editor.caretModel.moveToOffset(editor.document.textLength - 2)
        waitFor("old line again") { blame(editor)?.commit?.isUncommitted == false }
        assertEquals(1, blames(editor).size)
    }

    fun `test blame follows a new commit`() {
        val editor = openEditor()
        waitFor("first blame") { blame(editor)?.text?.endsWith("feat: first (#12)") == true }
        git("commit", "--amend", "-m", "feat: renamed")
        background { repo.update() }
        waitFor("new blame") { blame(editor)?.text?.endsWith("feat: renamed") == true }
    }

    private fun openEditor(): Editor {
        project.service<EditorBlames>().start()
        // Tabs in the test IDE are not real code tabs, so we create one.
        val document = FileDocumentManager.getInstance().getDocument(file)!!
        val editor = EditorFactory.getInstance().createEditor(document, project, file, false, EditorKind.MAIN_EDITOR)
        Disposer.register(testRootDisposable) { EditorFactory.getInstance().releaseEditor(editor) }
        return editor
    }

    private fun blames(editor: Editor) =
        editor.inlayModel.getAfterLineEndElementsInRange(0, editor.document.textLength, BlameRenderer::class.java)

    private fun blame(editor: Editor): BlameRenderer? = blames(editor).firstOrNull()?.renderer
}
