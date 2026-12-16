package com.gitwizard

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vcs.ProjectLevelVcsManager
import com.intellij.openapi.vcs.VcsDirectoryMapping
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.HeavyPlatformTestCase
import com.intellij.testFramework.PlatformTestUtil
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.TimeUnit

/** We use a real git repository, not a fake one, because we read real git output. */
abstract class RealRepoTestCase : HeavyPlatformTestCase() {
    protected lateinit var root: File
    protected lateinit var repo: GitRepository

    override fun setUp() {
        super.setUp()
        root = createTempDirectory()
        git("init", "-b", "main")
        git("config", "user.email", "me@example.com")
        git("config", "user.name", "Me")
        git("config", "commit.gpgsign", "false")
    }

    /** Call it after the first commit. */
    protected fun openRepo() {
        val vcs = ProjectLevelVcsManager.getInstance(project)
        vcs.directoryMappings = listOf(VcsDirectoryMapping(root.path, "Git"))
        val rootFile = virtualFile("")
        repo = background { GitRepositoryManager.getInstance(project).getRepositoryForRoot(rootFile) }!!
    }

    protected fun commit(path: String, text: String, message: String) {
        File(root, path).apply { parentFile.mkdirs() }.writeText(text)
        git("add", ".")
        git("commit", "-m", message)
    }

    protected fun virtualFile(path: String): VirtualFile =
        LocalFileSystem.getInstance().refreshAndFindFileByIoFile(File(root, path))!!

    protected fun waitFor(what: String, condition: () -> Boolean) =
        PlatformTestUtil.waitWithEventsDispatching("No $what", condition, 10)

    /** The IDE does not allow git on the UI thread. */
    protected fun <T> background(action: suspend () -> T): T {
        val future = ApplicationManager.getApplication().executeOnPooledThread<T> { runBlocking { action() } }
        return PlatformTestUtil.waitForFuture(future, TimeUnit.SECONDS.toMillis(20))
    }

    protected fun git(vararg args: String, env: Map<String, String> = emptyMap()) {
        val builder = ProcessBuilder("git", *args).directory(root).redirectErrorStream(true)
        builder.environment() += env
        val process = builder.start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(output, 0, process.waitFor())
    }
}
