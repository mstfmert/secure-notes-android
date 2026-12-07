package io.github.mstfmert.securenotes.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Shows the 60-digit safety number as a 3 x 4 grid of 5-digit groups. */
@Composable
fun SafetyNumberCard(groups: List<String>, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier.testTag(SAFETY_NUMBER_TAG)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .semantics { contentDescription = "Safety number " + groups.joinToString(" ") },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { group ->
                        Text(
                            text = group,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

const val SAFETY_NUMBER_TAG = "safety_number"
