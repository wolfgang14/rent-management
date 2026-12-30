package com.example.rentmanagement.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.rentmanagement.RentManagementApplication
import com.example.rentmanagement.data.local.dao.TenantBalance
import com.example.rentmanagement.data.local.entity.ChargeType
import com.example.rentmanagement.data.local.entity.ExpenseCategory
import com.example.rentmanagement.data.local.entity.ExpenseEntity
import com.example.rentmanagement.data.local.entity.FloorEntity
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.PaymentMode
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.local.entity.PropertyType
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity
import com.example.rentmanagement.data.local.entity.UnitStatus
import com.example.rentmanagement.data.repository.CheckoutSettlement
import com.example.rentmanagement.data.repository.LedgerRepository
import com.example.rentmanagement.data.repository.PropertyRepository
import com.example.rentmanagement.data.repository.TenantRepository
import com.example.rentmanagement.data.repository.UnitRepository
import com.example.rentmanagement.data.repository.FloorRepository
import com.example.rentmanagement.data.repository.ExpenseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class RentManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RentManagementApplication
    private val propertiesRepository: PropertyRepository = app.propertyRepository
    private val floorsRepository: FloorRepository = app.floorRepository
    private val unitsRepository: UnitRepository = app.unitRepository
    private val tenantsRepository: TenantRepository = app.tenantRepository
    private val expensesRepository: ExpenseRepository = app.expenseRepository
    private val ledgerRepository: LedgerRepository = app.ledgerRepository

    val properties = propertiesRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val floors = app.database.floorDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val units = app.database.unitDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tenants = app.database.tenantDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val expenses = app.database.expenseDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val charges = app.database.ledgerDao().observeAllCharges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val payments = app.database.ledgerDao().observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val balances: StateFlow<List<TenantBalance>> = ledgerRepository.observeBalances()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedPropertyId = MutableStateFlow<Long?>(null)
    val selectedPropertyId = _selectedPropertyId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    private val _lastSettlement = MutableStateFlow<CheckoutSettlement?>(null)
    val lastSettlement = _lastSettlement.asStateFlow()

    fun selectProperty(id: Long?) {
        _selectedPropertyId.value = id
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearSettlement() {
        _lastSettlement.value = null
    }

    fun saveProperty(
        id: Long?,
        name: String,
        address: String,
        type: PropertyType,
        dueDay: Int,
    ) = launchAction {
        val existing = id?.let { selectedId -> properties.value.firstOrNull { it.id == selectedId } }
        val property = PropertyEntity(
            id = id ?: 0,
            name = name.trim(),
            address = address.trim(),
            propertyType = type,
            defaultRentDueDay = dueDay,
            createdAt = existing?.createdAt ?: Instant.now(),
        )
        if (id == null) propertiesRepository.add(property) else propertiesRepository.update(property)
        _message.value = "Property saved"
    }

    fun saveFloor(id: Long?, propertyId: Long, name: String, order: Int) = launchAction {
        val floor = FloorEntity(id = id ?: 0, propertyId = propertyId, floorName = name.trim(), floorOrder = order)
        if (id == null) floorsRepository.add(floor) else floorsRepository.update(floor)
        _message.value = "Floor saved"
    }

    fun saveUnit(
        id: Long?,
        floorId: Long,
        propertyId: Long,
        name: String,
        capacity: Int,
    ) = launchAction {
        val existing = id?.let { selectedId -> units.value.firstOrNull { it.id == selectedId } }
        val unit = UnitEntity(
            id = id ?: 0,
            floorId = floorId,
            propertyId = propertyId,
            unitName = name.trim(),
            capacity = capacity,
            status = existing?.status ?: UnitStatus.VACANT,
        )
        if (id == null) unitsRepository.add(unit) else unitsRepository.update(unit)
        _message.value = "Unit saved"
    }

    fun addTenant(
        unitId: Long,
        propertyId: Long,
        name: String,
        phone: String,
        alternatePhone: String?,
        moveInDate: LocalDate,
        monthlyRent: Long,
        securityDeposit: Long,
        rentCycleDay: Int,
        notes: String?,
    ) = launchAction {
        require(name.isNotBlank()) { "Tenant name is required" }
        require(phone.isNotBlank()) { "Phone number is required" }
        require(monthlyRent >= 0 && securityDeposit >= 0) { "Amounts cannot be negative" }
        require(rentCycleDay in 1..31) { "Rent due day must be between 1 and 31" }
        tenantsRepository.add(
            TenantEntity(
                unitId = unitId,
                propertyId = propertyId,
                name = name.trim(),
                phone = phone.trim(),
                alternatePhone = alternatePhone?.trim()?.ifBlank { null },
                moveInDate = moveInDate,
                monthlyRent = monthlyRent,
                securityDeposit = securityDeposit,
                rentCycleDay = rentCycleDay,
                notes = notes?.trim()?.ifBlank { null },
            ),
        )
        units.value.firstOrNull { it.id == unitId && it.status == UnitStatus.VACANT }?.let {
            unitsRepository.update(it.copy(status = UnitStatus.OCCUPIED_CLEAR))
        }
        _message.value = "Tenant added"
    }

    fun markUnderNotice(tenantId: Long, expectedExitDate: LocalDate) = launchAction {
        val tenant = app.database.tenantDao().getById(tenantId)
            ?: throw IllegalArgumentException("Tenant not found")
        tenantsRepository.update(
            tenant.copy(isUnderNotice = true, expectedExitDate = expectedExitDate),
        )
        val hasOverdueCharge = app.database.ledgerDao()
            .getOpenChargesForTenant(tenantId)
            .any { it.dueDate.isBefore(LocalDate.now()) }
        units.value.firstOrNull { it.id == tenant.unitId }?.let { unit ->
            val status = if (hasOverdueCharge) UnitStatus.OCCUPIED_OVERDUE else UnitStatus.UNDER_NOTICE
            unitsRepository.update(unit.copy(status = status))
        }
        _message.value = "Tenant marked under notice"
    }

    fun shiftTenant(tenantId: Long, unitId: Long, propertyId: Long) = launchAction {
        ledgerRepository.moveTenant(tenantId, unitId, propertyId)
        _message.value = "Tenant shifted"
    }

    fun checkout(tenantId: Long, date: LocalDate, damageCharge: Long) = launchAction {
        _lastSettlement.value = ledgerRepository.settleCheckout(tenantId, date, damageCharge)
        _message.value = "Checkout settled"
    }

    fun addCharge(
        tenant: TenantEntity,
        type: ChargeType,
        description: String,
        amountDue: Long,
        dueDate: LocalDate,
    ) = launchAction {
        ledgerRepository.addCharge(
            LedgerChargeEntity(
                tenantId = tenant.id,
                propertyId = tenant.propertyId,
                type = type,
                description = description.trim(),
                amountDue = amountDue,
                dueDate = dueDate,
                billingMonthYear = "${dueDate.year}-${dueDate.monthValue.toString().padStart(2, '0')}",
            ),
        )
        _message.value = "Charge added"
    }

    fun recordPayment(
        tenant: TenantEntity,
        amount: Long,
        date: LocalDate,
        mode: PaymentMode,
        referenceId: String?,
        notes: String?,
    ) = launchAction {
        ledgerRepository.recordPayment(
            PaymentTransactionEntity(
                tenantId = tenant.id,
                propertyId = tenant.propertyId,
                amount = amount,
                paymentDate = date,
                paymentMode = mode,
                referenceId = referenceId?.trim()?.ifBlank { null },
                notes = notes?.trim()?.ifBlank { null },
            ),
        )
        _message.value = "Payment recorded"
    }

    fun saveExpense(
        id: Long?,
        propertyId: Long,
        category: ExpenseCategory,
        amount: Long,
        date: LocalDate,
        notes: String?,
    ) = launchAction {
        require(amount > 0) { "Expense amount must be positive" }
        val expense = ExpenseEntity(
            id = id ?: 0,
            propertyId = propertyId,
            category = category,
            amount = amount,
            date = date,
            notes = notes?.trim()?.ifBlank { null },
        )
        if (id == null) expensesRepository.add(expense) else expensesRepository.update(expense)
        _message.value = "Expense saved"
    }

    private fun launchAction(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _message.value = error.message ?: "The operation could not be completed"
            }
        }
    }
}
