package com.gitwizard.blame

import com.gitwizard.git.GitService
import com.gitwizard.pr.PullRequestService
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.editor.event.EditorMouseListener
import com.intellij.openapi.editor.event.EditorMouseMotionListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.Balloon
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.JBColor
import com.intellij.ui.awt.RelativePoint
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.awt.Point
import kotlin.time.Duration.Companion.milliseconds

/** Opens when the mouse is on the grey text. Stays open while the mouse is inside it. */
class CommitPopup(private val project: Project, private val scope: CoroutineScope) : Disposable {
    private class Shown(val inlay: Inlay<*>, val panel: CommitPanel, val balloon: Balloon)

    private var shown: Shown? = null
    private var waitingFor: Inlay<*>? = null
    private var showing: Job? = null
    private var hiding: Job? = null

    init {
        val editors = EditorFactory.getInstance().eventMulticaster
        editors.addEditorMouseMotionListener(object : EditorMouseMotionListener {
            override fun mouseMoved(e: EditorMouseEvent) {
                if (e.editor.project == project) onMouseMoved(e)
            }
        }, this)
        editors.addEditorMouseListener(object : EditorMouseListener {
            override fun mouseExited(e: EditorMouseEvent) {
                if (e.editor.project == project) onMouseLeft()
            }
        }, this)
    }

    private fun onMouseMoved(e: EditorMouseEvent) {
        val inlay = e.inlay
        val renderer = inlay?.renderer as? BlameRenderer
        if (inlay == null || renderer == null || renderer.commit.isUncommitted) onMouseLeft()
        else onMouseOver(inlay, renderer, e.mouseEvent.x)
    }

    private fun onMouseOver(inlay: Inlay<*>, renderer: BlameRenderer, mouseX: Int) {
        hiding?.cancel()
        if (inlay == waitingFor || inlay == openPopup()?.inlay) return
        showing?.cancel()
        waitingFor = inlay
        showing = scope.launch(Dispatchers.EDT) {
            delay(SHOW_DELAY)
            waitingFor = null
            show(inlay, renderer, mouseX)
        }
    }

    private fun onMouseLeft() {
        showing?.cancel()
        waitingFor = null
        val popup = openPopup() ?: return
        if (hiding?.isActive == true) return
        hiding = scope.launch(Dispatchers.EDT) {
            // Wait a little, so you have time to move the mouse into the popup.
            do delay(HIDE_DELAY) while (popup.panel.getMousePosition(true) != null)
            hide()
        }
    }

    /** The popup can close itself, like with Esc. So always check here if it is open. */
    private fun openPopup(): Shown? = shown?.takeIf { !it.balloon.isDisposed }

    private fun hide() {
        shown?.balloon?.hide()
        shown = null
    }

    private fun show(inlay: Inlay<*>, renderer: BlameRenderer, mouseX: Int) {
        val bounds = inlay.bounds ?: return
        hide()
        val editor = inlay.editor
        val panel = CommitPanel(project, renderer.commit)
        val balloon = createBalloon(panel)
        shown = Shown(inlay, panel, balloon)
        // The popup does not move with the text, so close it on scroll.
        editor.scrollingModel.addVisibleAreaListener({ event ->
            if (event.oldRectangle?.location != event.newRectangle.location) balloon.hide()
        }, balloon)
        balloon.show(
            RelativePoint(editor.contentComponent, Point(mouseX, bounds.y + bounds.height)),
            Balloon.Position.below,
        )
        loadPullRequest(renderer, panel, balloon)
    }

    private fun createBalloon(panel: CommitPanel): Balloon =
        JBPopupFactory.getInstance().createBalloonBuilder(panel)
            .setFillColor(UIUtil.getToolTipBackground())
            .setBorderColor(JBColor.border())
            .setContentInsets(JBUI.emptyInsets())
            .setFadeoutTime(0)
            .setAnimationCycle(0)
            .setHideOnClickOutside(true)
            .setHideOnKeyOutside(true)
            .setHideOnLinkClick(false)
            .setBlockClicksThroughBalloon(true)
            .setDisposable(this)
            .createBalloon()

    private fun loadPullRequest(renderer: BlameRenderer, panel: CommitPanel, balloon: Balloon) {
        val repo = project.service<GitService>().repositoryFor(renderer.file) ?: return
        val service = project.service<PullRequestService>()
        val remote = service.remoteFor(repo) ?: return
        panel.showSearching()
        balloon.revalidate()
        scope.launch(Dispatchers.EDT) {
            val result = service.find(repo, remote, renderer.commit.hash)
            if (balloon.isDisposed) return@launch
            panel.showPullRequest(result)
            balloon.revalidate()
        }
    }

    override fun dispose() {
        showing?.cancel()
        hiding?.cancel()
        hide()
    }

    private companion object {
        val SHOW_DELAY = 250.milliseconds
        val HIDE_DELAY = 400.milliseconds
    }
}
