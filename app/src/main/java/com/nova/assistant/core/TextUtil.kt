package com.nova.assistant.core

object TextUtil {
    private val punct = Regex("[.,;!?\"'()\\[\\]{}«»؟،؛…\\-_]")
    private val spaces = Regex("\\s+")

    /** Lowercases, unifies Persian/Arabic letters & digits, ZWNJ -> space, strips punctuation. */
    fun norm(s: String): String {
        val sb = StringBuilder()
        for (c in s.lowercase()) {
            sb.append(
                when (c) {
                    in '۰'..'۹' -> '0' + (c - '۰')
                    in '٠'..'٩' -> '0' + (c - '٠')
                    'ي' -> 'ی'
                    'ك' -> 'ک'
                    'ة' -> 'ه'
                    '\u200c' -> ' '
                    else -> c
                }
            )
        }
        return spaces.replace(punct.replace(sb, " "), " ").trim()
    }

    fun similarity(a: String, b: String): Float {
        if (a.isEmpty() && b.isEmpty()) return 1f
        return 1f - lev(a, b).toFloat() / maxOf(a.length, b.length)
    }

    private fun lev(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }
}
