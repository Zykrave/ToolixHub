package com.zykrave.toolixhub.ui.screens.tools.calculators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zykrave.toolixhub.ui.components.ResultCard
import com.zykrave.toolixhub.ui.components.ToolixCard
import com.zykrave.toolixhub.ui.components.ToolixTabRow
import com.zykrave.toolixhub.ui.components.ToolixToolScaffold
import java.text.DecimalFormat
import kotlin.math.abs

@Composable
fun PercentageCalculatorScreen(
    onBack: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("% of Value", "Ratio / Share", "Change %")
    val scrollStates = List(tabs.size) { rememberScrollState() }

    var percentInput by remember { mutableStateOf("15") }
    var valueInput by remember { mutableStateOf("250") }
    var partInput by remember { mutableStateOf("35") }
    var totalInput by remember { mutableStateOf("140") }
    var initialInput by remember { mutableStateOf("80") }
    var finalInput by remember { mutableStateOf("120") }

    ToolixToolScaffold(
        title = "Percentage Calculator",
        onBack = onBack,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ToolixTabRow(
                tabs = tabs,
                selectedTabIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollStates[selectedTab])
                    .padding(16.dp)
            ) {
                when (selectedTab) {
                    0 -> ModePercentOf(
                        percentInput = percentInput,
                        onPercentChange = { percentInput = it },
                        valueInput = valueInput,
                        onValueChange = { valueInput = it }
                    )
                    1 -> ModeRatio(
                        partInput = partInput,
                        onPartChange = { partInput = it },
                        totalInput = totalInput,
                        onTotalChange = { totalInput = it }
                    )
                    2 -> ModeChange(
                        initialInput = initialInput,
                        onInitialChange = { initialInput = it },
                        finalInput = finalInput,
                        onFinalChange = { finalInput = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePercentOf(
    percentInput: String,
    onPercentChange: (String) -> Unit,
    valueInput: String,
    onValueChange: (String) -> Unit
) {
    val percent = percentInput.toDoubleOrNull() ?: 0.0
    val value = valueInput.toDoubleOrNull() ?: 0.0
    val result = (percent / 100.0) * value
    val df = DecimalFormat("#,##0.##")

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ToolixCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("What is X% of Y?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = percentInput,
                    onValueChange = onPercentChange,
                    label = { Text("Percentage (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("percent_input_x")
                )
                OutlinedTextField(
                    value = valueInput,
                    onValueChange = onValueChange,
                    label = { Text("Total Value (Y)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("percent_input_y")
                )
            }
        }

        ResultCard(
            label = "Calculated Result",
            value = df.format(result),
            subtitle = "${df.format(percent)}% of ${df.format(value)} is ${df.format(result)}"
        )
    }
}

@Composable
private fun ModeRatio(
    partInput: String,
    onPartChange: (String) -> Unit,
    totalInput: String,
    onTotalChange: (String) -> Unit
) {
    val part = partInput.toDoubleOrNull() ?: 0.0
    val total = totalInput.toDoubleOrNull() ?: 1.0
    val percentage = if (total != 0.0) (part / total) * 100.0 else 0.0
    val df = DecimalFormat("#,##0.##")

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ToolixCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("X is what percentage of Y?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = partInput,
                    onValueChange = onPartChange,
                    label = { Text("Part (X)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalInput,
                    onValueChange = onTotalChange,
                    label = { Text("Total (Y)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        ResultCard(
            label = "Percentage Share",
            value = "${df.format(percentage)}%",
            subtitle = "${df.format(part)} is ${df.format(percentage)}% of ${df.format(total)}"
        )
    }
}

@Composable
private fun ModeChange(
    initialInput: String,
    onInitialChange: (String) -> Unit,
    finalInput: String,
    onFinalChange: (String) -> Unit
) {
    val initial = initialInput.toDoubleOrNull() ?: 0.0
    val finalVal = finalInput.toDoubleOrNull() ?: 0.0
    val diff = finalVal - initial
    val percentChange = if (initial != 0.0) (diff / initial) * 100.0 else 0.0
    val df = DecimalFormat("#,##0.##")

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ToolixCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Percentage Increase / Decrease", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = initialInput,
                    onValueChange = onInitialChange,
                    label = { Text("Initial Value") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = finalInput,
                    onValueChange = onFinalChange,
                    label = { Text("Final Value") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val prefix = if (percentChange > 0) "+" else ""
        val statusText = if (percentChange >= 0) "Increase of" else "Decrease of"

        ResultCard(
            label = "Percentage Change",
            value = "$prefix${df.format(percentChange)}%",
            subtitle = "$statusText ${df.format(abs(diff))} (from ${df.format(initial)} to ${df.format(finalVal)})"
        )
    }
}
