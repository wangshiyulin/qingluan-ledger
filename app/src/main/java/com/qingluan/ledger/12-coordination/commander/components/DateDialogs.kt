package com.qingluan.ledger

import androidx.compose.runtime.Composable
import java.time.*

@Composable
fun AppDateDialog(date: LocalDate, dismiss: () -> Unit, select: (LocalDate) -> Unit) {
    PeriodPicker(date, "day", dismiss) {
        select(it)
        dismiss()
    }
}

@Composable
fun AppTimeDialog(time: LocalTime, dismiss: () -> Unit, select: (LocalTime) -> Unit) {
    MomentMenu(LocalDate.now(), time, "time", dismiss) { _, t ->
        select(t)
        dismiss()
    }
}
