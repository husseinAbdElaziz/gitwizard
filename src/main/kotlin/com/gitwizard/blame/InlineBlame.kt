package com.gitwizard.blame

import com.gitwizard.config.GitWizardConfig
import com.gitwizard.git.BlameCommit
import com.gitwizard.git.BlameService
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.ui.UIUtil
import com.intellij.util.ui.update.Activatable
import com.intellij.util.ui.update.UiNotifyConnector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The blame of one editor. Use it only on the UI thread. */
class InlineBlame(
    private val project: Project,
    private val editor: Editor,
    private val file: VirtualFile,
    private val scope: CoroutineScope,
) : Disposable {
    private val marker = UncommittedLineMarker(editor)
    private var lines: Map<Int, BlameCommit> = emptyMap()
    private var inlay: Inlay<BlameRenderer>? = null
    private var loading: Job? = null

    /** The tab is hidden now. We load the blame when you open it. */
    private var reloadWhenShown = false

    init {
        editor.caretModel.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) = updateInlay()
        }, this)
        editor.document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                // The lines moved, so the old blame is wrong now.
                lines = emptyMap()
                reload(TYPING_PAUSE)
            }
        }, this)
        Disposer.register(this, UiNotifyConnector.installOn(editor.component, object : Activatable {
            override fun showNotify() {
                if (reloadWhenShown) reload()
            }
        }))
        reload()
    }

    /** Stops the old run and starts a new one. */
    fun reload(pause: Duration = Duration.ZERO) {
        loading?.cancel()
        reloadWhenShown = !UIUtil.isShowing(editor.component)
        if (reloadWhenShown) return
        loading = scope.launch(Dispatchers.EDT) {
            delay(pause)
            show(load())
        }
    }

    private suspend fun load(): Map<Int, BlameCommit> {
        val config = GitWizardConfig.getInstance()
        if (!config.inlineBlameEnabled && !config.showUncommittedAuthor) return emptyMap()
        val document = editor.document
        val isUnsaved = FileDocumentManager.getInstance().isDocumentUnsaved(document)
        val unsavedText = if (isUnsaved) document.immutableCharSequence else null
        return project.service<BlameService>().blame(file, document.modificationStamp, unsavedText)
    }

    private fun show(result: Map<Int, BlameCommit>) {
        lines = result
        updateInlay()
        val showMarks = GitWizardConfig.getInstance().showUncommittedAuthor
        marker.show(if (showMarks) result.filterValues { it.isUncommitted }.keys else emptySet())
    }

    private fun updateInlay() {
        val config = GitWizardConfig.getInstance()
        val line = editor.caretModel.logicalPosition.line
        val commit = if (config.inlineBlameEnabled) lines[line + 1] else null
        if (commit == null || line >= editor.document.lineCount) {
            removeInlay()
            return
        }
        val text = blameText(commit, config.showAuthor, config.showDate)
        val offset = editor.document.getLineEndOffset(line)
        val current = inlay
        if (current != null && current.isValid && current.offset == offset &&
            current.renderer.commit == commit && current.renderer.text == text
        ) return
        removeInlay()
        inlay = editor.inlayModel.addAfterLineEndElement(offset, true, BlameRenderer(commit, file, text))
    }

    private fun removeInlay() {
        inlay?.let { Disposer.dispose(it) }
        inlay = null
    }

    override fun dispose() {
        loading?.cancel()
        removeInlay()
        marker.show(emptySet())
    }

    private companion object {
        val TYPING_PAUSE = 500.milliseconds
    }
}
