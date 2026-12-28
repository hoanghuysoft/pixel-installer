package com.techfox.pixelinstaller.presentation.reliability.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.GlobalBottomSheet
import com.techfox.pixelinstaller.presentation.reliability.model.CrashFilters
import com.techfox.pixelinstaller.presentation.reliability.util.CrashTimeFormatter
import com.techfox.pixelinstaller.presentation.setting.components.SettingsCardGroup
import com.techfox.pixelinstaller.presentation.setting.components.SettingsNavRow
import com.techfox.pixelinstaller.presentation.setting.components.SettingsSwitchRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrashFilterSheet(
    filters: CrashFilters,
    onDateSelected: (Long?) -> Unit,
    onSystemOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    GlobalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.reliability_filter_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            val dateSub = filters.dateStart?.let { CrashTimeFormatter.dateOnly(it) }
                ?: stringResource(R.string.reliability_filter_no_date)

            SettingsCardGroup(
                title = "",
                items = buildList {
                    add {
                        SettingsNavRow(
                            title = stringResource(R.string.reliability_filter_date),
                            subtitle = dateSub,
                            icon = Icons.Rounded.CalendarMonth,
                            onClick = { showDatePicker = true },
                        )
                    }
                    if (filters.dateStart != null) {
                        add {
                            SettingsNavRow(
                                title = stringResource(R.string.reliability_filter_clear_date),
                                icon = Icons.Rounded.Clear,
                                iconTint = MaterialTheme.colorScheme.error,
                                titleColor = MaterialTheme.colorScheme.error,
                                showChevron = false,
                                onClick = { onDateSelected(null) },
                            )
                        }
                    }
                    add {
                        SettingsSwitchRow(
                            title = stringResource(R.string.reliability_filter_system_apps),
                            subtitle = stringResource(R.string.reliability_filter_system_apps_body),
                            icon = Icons.Rounded.Memory,
                            checked = filters.systemOnly,
                            onCheckedChange = onSystemOnlyChanged,
                        )
                    }
                },
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveButton(
                    onClick = {
                        onClearFilters()
                        onDismiss()
                    },
                    text = stringResource(R.string.reliability_filter_clear_all),
                    icon = Icons.Rounded.DeleteSweep,
                    mode = ButtonMode.Outline,
                    enabled = filters.isActive || filters.query.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                ExpressiveButton(
                    onClick = onDismiss,
                    text = stringResource(R.string.reliability_filter_apply),
                    mode = ButtonMode.Normal,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = filters.dateStart?.let(CrashTimeFormatter::localDayStartToUtcDate),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val utc = pickerState.selectedDateMillis
                        onDateSelected(utc?.let(CrashTimeFormatter::utcDateToLocalDayStart))
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.reliability_filter_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.reliability_ai_cancel))
                }
            },
        ) {
            DatePicker(
                state = pickerState,
                title = {
                    Text(
                        text = stringResource(R.string.reliability_filter_pick_date),
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    )
                },
            )
        }
    }
}
