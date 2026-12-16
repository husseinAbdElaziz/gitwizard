package com.gitwizard.git

data class BlameCommit(
    val hash: String,
    val author: String,
    /** In seconds, not milliseconds. */
    val time: Long,
    val summary: String,
    val isMine: Boolean = false,
) {
    /** Not committed yet? Git gives a hash with only zeros. */
    val isUncommitted: Boolean = hash.all { it == '0' }

    val displayAuthor: String get() = if (isMine || isUncommitted) "You" else author
}

private val BLAME_HEADER = Regex("^([0-9a-f]{40,64}) \\d+ (\\d+)(?: \\d+)?$")

/** Git prints the details of each commit only once, so we save them for the next lines. */
internal fun parseBlame(output: List<String>, myEmail: String?): Map<Int, BlameCommit> {
    val lines = HashMap<Int, BlameCommit>()
    val commits = HashMap<String, BlameCommit>()
    val details = HashMap<String, String>()
    var hash: String? = null
    var line = 0

    for (raw in output) {
        val current = hash
        if (current == null) {
            val header = BLAME_HEADER.find(raw) ?: continue
            hash = header.groupValues[1]
            line = header.groupValues[2].toInt()
            details.clear()
        } else if (raw.startsWith("\t")) {
            // The line with a tab is the code. It is always the last line of the block.
            lines[line] = commits.getOrPut(current) { blameCommit(current, details, myEmail) }
            hash = null
        } else {
            details[raw.substringBefore(' ')] = raw.substringAfter(' ', "")
        }
    }
    return lines
}

private fun blameCommit(hash: String, details: Map<String, String>, myEmail: String?) = BlameCommit(
    hash = hash,
    author = details["author"].orEmpty(),
    time = details["author-time"]?.toLongOrNull() ?: 0,
    summary = details["summary"].orEmpty(),
    isMine = myEmail != null && details["author-mail"]?.trim('<', '>').equals(myEmail, ignoreCase = true),
)
