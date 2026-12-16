package com.gitwizard.git

import com.gitwizard.config.GitWizardConfig
import com.gitwizard.lruCache
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import git4idea.GitUserRegistry
import git4idea.commands.GitCommand
import git4idea.repo.GitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Service(Service.Level.PROJECT)
class BlameService(private val project: Project) {
    /** If one of these changes, the saved blame is old. */
    private data class Version(val head: String, val documentStamp: Long, val ignoreWhitespace: Boolean)

    private class Entry(val version: Version, val lines: Map<Int, BlameCommit>)

    private val cache = lruCache<String, Entry>(MAX_FILES)

    /** Lines start from 1. Empty = git cannot blame this file. */
    suspend fun blame(file: VirtualFile, documentStamp: Long, unsavedText: CharSequence?): Map<Int, BlameCommit> {
        val git = project.service<GitService>()
        val repo = git.repositoryFor(file) ?: return emptyMap()
        val head = repo.currentRevision ?: return emptyMap()
        val path = VfsUtilCore.getRelativePath(file, repo.root) ?: return emptyMap()

        val version = Version(head, documentStamp, GitWizardConfig.getInstance().blameIgnoreWhitespace)
        cache[file.path]?.let { if (it.version == version) return it.lines }

        val args = buildList {
            add("--porcelain")
            if (version.ignoreWhitespace) add("-w")
            if (unsavedText != null) addAll(listOf("--contents", "-"))
            addAll(listOf("--", path))
        }
        return withContext(Dispatchers.Default) {
            val stdin = unsavedText?.let { toFileBytes(file, it) }
            val output = git.run(repo, GitCommand.BLAME, *args.toTypedArray(), stdin = stdin)
                ?: return@withContext emptyMap()
            parseBlame(output, myEmail(repo)).also { cache[file.path] = Entry(version, it) }
        }
    }

    /** The IDE saves the email, so we do not ask git every time. */
    private suspend fun myEmail(repo: GitRepository): String? = withContext(Dispatchers.IO) {
        GitUserRegistry.getInstance(project).getOrReadUser(repo.root)?.email
    }

    /** The editor always uses \n, but the file can use \r\n. Git needs the same text as the file. */
    private fun toFileBytes(file: VirtualFile, text: CharSequence): ByteArray {
        val separator = file.detectedLineSeparator ?: "\n"
        val body = text.toString().replace("\n", separator).toByteArray(file.charset)
        return (file.bom ?: ByteArray(0)) + body
    }

    private companion object {
        const val MAX_FILES = 50
    }
}
