package com.gitwizard.blame

import com.gitwizard.git.onGitOrConfigChange
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.Service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Every code editor gets its own blame. Use it only on the UI thread. */
@Service(Service.Level.PROJECT)
class EditorBlames(private val project: Project, private val scope: CoroutineScope) : Disposable {
    private val blames = HashMap<Editor, InlineBlame>()
    private var started = false

    fun start() {
        if (started) return
        started = true
        Disposer.register(this, CommitPopup(project, scope))

        val factory = EditorFactory.getInstance()
        factory.addEditorFactoryListener(object : EditorFactoryListener {
            override fun editorCreated(event: EditorFactoryEvent) = attach(event.editor)

            override fun editorReleased(event: EditorFactoryEvent) {
                blames.remove(event.editor)?.let { Disposer.dispose(it) }
            }
        }, this)
        factory.allEditors.forEach(::attach)

        project.onGitOrConfigChange(this) {
            scope.launch(Dispatchers.EDT) { blames.values.forEach { it.reload() } }
        }
    }

    private fun attach(editor: Editor) {
        // Only real code tabs. No console, no diff, no preview.
        if (editor.project != project || editor.editorKind != EditorKind.MAIN_EDITOR) return
        if (editor in blames) return
        val file = FileDocumentManager.getInstance().getFile(editor.document) ?: return
        if (!file.isInLocalFileSystem) return
        val blame = InlineBlame(project, editor, file, scope)
        blames[editor] = blame
        Disposer.register(this, blame)
    }

    override fun dispose() = blames.clear()
}
