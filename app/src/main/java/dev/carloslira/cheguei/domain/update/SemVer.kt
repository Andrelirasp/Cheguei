package dev.carloslira.cheguei.domain.update

/**
 * Semantic version (major.minor.patch) parser and numeric comparator.
 */
data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int =
        compareValuesBy(this, other, SemVer::major, SemVer::minor, SemVer::patch)

    companion object {
        fun parse(raw: String): SemVer? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null

            val withoutPrefix = if (trimmed.startsWith("v", ignoreCase = true)) {
                trimmed.substring(1)
            } else {
                trimmed
            }
            val core = withoutPrefix
                .substringBefore('+')
                .substringBefore('-')

            val parts = core.split('.')
            if (parts.size != 3) return null

            val numbers = parts.map { part ->
                if (part.isEmpty() || !part.all { it in '0'..'9' }) return null
                part.toIntOrNull()?.takeIf { it >= 0 } ?: return null
            }

            return SemVer(
                major = numbers[0],
                minor = numbers[1],
                patch = numbers[2],
            )
        }

        fun isNewer(remoteTag: String, currentVersion: String): Boolean {
            val remote = parse(remoteTag) ?: return false
            val current = parse(currentVersion) ?: return false
            return remote > current
        }
    }
}
