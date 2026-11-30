package com.example.gymtracker.ui.screens.train

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Lucide
import com.example.gymtracker.data.WeightUnit
import com.example.gymtracker.domain.DateUtil
import com.example.gymtracker.ui.components.atoms.AppDivider
import com.example.gymtracker.ui.components.atoms.AppOutlinedButton
import com.example.gymtracker.ui.components.atoms.Section
import com.example.gymtracker.ui.format.grouped
import com.example.gymtracker.ui.format.plural
import com.example.gymtracker.ui.screens.history.RecentSessions
import com.example.gymtracker.ui.screens.history.SessionRow
import com.example.gymtracker.ui.screens.history.dayLabel
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Spacing

/** The newest sessions, each opening its detail, and "All sessions" for the History page. */
@Composable
fun HistorySection(
    recent: RecentSessions,
    unit: WeightUnit,
    onOpenSession: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val today = DateUtil.todayEpochDay()
    Section(
        title = "History",
        modifier = modifier,
        trailing = {
            Text("${grouped(recent.total)} ${plural(recent.total, "session")}", style = AppText.bodyS, color = scheme.onSurfaceVariant)
        },
    ) {
        if (recent.rows.isEmpty()) {
            Text("Finished workouts land here.", style = AppText.body, color = scheme.onSurfaceVariant)
            return@Section
        }
        recent.rows.forEachIndexed { i, row ->
            if (i > 0) AppDivider()
            SessionRow(row = row, dayLabel = dayLabel(row.dateEpochDay, today), unit = unit, onClick = { onOpenSession(row.sessionId) })
        }
        Spacer(Modifier.height(Spacing.s))
        AppOutlinedButton("All sessions", onClick = onOpenHistory, icon = Lucide.History, modifier = Modifier.fillMaxWidth())
    }
}
