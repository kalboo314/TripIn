package com.njxzu.tripin.core.calendar

import android.Manifest
import android.content.ContentProviderOperation
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.njxzu.tripin.core.CalendarErrors
import com.njxzu.tripin.model.Trip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone

/** Adds itinerary stops to the device calendar (the Android equivalent of EventKit). */
class CalendarService(private val context: Context) {

    fun hasPermission(): Boolean = listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        .all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** Adds every slot of every day as a calendar event. Returns how many were added. */
    suspend fun addTrip(trip: Trip): Int = withContext(Dispatchers.IO) {
        if (!hasPermission()) throw CalendarErrors.accessDenied
        val calendarId = defaultCalendarId() ?: throw CalendarErrors.noCalendar

        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        val zone = ZoneId.systemDefault()
        val ops = ArrayList<ContentProviderOperation>()

        for (day in trip.days) {
            for (slot in day.slots) {
                val start = runCatching { LocalDateTime.parse("${day.date} ${slot.time}", formatter) }
                    .getOrNull() ?: continue
                val startMillis = start.atZone(zone).toInstant().toEpochMilli()
                val endMillis = runCatching { LocalDateTime.parse("${day.date} ${slot.endTime}", formatter) }
                    .getOrNull()?.atZone(zone)?.toInstant()?.toEpochMilli()
                    ?: (startMillis + maxOf(30, slot.durationMinutes) * 60_000L)

                var notes = slot.description
                if (slot.tip.isNotEmpty()) notes += "\n\n💡 ${slot.tip}"
                if (slot.estimatedCost.isNotEmpty()) notes += "\n💰 ${slot.estimatedCost}"

                ops += ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI)
                    .withValue(CalendarContract.Events.CALENDAR_ID, calendarId)
                    .withValue(CalendarContract.Events.TITLE, slot.title)
                    .withValue(CalendarContract.Events.EVENT_LOCATION, slot.location.ifEmpty { trip.city })
                    .withValue(CalendarContract.Events.DTSTART, startMillis)
                    .withValue(CalendarContract.Events.DTEND, maxOf(endMillis, startMillis + 600_000L))
                    .withValue(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                    .withValue(CalendarContract.Events.DESCRIPTION, notes.ifEmpty { null })
                    .build()
            }
        }

        try {
            context.contentResolver.applyBatch(CalendarContract.AUTHORITY, ops).size
        } catch (e: Exception) {
            throw CalendarErrors.saveFailed
        }
    }

    /** The primary writable calendar, else the first visible writable one. */
    private fun defaultCalendarId(): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}"
        context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, null, null)
            ?.use { c ->
                var first: Long? = null
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (first == null) first = id
                    if (!c.isNull(1) && c.getInt(1) == 1) return id
                }
                return first
            }
        return null
    }
}
