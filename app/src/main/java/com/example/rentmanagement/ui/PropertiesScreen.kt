package com.example.rentmanagement.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.rentmanagement.data.local.entity.FloorEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity
import com.example.rentmanagement.data.local.entity.UnitStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesScreen(viewModel: RentManagementViewModel) {
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val floors by viewModel.floors.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val tenants by viewModel.tenants.collectAsStateWithLifecycle()
    val selectedPropertyId by viewModel.selectedPropertyId.collectAsStateWithLifecycle()
    var propertyEditorOpen by remember { mutableStateOf(false) }
    var propertyBeingEdited by remember { mutableStateOf<PropertyEntity?>(null) }
    var floorEditorOpen by remember { mutableStateOf(false) }
    var floorBeingEdited by remember { mutableStateOf<FloorEntity?>(null) }
    var unitEditorOpen by remember { mutableStateOf(false) }
    var unitBeingEdited by remember { mutableStateOf<UnitEntity?>(null) }
    var editingFloor by remember { mutableStateOf<FloorEntity?>(null) }
    var selectedUnit by remember { mutableStateOf<UnitEntity?>(null) }
    var tenantUnit by remember { mutableStateOf<UnitEntity?>(null) }
    var tenantForNotice by remember { mutableStateOf<TenantEntity?>(null) }
    var tenantForCheckout by remember { mutableStateOf<TenantEntity?>(null) }
    var tenantForShift by remember { mutableStateOf<TenantEntity?>(null) }

    LaunchedEffect(properties, selectedPropertyId) {
        if (selectedPropertyId == null && properties.isNotEmpty()) {
            viewModel.selectProperty(properties.first().id)
        }
    }

    val property = properties.firstOrNull { it.id == selectedPropertyId }
    val propertyFloors = floors.filter { it.propertyId == selectedPropertyId }.sortedBy(FloorEntity::floorOrder)
    val propertyUnits = units.filter { it.propertyId == selectedPropertyId }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text("Properties & floor plan", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PropertySelector(properties, selectedPropertyId, viewModel::selectProperty)
            Button(onClick = {
                propertyBeingEdited = null
                propertyEditorOpen = true
            }) { Text("Add property") }
        }
        if (property == null) {
            Text("Add a property to start building your floor plan.")
        } else {
            Text("${property.address} • ${property.propertyType.name}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    propertyBeingEdited = property
                    propertyEditorOpen = true
                }) { Text("Edit property") }
                Button(onClick = {
                    floorBeingEdited = null
                    floorEditorOpen = true
                }) { Text("Add floor") }
                if (propertyFloors.isNotEmpty()) {
                    Button(onClick = {
                        editingFloor = propertyFloors.first()
                        unitBeingEdited = null
                        unitEditorOpen = true
                    }) { Text("Add unit") }
                }
            }
            if (propertyFloors.isEmpty()) {
                Text("No floors yet. Add a floor to create rooms or beds.")
            }
            propertyFloors.forEach { floor ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(floor.floorName, style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = {
                                floorBeingEdited = floor
                                floorEditorOpen = true
                            }) { Text("Edit floor") }
                            TextButton(onClick = {
                                editingFloor = floor
                                unitBeingEdited = null
                                unitEditorOpen = true
                            }) { Text("Add unit") }
                        }
                        val floorUnits = propertyUnits.filter { it.floorId == floor.id }
                        if (floorUnits.isEmpty()) {
                            Text("No units on this floor")
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(floorUnits, key = UnitEntity::id) { unit ->
                                    UnitCard(unit) { selectedUnit = unit }
                                }
                            }
                        }
                    }
                }
            }
        }
        Text("Vacant  •  Occupied clear  •  Overdue  •  Under notice", style = MaterialTheme.typography.labelMedium)
    }

    if (propertyEditorOpen) {
        PropertyEditorDialog(
            initial = propertyBeingEdited,
            onDismiss = { propertyEditorOpen = false },
        ) { name, address, type, dueDay ->
            viewModel.saveProperty(propertyBeingEdited?.id, name, address, type, dueDay)
            propertyEditorOpen = false
        }
    }
    if (floorEditorOpen && property != null) {
        FloorEditorDialog(
            initial = floorBeingEdited,
            propertyId = property.id,
            onDismiss = { floorEditorOpen = false },
        ) { name, order ->
            viewModel.saveFloor(floorBeingEdited?.id, property.id, name, order)
            floorEditorOpen = false
        }
    }
    if (unitEditorOpen && editingFloor != null) {
        UnitEditorDialog(
            initial = unitBeingEdited,
            floor = editingFloor!!,
            onDismiss = { unitEditorOpen = false },
        ) { name, capacity ->
            viewModel.saveUnit(
                unitBeingEdited?.id,
                editingFloor!!.id,
                editingFloor!!.propertyId,
                name,
                capacity,
            )
            unitEditorOpen = false
        }
    }
    if (selectedUnit != null) {
        val currentUnit = selectedUnit!!
        ModalBottomSheet(
            onDismissRequest = { selectedUnit = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            UnitDetailSheet(
                unit = currentUnit,
                tenants = tenants.filter { it.unitId == currentUnit.id },
                onEdit = {
                    editingFloor = propertyFloors.firstOrNull { it.id == currentUnit.floorId }
                    unitBeingEdited = currentUnit
                    unitEditorOpen = true
                },
                onAddTenant = { tenantUnit = currentUnit },
                onNotice = { tenantForNotice = it },
                onCheckout = { tenantForCheckout = it },
                onShift = { tenantForShift = it },
            )
        }
    }
    tenantUnit?.let { unit ->
        TenantEditorDialog(
            unit = unit,
            defaultRentDueDay = properties.firstOrNull { it.id == unit.propertyId }?.defaultRentDueDay ?: 1,
            onDismiss = { tenantUnit = null },
        ) { name, phone, alternate, moveIn, rent, deposit, cycle, notes ->
            viewModel.addTenant(
                unit.id,
                unit.propertyId,
                name,
                phone,
                alternate,
                moveIn,
                rent,
                deposit,
                cycle,
                notes,
            )
            tenantUnit = null
        }
    }
    tenantForNotice?.let { tenant ->
        NoticeDialog(
            onDismiss = { tenantForNotice = null },
            onConfirm = { date ->
                viewModel.markUnderNotice(tenant.id, date)
                tenantForNotice = null
            },
        )
    }
    tenantForCheckout?.let { tenant ->
        CheckoutDialog(
            onDismiss = { tenantForCheckout = null },
            onConfirm = { date, damage ->
                viewModel.checkout(tenant.id, date, damage)
                tenantForCheckout = null
                selectedUnit = null
            },
        )
    }
    tenantForShift?.let { tenant ->
        ShiftTenantDialog(
            tenant = tenant,
            units = units,
            tenants = tenants,
            properties = properties,
            onDismiss = { tenantForShift = null },
        ) { destination ->
            viewModel.shiftTenant(tenant.id, destination.id, destination.propertyId)
            tenantForShift = null
            selectedUnit = null
        }
    }
}

@Composable
private fun UnitCard(unit: UnitEntity, onClick: () -> Unit) {
    val background = when (unit.status) {
        UnitStatus.VACANT -> Color(0xFFE1F3E7)
        UnitStatus.OCCUPIED_CLEAR -> Color(0xFFE2EEFF)
        UnitStatus.OCCUPIED_OVERDUE -> Color(0xFFFFE3E3)
        UnitStatus.UNDER_NOTICE -> Color(0xFFFFF1CC)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .size(width = 126.dp, height = 90.dp)
            .background(background, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(unit.unitName, style = MaterialTheme.typography.titleSmall)
        Text(unit.status.name.replace('_', ' '), style = MaterialTheme.typography.labelSmall)
        Text("Capacity ${unit.capacity}", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun UnitDetailSheet(
    unit: UnitEntity,
    tenants: List<TenantEntity>,
    onEdit: () -> Unit,
    onAddTenant: () -> Unit,
    onNotice: (TenantEntity) -> Unit,
    onCheckout: (TenantEntity) -> Unit,
    onShift: (TenantEntity) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(20.dp),
    ) {
        Text(unit.unitName, style = MaterialTheme.typography.headlineSmall)
        Text("Status: ${unit.status.name.replace('_', ' ')} • Capacity: ${unit.capacity}")
        OutlinedButton(onClick = onEdit) { Text("Edit unit") }
        if (tenants.count(TenantEntity::isActive) < unit.capacity) {
            Button(onClick = onAddTenant) { Text("Add tenant") }
        }
        tenants.forEach { tenant ->
            Text("${tenant.name} • ${tenant.phone}")
            if (tenant.isActive) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onShift(tenant) }) { Text("Shift room") }
                    TextButton(onClick = { onNotice(tenant) }) { Text("Notice") }
                    TextButton(onClick = { onCheckout(tenant) }) { Text("Checkout") }
                }
            } else {
                Text("Checked out ${tenant.checkoutDate ?: ""}")
            }
        }
    }
}
