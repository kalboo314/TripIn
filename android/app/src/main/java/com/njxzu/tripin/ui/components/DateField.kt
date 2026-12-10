package com.njxzu.tripin.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.njxzu.tripin.core.util.fromPickerMillis
import com.njxzu.tripin.core.util.toPickerMillis
import com.njxzu.tripin.ui.theme.TripTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val display = DateTimeFormatter.ofPattern("MMM d, yyyy")

/** "Label ........ [Mar 4, 2026]" row that opens a Material date picker (iOS compact DatePicker). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit, minDate: LocalDate? = null) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TripTheme.navy, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(
            date.format(display), color = TripTheme.coral, fontWeight = FontWeight.Medium,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(TripTheme.gray6)
                .clickable { open = true }.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
    if (open) {
        val minMillis = minDate?.toPickerMillis()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.toPickerMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = minMillis == null || utcTimeMillis >= minMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(it.fromPickerMillis()) }
                    open = false
                }) { Text("OK", color = TripTheme.coral) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel", color = TripTheme.textSecondary) } },
        ) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    selectedDayContainerColor = TripTheme.coral,
                    todayDateBorderColor = TripTheme.coral,
                    todayContentColor = TripTheme.coral,
                ),
            )
        }
    }
}
