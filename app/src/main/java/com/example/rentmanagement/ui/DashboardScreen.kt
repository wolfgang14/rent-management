package com.example.rentmanagement.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitStatus
import com.example.rentmanagement.integration.LocalFormatting
import java.time.YearMonth

@Composable
fun DashboardScreen(
    viewModel: RentManagementViewModel,
    openProperties: () -> Unit,
    openDues: () -> Unit,
) {
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val tenants by viewModel.tenants.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val balances by viewModel.balances.collectAsStateWithLifecycle()
    val selectedPropertyId by viewModel.selectedPropertyId.collectAsStateWithLifecycle()
    val currentMonth = YearMonth.now()
    val activeTenants = tenants.filter { it.isActive && matchesProperty(it.propertyId, selectedPropertyId) }
    val selectedUnits = units.filter { matchesProperty(it.propertyId, selectedPropertyId) }
    val expectedRent = activeTenants.sumOf(TenantEntity::monthlyRent)
    val collected = payments
        .filter { matchesProperty(it.propertyId, selectedPropertyId) && YearMonth.from(it.paymentDate) == currentMonth }
        .sumOf { it.amount }
    val pending = balances
        .filter { matchesProperty(it.propertyId, selectedPropertyId) }
        .sumOf { it.netBalanceDue.coerceAtLeast(0) }
    val occupied = selectedUnits.count { it.status != UnitStatus.VACANT }
    val occupancy = if (selectedUnits.isEmpty()) 0 else occupied * 100 / selectedUnits.size

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text("Rent Management", style = MaterialTheme.typography.headlineMedium)
        PropertySelector(
            properties = properties,
            selectedPropertyId = selectedPropertyId,
            onSelected = viewModel::selectProperty,
            includeAll = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Expected rent", LocalFormatting.rupees(expectedRent), Modifier.weight(1f))
            KpiCard("Collected this month", LocalFormatting.rupees(collected), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Pending / overdue", LocalFormatting.rupees(pending), Modifier.weight(1f))
            KpiCard("Occupancy", "$occupancy%", Modifier.weight(1f))
        }
        Text("Quick actions", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = openProperties) { Text("Manage properties") }
            OutlinedButton(onClick = openDues) { Text("Open dues") }
        }
        Text(
            "${activeTenants.size} active tenants across ${selectedUnits.size} units",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun KpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

private fun matchesProperty(itemPropertyId: Long, selectedPropertyId: Long?): Boolean =
    selectedPropertyId == null || selectedPropertyId == itemPropertyId
