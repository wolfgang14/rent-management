package com.example.rentmanagement.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.ExpenseEntity
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.integration.LocalBackupManager
import com.example.rentmanagement.integration.LocalFormatting
import com.example.rentmanagement.integration.NativeSharing
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class PendingRestore(val uri: Uri, val sqlite: Boolean)

@Composable
fun MoreScreen(viewModel: RentManagementViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val tenants by viewModel.tenants.collectAsStateWithLifecycle()
    val charges by viewModel.charges.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val balances by viewModel.balances.collectAsStateWithLifecycle()
    val selectedPropertyId by viewModel.selectedPropertyId.collectAsStateWithLifecycle()
    var expenseDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var restoreRequest by remember { mutableStateOf<PendingRestore?>(null) }

    val selectedExpenses = expenses.filter {
        selectedPropertyId == null || it.propertyId == selectedPropertyId
    }.sortedByDescending(ExpenseEntity::date)
    val currentMonth = YearMonth.now()
    val collectedThisMonth = payments.filter {
        (selectedPropertyId == null || it.propertyId == selectedPropertyId) &&
            YearMonth.from(it.paymentDate) == currentMonth
    }.sumOf { it.amount }
    val expensesThisMonth = selectedExpenses.filter { YearMonth.from(it.date) == currentMonth }
        .sumOf(ExpenseEntity::amount)
    val netThisMonth = collectedThisMonth - expensesThisMonth
    val pendingTotal = balances.filter {
        selectedPropertyId == null || it.propertyId == selectedPropertyId
    }.sumOf { it.netBalanceDue.coerceAtLeast(0) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                performSafAction(context, uri, "CSV report saved") {
                    val csv = createFinancialCsv(
                        tenants = tenants,
                        balances = balances,
                        expenses = selectedExpenses,
                        charges = charges,
                        payments = payments,
                        selectedPropertyId = selectedPropertyId,
                    )
                    writeTextDocument(context, uri, csv)
                }.also { statusMessage = it }
            }
        }
    }
    val jsonBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                performSafAction(context, uri, "JSON backup saved") {
                    LocalBackupManager.writeJson(context, uri)
                }.also { statusMessage = it }
            }
        }
    }
    val sqliteBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.sqlite3"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                performSafAction(context, uri, "SQLite backup saved") {
                    LocalBackupManager.writeSqlite(context, uri)
                }.also { statusMessage = it }
            }
        }
    }
    val jsonRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { restoreRequest = PendingRestore(it, sqlite = false) } }
    val sqliteRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { restoreRequest = PendingRestore(it, sqlite = true) } }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text("More", style = MaterialTheme.typography.headlineSmall)
        PropertySelector(properties, selectedPropertyId, viewModel::selectProperty, includeAll = true)
        Text("Expenses", style = MaterialTheme.typography.titleLarge)
        Button(onClick = { expenseDialog = true }, enabled = properties.isNotEmpty()) {
            Text("Add expense")
        }
        selectedExpenses.forEach { expense ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(expense.category.name.replace('_', ' '), style = MaterialTheme.typography.titleMedium)
                    Text("${LocalFormatting.date(expense.date)} • ${LocalFormatting.rupees(expense.amount)}")
                    expense.notes?.let { Text(it) }
                }
            }
        }
        Text("Reports", style = MaterialTheme.typography.titleLarge)
        Card(Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(12.dp),
            ) {
                Text("Collection vs expense • ${currentMonth}")
                Text("Collected: ${LocalFormatting.rupees(collectedThisMonth)}")
                Text("Expenses: ${LocalFormatting.rupees(expensesThisMonth)}")
                Text("Net: ${LocalFormatting.rupees(netThisMonth)}")
                Text("Pending dues: ${LocalFormatting.rupees(pendingTotal)}")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                csvLauncher.launch("rent-report-${LocalDate.now()}.csv")
            }) { Text("Export CSV") }
            OutlinedButton(onClick = {
                val reportLines = buildList {
                    add("Report period: $currentMonth")
                    add("Collected: ${LocalFormatting.rupees(collectedThisMonth)}")
                    add("Expenses: ${LocalFormatting.rupees(expensesThisMonth)}")
                    add("Net: ${LocalFormatting.rupees(netThisMonth)}")
                    add("Pending: ${LocalFormatting.rupees(pendingTotal)}")
                    addAll(
                        balances.filter { selectedPropertyId == null || it.propertyId == selectedPropertyId }
                            .map { "${it.tenantName}: ${LocalFormatting.rupees(it.netBalanceDue)}" },
                    )
                }
                NativeSharing.sharePdfReport(context, "Collection and pending dues", reportLines)
            }) { Text("Share PDF report") }
        }
        Text("Local backup & restore", style = MaterialTheme.typography.titleLarge)
        Text("Backups stay on the device or in a location you choose. Restore replaces local app data.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                jsonBackupLauncher.launch("rent-management-${LocalDate.now()}.json")
            }) { Text("Backup JSON") }
            OutlinedButton(onClick = {
                sqliteBackupLauncher.launch("rent-management-${LocalDate.now()}.db")
            }) { Text("Backup SQLite") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                jsonRestoreLauncher.launch(arrayOf("application/json", "text/json"))
            }) { Text("Restore JSON") }
            OutlinedButton(onClick = {
                sqliteRestoreLauncher.launch(
                    arrayOf("application/vnd.sqlite3", "application/x-sqlite3", "application/octet-stream"),
                )
            }) { Text("Restore SQLite") }
        }
        statusMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    }

    if (expenseDialog && properties.isNotEmpty()) {
        val propertyId = selectedPropertyId ?: properties.first().id
        ExpenseEditorDialog(
            onDismiss = { expenseDialog = false },
        ) { category, amount, date, notes ->
            viewModel.saveExpense(null, propertyId, category, amount, date, notes)
            expenseDialog = false
        }
    }
    restoreRequest?.let { pending ->
        AlertDialog(
            onDismissRequest = { restoreRequest = null },
            title = { Text("Replace local data?") },
            text = { Text("This restore replaces all properties, tenants, expenses, charges, and payments.") },
            confirmButton = {
                TextButton(onClick = {
                    restoreRequest = null
                    scope.launch {
                        statusMessage = performSafAction(context, pending.uri, "Restore completed") {
                            if (pending.sqlite) LocalBackupManager.restoreSqlite(context, pending.uri)
                            else LocalBackupManager.restoreJson(context, pending.uri)
                        }
                    }
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { restoreRequest = null }) { Text("Cancel") }
            },
        )
    }
}

private suspend fun performSafAction(
    context: Context,
    uri: Uri,
    success: String,
    action: suspend () -> Unit,
): String {
    return try {
        action()
        success
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        error.message ?: "Could not access ${uri.lastPathSegment ?: "the selected document"}"
    }
}

private suspend fun writeTextDocument(context: Context, uri: Uri, contents: String) {
    val output = context.contentResolver.openOutputStream(uri, "w")
        ?: throw IllegalStateException("Could not open the selected CSV destination")
    output.bufferedWriter(Charsets.UTF_8).use { it.write(contents) }
}

private fun createFinancialCsv(
    tenants: List<com.example.rentmanagement.data.local.entity.TenantEntity>,
    balances: List<com.example.rentmanagement.data.local.dao.TenantBalance>,
    expenses: List<ExpenseEntity>,
    charges: List<LedgerChargeEntity>,
    payments: List<PaymentTransactionEntity>,
    selectedPropertyId: Long?,
): String = buildString {
    appendLine(
        LocalFormatting.csvRow(
            listOf("Record Type", "Name / Category", "Date", "Amount", "Net Due", "Notes"),
        ),
    )
    val balanceById = balances.associateBy { it.tenantId }
    tenants.filter { selectedPropertyId == null || it.propertyId == selectedPropertyId }
        .forEach { tenant ->
            appendLine(
                LocalFormatting.csvRow(
                    listOf(
                        "Tenant",
                        tenant.name,
                        "",
                        "",
                        LocalFormatting.rupees(balanceById[tenant.id]?.netBalanceDue ?: 0),
                        tenant.phone,
                    ),
                ),
            )
        }
        charges.filter { selectedPropertyId == null || it.propertyId == selectedPropertyId }
            .forEach { charge ->
                appendLine(
                    LocalFormatting.csvRow(
                        listOf(
                            "Charge ${charge.type.name}",
                            charge.description,
                            LocalFormatting.date(charge.dueDate),
                            LocalFormatting.rupees(charge.amountDue),
                            LocalFormatting.rupees(charge.amountDue - charge.amountPaid),
                            charge.status.name,
                        ),
                    ),
                )
            }
        payments.filter { selectedPropertyId == null || it.propertyId == selectedPropertyId }
            .forEach { payment ->
                appendLine(
                    LocalFormatting.csvRow(
                        listOf(
                            "Payment ${payment.paymentMode.name}",
                            payment.referenceId.orEmpty(),
                            LocalFormatting.date(payment.paymentDate),
                            LocalFormatting.rupees(payment.amount),
                            "",
                            payment.notes.orEmpty(),
                        ),
                    ),
                )
            }
    expenses.forEach { expense ->
        appendLine(
            LocalFormatting.csvRow(
                listOf(
                    "Expense",
                    expense.category.name,
                    LocalFormatting.date(expense.date),
                    LocalFormatting.rupees(expense.amount),
                    "",
                    expense.notes.orEmpty(),
                ),
            ),
        )
    }
}
