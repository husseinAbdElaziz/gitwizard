package com.gitwizard

import com.gitwizard.git.GitService
import com.intellij.openapi.components.service
import git4idea.commands.GitCommand
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class GitServiceTest : RealRepoTestCase() {
    fun `test cancel stops git`() {
        commit("a.txt", "1", "first")
        openRepo()
        // Makes git diff wait 15 seconds.
        File(root, "slow.sh").apply { writeText("#!/bin/sh\nexec sleep 15\n") }.setExecutable(true)
        git("config", "diff.external", File(root, "slow.sh").path)
        File(root, "a.txt").writeText("2")

        val time = measureTime {
            background {
                withTimeoutOrNull(1.seconds) { project.service<GitService>().run(repo, GitCommand.DIFF, "--ext-diff") }
            }
        }
        assertTrue("Stopped after $time", time in 1.seconds..8.seconds)
    }
}
