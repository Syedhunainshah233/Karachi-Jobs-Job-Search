package com.syedtechdevelopers.karachijobs.util

import java.time.Duration
import java.time.OffsetDateTime

fun timeAgo(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    val then = runCatching { OffsetDateTime.parse(iso) }
        .recoverCatching { OffsetDateTime.parse(iso.replace(" ", "T") + if (iso.contains('+') || iso.endsWith("Z")) "" else "Z") }
        .getOrNull() ?: return ""
    val d = Duration.between(then, OffsetDateTime.now())
    val mins = d.toMinutes()
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 60 * 24 -> "${d.toHours()}h ago"
        d.toDays() == 1L -> "1 day ago"
        d.toDays() < 30 -> "${d.toDays()} days ago"
        else -> "30+ days ago"
    }
}

fun String?.orDash(): String = if (this.isNullOrBlank()) "-" else this

val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
fun String.isEmail() = EMAIL_REGEX.matches(trim())
fun String.isPhone() = trim().count { it.isDigit() } in 10..13
