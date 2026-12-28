package com.techfox.pixelinstaller.presentation.reliability.util

import android.text.format.DateUtils
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CrashTimeFormatter {
    fun relative(timeMillis: Long, nowMillis: Long = System.currentTimeMillis()): String =
        DateUtils.getRelativeTimeSpanString(
            timeMillis,
            nowMillis,
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()

    fun absolute(timeMillis: Long): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(timeMillis))

    fun dateOnly(timeMillis: Long): String =
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(timeMillis))

    /**
     * Converts a Material 3 DatePicker UTC midnight timestamp into the start of
     * that same calendar day in the device's local timezone.
     */
    fun utcDateToLocalDayStart(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return Calendar.getInstance().apply {
            set(
                utc.get(Calendar.YEAR),
                utc.get(Calendar.MONTH),
                utc.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0,
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Converts a local day start timestamp back to UTC midnight for pre-selecting
     * in Material 3 DatePicker.
     */
    fun localDayStartToUtcDate(localMillis: Long): Long {
        val local = Calendar.getInstance().apply {
            timeInMillis = localMillis
        }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH),
            )
        }.timeInMillis
    }
}
