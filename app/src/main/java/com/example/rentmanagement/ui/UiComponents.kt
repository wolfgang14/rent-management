package com.example.rentmanagement.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.integration.LocalFormatting
import java.time.LocalDate

@Composable
fun PropertySelector(
    properties: List<PropertyEntity>,
    selectedPropertyId: Long?,
    onSelected: (Long?) -> Unit,
    includeAll: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = properties.firstOrNull { it.id == selectedPropertyId }
    Column {
        OutlinedButton(onClick = { expanded = true }) {
            Text(current?.name ?: if (includeAll) "All properties" else "Choose property")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (includeAll) {
                DropdownMenuItem(
                    text = { Text("All properties") },
                    onClick = {
                        onSelected(null)
                        expanded = false
                    },
                )
            }
            properties.forEach { property ->
                DropdownMenuItem(
                    text = { Text(property.name) },
                    onClick = {
                        onSelected(property.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun AmountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("$label (₹)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SimpleTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
    multiline: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
        ),
        singleLine = !multiline,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
            ) { content() }
        },
        confirmButton = { TextButton(onClick = onSave) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DateField(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
) {
    var value by remember(date) { mutableStateOf(date.toString()) }
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            value = input
            runCatching { LocalDate.parse(input) }.getOrNull()?.let(onDateChange)
        },
        label = { Text("$label (YYYY-MM-DD)") },
        supportingText = { Text(LocalFormatting.date(date)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun DialogActionRow(
    actions: List<Pair<String, () -> Unit>>,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        actions.forEach { (label, action) ->
            TextButton(onClick = action) { Text(label) }
        }
    }
}
