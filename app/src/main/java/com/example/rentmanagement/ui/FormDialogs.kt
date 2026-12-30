package com.example.rentmanagement.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.rentmanagement.data.local.entity.ChargeType
import com.example.rentmanagement.data.local.entity.ExpenseCategory
import com.example.rentmanagement.data.local.entity.FloorEntity
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.PaymentMode
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.local.entity.PropertyType
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity
import com.example.rentmanagement.integration.ContactPickerButton
import com.example.rentmanagement.integration.LocalFormatting
import java.time.LocalDate

@Composable
fun PropertyEditorDialog(
    initial: PropertyEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, PropertyType, Int) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var address by remember(initial?.id) { mutableStateOf(initial?.address.orEmpty()) }
    var type by remember(initial?.id) { mutableStateOf(initial?.propertyType ?: PropertyType.PG) }
    var dueDay by remember(initial?.id) { mutableStateOf((initial?.defaultRentDueDay ?: 1).toString()) }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    FormDialog(
        title = if (initial == null) "Add property" else "Edit property",
        onDismiss = onDismiss,
        onSave = {
            val parsedDueDay = dueDay.toIntOrNull()
            if (name.isBlank() || address.isBlank()) {
                error = "Enter a property name and address"
            } else if (parsedDueDay == null || parsedDueDay !in 1..31) {
                error = "Rent due day must be between 1 and 31"
            } else {
                onSave(name, address, type, parsedDueDay!!)
            }
        },
    ) {
        SimpleTextField("Property name", name, { name = it })
        SimpleTextField("Address", address, { address = it }, multiline = true)
        Column {
            OutlinedButton(onClick = { expanded = true }) { Text(type.name) }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                PropertyType.entries.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.name) },
                        onClick = {
                            type = item
                            expanded = false
                        },
                    )
                }
            }
        }
        SimpleTextField("Default rent due day", dueDay, { dueDay = it }, numeric = true)
        error?.let { Text(it) }
    }
}

@Composable
fun FloorEditorDialog(
    initial: FloorEntity?,
    propertyId: Long,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.floorName.orEmpty()) }
    var order by remember(initial?.id) { mutableStateOf((initial?.floorOrder ?: 0).toString()) }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }

    FormDialog(
        title = if (initial == null) "Add floor" else "Edit floor",
        onDismiss = onDismiss,
        onSave = {
            val parsedOrder = order.toIntOrNull()
            if (name.isBlank()) error = "Enter a floor name"
            else if (parsedOrder == null) error = "Enter a valid floor order"
            else onSave(name, parsedOrder)
        },
    ) {
        Text("Property #$propertyId")
        SimpleTextField("Floor name", name, { name = it })
        SimpleTextField("Display order", order, { order = it }, numeric = true)
        error?.let { Text(it) }
    }
}

@Composable
fun UnitEditorDialog(
    initial: UnitEntity?,
    floor: FloorEntity,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.unitName.orEmpty()) }
    var capacity by remember(initial?.id) { mutableStateOf((initial?.capacity ?: 1).toString()) }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }

    FormDialog(
        title = if (initial == null) "Add unit" else "Edit unit",
        onDismiss = onDismiss,
        onSave = {
            val parsedCapacity = capacity.toIntOrNull()
            if (name.isBlank()) error = "Enter a unit name"
            else if (parsedCapacity == null || parsedCapacity < 1) error = "Capacity must be at least one"
            else onSave(name, parsedCapacity)
        },
    ) {
        Text(floor.floorName)
        SimpleTextField("Room / bed name", name, { name = it })
        SimpleTextField("Capacity", capacity, { capacity = it }, numeric = true)
        error?.let { Text(it) }
    }
}

@Composable
fun TenantEditorDialog(
    unit: UnitEntity,
    defaultRentDueDay: Int,
    onDismiss: () -> Unit,
    onSave: (
        String,
        String,
        String?,
        LocalDate,
        Long,
        Long,
        Int,
        String?,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var alternatePhone by remember { mutableStateOf("") }
    var moveInDate by remember { mutableStateOf(LocalDate.now()) }
    var monthlyRent by remember { mutableStateOf("") }
    var securityDeposit by remember { mutableStateOf("") }
    var dueDay by remember { mutableStateOf(defaultRentDueDay.toString()) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    FormDialog(
        title = "Add tenant • ${unit.unitName}",
        onDismiss = onDismiss,
        onSave = {
            val rent = runCatching { LocalFormatting.parseRupees(monthlyRent) }.getOrNull()
            val deposit = runCatching { LocalFormatting.parseRupees(securityDeposit) }.getOrNull()
            val cycle = dueDay.toIntOrNull()
            if (name.isBlank() || phone.isBlank()) error = "Tenant name and phone are required"
            else if (rent == null || deposit == null) error = "Enter valid rent and deposit amounts"
            else if (cycle == null || cycle !in 1..31) error = "Rent due day must be between 1 and 31"
            else {
                onSave(
                    name,
                    phone,
                    alternatePhone.ifBlank { null },
                    moveInDate,
                    rent,
                    deposit,
                    cycle!!,
                    notes.ifBlank { null },
                )
            }
        },
    ) {
        ContactPickerButton { selectedName, selectedPhone ->
            name = selectedName
            phone = selectedPhone
        }
        SimpleTextField("Tenant name", name, { name = it })
        SimpleTextField("Phone", phone, { phone = it })
        SimpleTextField("Alternate phone", alternatePhone, { alternatePhone = it })
        DateField("Move-in date", moveInDate) { moveInDate = it }
        AmountField("Monthly rent", monthlyRent, { monthlyRent = it })
        AmountField("Security deposit", securityDeposit, { securityDeposit = it })
        SimpleTextField("Rent cycle day", dueDay, { dueDay = it }, numeric = true)
        SimpleTextField("Notes", notes, { notes = it }, multiline = true)
        error?.let { Text(it) }
    }
}

@Composable
fun NoticeDialog(
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    var exitDate by remember { mutableStateOf(LocalDate.now().plusMonths(1)) }
    FormDialog("Mark under notice", onDismiss, onSave = { onConfirm(exitDate) }) {
        DateField("Expected exit date", exitDate) { exitDate = it }
    }
}

@Composable
fun CheckoutDialog(
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, Long) -> Unit,
) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    var damage by remember { mutableStateOf("0.00") }
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog(
        title = "Checkout settlement",
        onDismiss = onDismiss,
        onSave = {
            val damageMinor = runCatching { LocalFormatting.parseRupees(damage) }.getOrNull()
            if (damageMinor == null || damageMinor < 0) error = "Enter a valid damage amount"
            else onConfirm(date, damageMinor)
        },
    ) {
        DateField("Checkout date", date) { date = it }
        AmountField("Optional damage charge", damage, { damage = it })
        error?.let { Text(it) }
    }
}

@Composable
fun ShiftTenantDialog(
    tenant: TenantEntity,
    units: List<UnitEntity>,
    tenants: List<TenantEntity>,
    properties: List<PropertyEntity>,
    onDismiss: () -> Unit,
    onShift: (UnitEntity) -> Unit,
) {
    val destinations = units.filter { unit ->
        unit.id != tenant.unitId &&
            tenants.count { it.isActive && it.unitId == unit.id } < unit.capacity
    }
    var selected by remember { mutableStateOf(destinations.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    FormDialog(
        title = "Shift ${tenant.name}",
        onDismiss = onDismiss,
        onSave = { selected?.let(onShift) },
    ) {
        if (destinations.isEmpty()) {
            Text("No unit has available capacity")
        } else {
            val current = selected
            OutlinedButton(onClick = { expanded = true }) {
                Text(
                    current?.let { unit ->
                        "${properties.firstOrNull { it.id == unit.propertyId }?.name ?: "Property"} • ${unit.unitName}"
                    } ?: "Choose unit",
                )
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                destinations.forEach { unit ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                "${properties.firstOrNull { it.id == unit.propertyId }?.name ?: "Property"} • ${unit.unitName}",
                            )
                        },
                        onClick = {
                            selected = unit
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ChargeEditorDialog(
    tenant: TenantEntity,
    onDismiss: () -> Unit,
    onSave: (ChargeType, String, Long, LocalDate) -> Unit,
) {
    var type by remember { mutableStateOf(ChargeType.MONTHLY_RENT) }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(LocalDate.now()) }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog(
        title = "Add charge • ${tenant.name}",
        onDismiss = onDismiss,
        onSave = {
            val amountMinor = runCatching { LocalFormatting.parseRupees(amount) }.getOrNull()
            if (amountMinor == null || amountMinor <= 0) error = "Enter a positive amount"
            else if (description.isBlank()) error = "Enter a description"
            else onSave(type, description, amountMinor, dueDate)
        },
    ) {
        Column {
            OutlinedButton(onClick = { expanded = true }) { Text(type.name.replace('_', ' ')) }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                ChargeType.entries.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.name.replace('_', ' ')) },
                        onClick = {
                            type = item
                            expanded = false
                        },
                    )
                }
            }
        }
        SimpleTextField("Description", description, { description = it })
        AmountField("Amount due", amount, { amount = it })
        DateField("Due date", dueDate) { dueDate = it }
        error?.let { Text(it) }
    }
}

@Composable
fun PaymentEditorDialog(
    tenant: TenantEntity,
    charges: List<LedgerChargeEntity>,
    payments: List<PaymentTransactionEntity>,
    onDismiss: () -> Unit,
    onSave: (Long, LocalDate, PaymentMode, String?, String?) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var reference by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val outstandingCharges = charges.asSequence()
        .filter { it.tenantId == tenant.id && it.amountDue > it.amountPaid }
        .sumOf { it.amountDue - it.amountPaid }
    val unappliedCredit = (
        payments.asSequence().filter { it.tenantId == tenant.id }.sumOf { it.amount } -
            charges.asSequence().filter { it.tenantId == tenant.id }.sumOf { it.amountPaid }
        ).coerceAtLeast(0)
    val fullSetoff = (outstandingCharges - unappliedCredit).coerceAtLeast(0)

    FormDialog(
        title = "Record payment • ${tenant.name}",
        onDismiss = onDismiss,
        onSave = {
            val amountMinor = runCatching { LocalFormatting.parseRupees(amount) }.getOrNull()
            if (amountMinor == null || amountMinor <= 0) error = "Enter a positive amount"
            else onSave(amountMinor, date, mode, reference.ifBlank { null }, notes.ifBlank { null })
        },
    ) {
        AmountField("Payment amount", amount, { amount = it })
        androidx.compose.material3.TextButton(onClick = {
            amount = LocalFormatting.rupeeInput(fullSetoff)
        }) {
            Text("Full setoff ${LocalFormatting.rupees(fullSetoff)}")
        }
        DateField("Payment date", date) { date = it }
        Column {
            OutlinedButton(onClick = { expanded = true }) { Text(mode.name.replace('_', ' ')) }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                PaymentMode.entries.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.name.replace('_', ' ')) },
                        onClick = {
                            mode = item
                            expanded = false
                        },
                    )
                }
            }
        }
        SimpleTextField("Reference ID", reference, { reference = it })
        SimpleTextField("Notes", notes, { notes = it }, multiline = true)
        error?.let { Text(it) }
    }
}

@Composable
fun ExpenseEditorDialog(
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory, Long, LocalDate, String?) -> Unit,
) {
    var category by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var notes by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog(
        title = "Add expense",
        onDismiss = onDismiss,
        onSave = {
            val amountMinor = runCatching { LocalFormatting.parseRupees(amount) }.getOrNull()
            if (amountMinor == null || amountMinor <= 0) error = "Enter a positive amount"
            else onSave(category, amountMinor, date, notes.ifBlank { null })
        },
    ) {
        Column {
            OutlinedButton(onClick = { expanded = true }) { Text(category.name.replace('_', ' ')) }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                ExpenseCategory.entries.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.name.replace('_', ' ')) },
                        onClick = {
                            category = item
                            expanded = false
                        },
                    )
                }
            }
        }
        AmountField("Expense amount", amount, { amount = it })
        DateField("Expense date", date) { date = it }
        SimpleTextField("Notes", notes, { notes = it }, multiline = true)
        error?.let { Text(it) }
    }
}
