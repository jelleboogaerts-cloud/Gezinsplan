package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object CalendarLinkBuilder {

    fun buildGoogleCalendarUrl(event: SportEventModel): String {
        val (hour, minute) = parseHourMinute(event.timeText)
        val startCal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val currentDay = get(Calendar.DAY_OF_WEEK)
            val targetDay = event.day.javaDayOfWeek
            var daysAhead = (targetDay - currentDay + 7) % 7
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            if (daysAhead == 0 && timeInMillis < System.currentTimeMillis()) {
                daysAhead = 7
            }
            add(Calendar.DAY_OF_YEAR, daysAhead)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MINUTE, event.durationMinutes.coerceAtLeast(15))
        }

        val fmt = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)
        val dates = "${fmt.format(startCal.time)}/${fmt.format(endCal.time)}"

        val title = "${event.sport} - ${event.who}"
        val details = buildString {
            append("Wekelijks sportmoment via Gezinsplan.")
            if (event.reminderMinutesBefore > 0) {
                append("\nTip: stel melding ${event.reminderMinutesBefore} min vooraf in.")
            }
        }

        return Uri.Builder()
            .scheme("https")
            .authority("calendar.google.com")
            .path("/calendar/render")
            .appendQueryParameter("action", "TEMPLATE")
            .appendQueryParameter("text", title)
            .appendQueryParameter("dates", dates)
            .appendQueryParameter("details", details)
            .appendQueryParameter("location", event.location)
            .appendQueryParameter("recur", "RRULE:FREQ=WEEKLY")
            .build()
            .toString()
    }

    fun openGoogleCalendarReminder(context: Context, event: SportEventModel): Boolean {
        return try {
            val url = buildGoogleCalendarUrl(event)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun parseHourMinute(timeText: String): Pair<Int, Int> {
        val clean = timeText.trim().replace('.', ':')
        val match = Regex("""(\d{1,2}):(\d{2})""").find(clean)
        val h = match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 18
        val m = match?.groupValues?.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h to m
    }
}
