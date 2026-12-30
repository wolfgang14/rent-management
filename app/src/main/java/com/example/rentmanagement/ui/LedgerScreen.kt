package com.example.rentmanagement.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.rentmanagement.data.local.entity.ChargeStatus
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitStatus
import com.example.rentmanagement.integration.LocalFormatting
import com.example.rentmanagement.integration.NativeSharing
import java.time.LocalDate

private enum class LedgerFilter(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    PARTIAL("Partially paid"),
    VACANT("Vacant"),
    NOTICE("Under notice"),
}

@Composable
fun LedgerScreen(viewModel: RentManagementViewModel) {
    val context = LocalContext.current
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val selectedPropertyId by viewModel.selectedPropertyId.collectAsStateWithLifecycle()
    val tenants by viewModel.tenants.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val charges by viewModel.charges.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val balances by viewModel.balances.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LedgerFilter.ALL) }
    var selectedTenant by remember { mutableStateOf<TenantEntity?>(null) }
    var chargeTenant by remember { mutableStateOf<TenantEntity?>(null) }
    var paymentTenant by remember { mutableStateOf<TenantEntity?>(null) }

    val visibleTenants = tenants.filter { tenant ->
        (selectedPropertyId == null || tenant.propertyId == selectedPropertyId) &&
            (query.isBlank() ||
                tenant.name.contains(query, ignoreCase = true) ||
                tenant.phone.contains(query, ignoreCase = true) ||
                units.firstOrNull { it.id == tenant.unitId }?.unitName?.contains(query, true) == true
            ) &&
            when (filter) {
                LedgerFilter.ALL -> true
                LedgerFilter.OVERDUE -> units.firstOrNull { it.id == tenant.unitId }?.status ==
                    UnitStatus.OCCUPIED_OVERDUE ||
                    charges.any {
                        it.tenantId == tenant.id && it.amountDue > it.amountPaid &&
                            it.dueDate.isBefore(LocalDate.now())
                    }
                LedgerFilter.PARTIAL -> charges.any {
                    it.tenantId == tenant.id && it.status == ChargeStatus.PARTIALLY_PAID
                }
                LedgerFilter.VACANT -> false
                LedgerFilter.NOTICE -> tenant.isUnderNotice
            }
    }
    val vacantUnits = units.filter { unit ->
        unit.status == UnitStatus.VACANT &&
            (selectedPropertyId == null || unit.propertyId == selectedPropertyId) &&
            tenants.none { it.isActive && it.unitId == unit.id }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().padding(16.dp),
    ) {
        Text("Dues & ledger", style = MaterialTheme.typography.headlineSmall)
        PropertySelector(properties, selectedPropertyId, viewModel::selectProperty, includeAll = true)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search tenant, phone, or unit") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            LedgerFilter.entries.forEach { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filter = item },
                    label = { Text(item.label) },
                )
            }
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (filter == LedgerFilter.VACANT) {
                items(vacantUnits, key = { "unit-${it.id}" }) { unit ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Vacant: ${unit.unitName}", style = MaterialTheme.typography.titleMedium)
                            Text("Capacity ${unit.capacity}")
                        }
                    }
                }
            } else {
                items(visibleTenants, key = { "tenant-${it.id}" }) { tenant ->
                    val balance = balances.firstOrNull { it.tenantId == tenant.id }
                    val unit = units.firstOrNull { it.id == tenant.unitId }
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Text(tenant.name, style = MaterialTheme.typography.titleMedium)
                            Text("${unit?.unitName ?: "Unit"} • ${tenant.phone}")
                            Text("Net due: ${LocalFormatting.rupees(balance?.netBalanceDue ?: 0)}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { selectedTenant = tenant }) { Text("Running ledger") }
                                if (tenant.isActive) {
                                    TextButton(onClick = { paymentTenant = tenant }) { Text("Record payment") }
                                    TextButton(onClick = { chargeTenant = tenant }) { Text("Add charge") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedTenant?.let { tenant ->
        TenantLedgerDialog(
            tenant = tenant,
            charges = charges.filter { it.tenantId == tenant.id },
            payments = payments.filter { it.tenantId == tenant.id },
            balance = balances.firstOrNull { it.tenantId == tenant.id },
            onDismiss = { selectedTenant = null },
            onAddCharge = {
                selectedTenant = null
                chargeTenant = tenant
            },
            onRecordPayment = {
                selectedTenant = null
                paymentTenant = tenant
            },
            onReminder = {
                NativeSharing.shareReminder(
                    context,
                    tenant.name,
                    (balances.firstOrNull { it.tenantId == tenant.id }?.netBalanceDue ?: 0).coerceAtLeast(0),
                )
            },
        ) { payment ->
            NativeSharing.sharePaymentReceipt(context, tenant, payment)
        }
    }
    chargeTenant?.let { tenant ->
        ChargeEditorDialog(
            tenant = tenant,
            onDismiss = { chargeTenant = null },
        ) { type, description, amount, date ->
            viewModel.addCharge(tenant, type, description, amount, date)
            chargeTenant = null
        }
    }
    paymentTenant?.let { tenant ->
        PaymentEditorDialog(
            tenant = tenant,
            charges = charges,
            payments = payments,
            onDismiss = { paymentTenant = null },
        ) { amount, date, mode, reference, notes ->
            viewModel.recordPayment(tenant, amount, date, mode, reference, notes)
            paymentTenant = null
        }
    }
}

@Composable
private fun TenantLedgerDialog(
    tenant: TenantEntity,
    charges: List<LedgerChargeEntity>,
    payments: List<PaymentTransactionEntity>,
    balance: com.example.rentmanagement.data.local.dao.TenantBalance?,
    onDismiss: () -> Unit,
    onAddCharge: () -> Unit,
    onRecordPayment: () -> Unit,
    onReminder: () -> Unit,
    onShareReceipt: (PaymentTransactionEntity) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${tenant.name} • Running ledger") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                Text("Total debits: ${LocalFormatting.rupees(balance?.totalDebits ?: 0)}")
                Text("Total credits: ${LocalFormatting.rupees(balance?.totalCredits ?: 0)}")
                Text("Net balance due: ${LocalFormatting.rupees(balance?.netBalanceDue ?: 0)}")
                Text("Charges", style = MaterialTheme.typography.titleMedium)
                charges.sortedBy(LedgerChargeEntity::dueDate).forEach { charge ->
                    Text(
                        "${charge.description} • ${LocalFormatting.date(charge.dueDate)} • " +
                            "${LocalFormatting.rupees(charge.amountDue - charge.amountPaid)} due • ${charge.status}",
                    )
                }
                Text("Payments", style = MaterialTheme.typography.titleMedium)
                payments.sortedByDescending(PaymentTransactionEntity::paymentDate).forEach { payment ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${LocalFormatting.date(payment.paymentDate)} • " +
                                LocalFormatting.rupees(payment.amount),
                        )
                        TextButton(onClick = { onShareReceipt(payment) }) { Text("Receipt") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            Row {
                TextButton(onClick = onAddCharge) { Text("Add charge") }
                TextButton(onClick = onRecordPayment) { Text("Record payment") }
                TextButton(onClick = onReminder) { Text("Share reminder") }
            }
        },
    )
}
