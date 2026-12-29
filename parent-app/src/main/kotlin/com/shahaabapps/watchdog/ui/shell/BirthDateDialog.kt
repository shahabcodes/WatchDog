@file:OptIn(ExperimentalMaterial3Api::class)

package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.isBirthDate
import java.time.Instant
import java.time.ZoneId

/**
 * The calendar a parent sets or corrects a child's date of birth on: the same one the child's
 * own set-up shows, opened on the date stored now ([bornMillis]). Only days that give an age can
 * be chosen. "Done" hands the day to [onSave]; nothing is stored until then. While a date is
 * stored, "Clear" hands over null: the child then has no date of birth and no age is shown.
 */
@Composable
internal fun BirthDateDialog(bornMillis: Long?, onDismiss: () -> Unit, onSave: (Long?) -> Unit) {
    val now = remember { System.currentTimeMillis() }
    // The years a date of birth can fall in: this one (as the phone counts it) back to the oldest age read.
    val thisYear = remember(now) { Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).year }
    val years = remember(thisYear) { (thisYear - OLDEST_AGE - 1)..thisYear }
    val days = remember(now) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = isBirthDate(utcTimeMillis, now)
            override fun isSelectableYear(year: Int): Boolean = year in years
        }
    }
    val picker = rememberDatePickerState(
        // A stored date that gives no age (a mistyped year) is not shown as chosen.
        initialSelectedDateMillis = bornMillis?.takeIf { isBirthDate(it, now) },
        yearRange = years,
        selectableDates = days,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = picker.selectedDateMillis != null,
                onClick = { picker.selectedDateMillis?.let(onSave) },
            ) { Text(str(R.string.p_done)) }
        },
        dismissButton = {
            Row {
                if (bornMillis != null) TextButton(onClick = { onSave(null) }) { Text(str(R.string.p_clear)) }
                TextButton(onClick = onDismiss) { Text(str(R.string.p_cancel)) }
            }
        },
    ) {
        DatePicker(state = picker)
    }
}
