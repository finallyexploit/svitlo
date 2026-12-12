package dev.svitlo

import java.util.Locale

object Fmt {
    fun hhmm(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    fun countdown(minutes: Int): String =
        String.format(Locale.US, "%d:%02d", minutes / 60, minutes % 60)
}
