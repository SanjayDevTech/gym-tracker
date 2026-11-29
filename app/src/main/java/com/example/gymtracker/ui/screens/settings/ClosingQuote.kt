package com.example.gymtracker.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Lucide
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Rich
import com.example.gymtracker.ui.theme.Spacing

/** The Settings page's sign-off: one big, faint line and a small note under it. */
@Composable
fun ClosingQuote(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(top = Spacing.xxl, start = Spacing.xs)) {
        Text(
            "Consistency\nbeats intensity.",
            style = AppText.quote,
            color = scheme.onSurface.copy(alpha = 0.16f),
        )
        Spacer(Modifier.height(Spacing.m))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Made with", style = AppText.bodyS, color = scheme.onSurfaceVariant)
            Icon(
                Lucide.Heart,
                contentDescription = "love",
                tint = Rich.Records.ink,
                modifier = Modifier.padding(horizontal = Spacing.xs).size(14.dp),
            )
            Text("for every rep", style = AppText.bodyS, color = scheme.onSurfaceVariant)
        }
    }
}
