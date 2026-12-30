package com.example.rentmanagement.data.repository

import androidx.room.withTransaction
import com.example.rentmanagement.data.local.AppDatabase
import com.example.rentmanagement.data.local.dao.LedgerDao
import com.example.rentmanagement.data.local.dao.TenantBalance
import com.example.rentmanagement.data.local.dao.TenantDao
import com.example.rentmanagement.data.local.dao.UnitDao
import com.example.rentmanagement.data.local.entity.ChargeStatus
import com.example.rentmanagement.data.local.entity.ChargeType
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.PaymentMode
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity
import com.example.rentmanagement.data.local.entity.UnitStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

data class TenantDueSummary(
    val tenantId: Long,
    val tenantName: String,
    val amountDue: Long,
    val earliestDueDate: LocalDate,
)

data class DailyRentRunResult(
    val generatedCharges: Int,
    val tenantsDue: List<TenantDueSummary>,
)

interface LedgerRepository {
    fun observeBalances(): Flow<List<TenantBalance>>
    fun observeBalancesByProperty(propertyId: Long): Flow<List<TenantBalance>>
    fun observeChargesByTenant(tenantId: Long): Flow<List<LedgerChargeEntity>>
    fun observePaymentsByTenant(tenantId: Long): Flow<List<PaymentTransactionEntity>>
    suspend fun addCharge(charge: LedgerChargeEntity): Long
    suspend fun recordPayment(payment: PaymentTransactionEntity): Long
    suspend fun applyAvailableCredits(tenantId: Long): Long
    suspend fun moveTenant(tenantId: Long, destinationUnitId: Long, destinationPropertyId: Long)
    suspend fun settleCheckout(
        tenantId: Long,
        checkoutDate: LocalDate,
        damageCharge: Long = 0,
    ): CheckoutSettlement
    suspend fun runDailyMaintenance(today: LocalDate): DailyRentRunResult
}

class RoomLedgerRepository(
    private val database: AppDatabase,
) : LedgerRepository {
    private val ledgerDao: LedgerDao = database.ledgerDao()
    private val tenantDao: TenantDao = database.tenantDao()
    private val unitDao: UnitDao = database.unitDao()

    override fun observeBalances() = ledgerDao.observeBalances()

    override fun observeBalancesByProperty(propertyId: Long) =
        ledgerDao.observeBalancesByProperty(propertyId)

    override fun observeChargesByTenant(tenantId: Long) =
        ledgerDao.observeChargesByTenant(tenantId)

    override fun observePaymentsByTenant(tenantId: Long) =
        ledgerDao.observePaymentsByTenant(tenantId)

    override suspend fun addCharge(charge: LedgerChargeEntity): Long {
        require(charge.amountDue > 0) { "Charge amount must be positive" }
        require(charge.amountPaid == 0L && charge.status == ChargeStatus.UNPAID) {
            "New charges must start unpaid"
        }
        return database.withTransaction {
            val tenant = tenantDao.getById(charge.tenantId)
                ?: throw IllegalArgumentException("Tenant ${charge.tenantId} does not exist")
            require(tenant.propertyId == charge.propertyId) {
                "New charges must use the tenant's current property"
            }
            val id = ledgerDao.insertCharge(charge)
            applyAvailableCreditsInside(charge.tenantId)
            updateUnitStatus(tenant.unitId, LocalDate.now())
            id
        }
    }

    override suspend fun recordPayment(payment: PaymentTransactionEntity): Long {
        require(payment.amount > 0) { "Payment amount must be positive" }
        return database.withTransaction {
            val tenant = tenantDao.getById(payment.tenantId)
                ?: throw IllegalArgumentException("Tenant ${payment.tenantId} does not exist")
            require(tenant.propertyId == payment.propertyId) {
                "New payments must use the tenant's current property"
            }
            val id = ledgerDao.insertPayment(payment)
            applyAvailableCreditsInside(payment.tenantId)
            updateUnitStatus(tenant.unitId, LocalDate.now())
            id
        }
    }

    override suspend fun applyAvailableCredits(tenantId: Long): Long =
        database.withTransaction { applyAvailableCreditsInside(tenantId) }

    override suspend fun moveTenant(
        tenantId: Long,
        destinationUnitId: Long,
        destinationPropertyId: Long,
    ) {
        database.withTransaction {
            val tenant = tenantDao.getById(tenantId)
                ?: throw IllegalArgumentException("Tenant $tenantId does not exist")
            require(tenant.isActive) { "Only active tenants can be moved" }
            val destination = unitDao.getById(destinationUnitId)
                ?: throw IllegalArgumentException("Unit $destinationUnitId does not exist")
            require(destination.propertyId == destinationPropertyId) {
                "Destination property does not own the selected unit"
            }
            if (tenant.unitId == destinationUnitId && tenant.propertyId == destinationPropertyId) {
                return@withTransaction
            }
            require(tenantDao.getActiveByUnit(destinationUnitId).size < destination.capacity) {
                "Destination unit has no remaining capacity"
            }

            val previousUnitId = tenant.unitId
            val today = LocalDate.now()
            tenantDao.update(
                tenant.copy(
                    unitId = destinationUnitId,
                    propertyId = destinationPropertyId,
                ),
            )
            updateUnitStatus(previousUnitId, today)
            updateUnitStatus(destinationUnitId, today)
        }
    }

    override suspend fun settleCheckout(
        tenantId: Long,
        checkoutDate: LocalDate,
        damageCharge: Long,
    ): CheckoutSettlement {
        require(damageCharge >= 0) { "Damage charge cannot be negative" }
        return database.withTransaction {
            val tenant = tenantDao.getById(tenantId)
                ?: throw IllegalArgumentException("Tenant $tenantId does not exist")
            require(tenant.isActive) { "Tenant $tenantId has already checked out" }

            val unpaidDues = ledgerDao.getOutstandingBalance(tenantId)
            val totalCredits = ledgerDao.getTotalCredits(tenantId)
            val totalAllocated = ledgerDao.getTotalAllocated(tenantId)
            val availableAdvance = Math.subtractExact(totalCredits, totalAllocated)
            check(availableAdvance >= 0) { "Allocated payments exceed recorded credits" }

            if (damageCharge > 0) {
                ledgerDao.insertCharge(
                    LedgerChargeEntity(
                        tenantId = tenantId,
                        propertyId = tenant.propertyId,
                        type = ChargeType.DAMAGE,
                        description = "Checkout damage settlement",
                        amountDue = damageCharge,
                        dueDate = checkoutDate,
                        billingMonthYear = YearMonth.from(checkoutDate).toString(),
                    ),
                )
            }

            val settlement = CheckoutSettlementCalculator.calculate(
                securityDeposit = tenant.securityDeposit,
                unpaidDues = unpaidDues,
                damageCharges = damageCharge,
                advanceCredit = availableAdvance,
            )
            if (availableAdvance > 0) {
                allocate(tenantId, availableAdvance)
            }
            if (settlement.depositApplied > 0) {
                ledgerDao.insertPayment(
                    PaymentTransactionEntity(
                        tenantId = tenantId,
                        propertyId = tenant.propertyId,
                        amount = settlement.depositApplied,
                        paymentDate = checkoutDate,
                        paymentMode = PaymentMode.CASH,
                        referenceId = "SECURITY-DEPOSIT-SETTLEMENT-$tenantId-$checkoutDate",
                        notes = "Security deposit applied to checkout balance",
                    ),
                )
                allocate(tenantId, settlement.depositApplied)
            }

            val actualBalance = ledgerDao.getOutstandingBalance(tenantId)
            check(actualBalance == settlement.remainingBalanceDue) {
                "Checkout balance differs from the calculated settlement"
            }
            tenantDao.update(tenant.copy(isActive = false, checkoutDate = checkoutDate))
            updateUnitStatus(tenant.unitId, checkoutDate)
            settlement
        }
    }

    override suspend fun runDailyMaintenance(today: LocalDate): DailyRentRunResult =
        database.withTransaction {
            val generated = generateRentCharges(today)
            unitDao.getAll().forEach { unit -> updateUnitStatus(unit.id, today) }
            DailyRentRunResult(generated, getTenantsDueBy(today))
        }

    private suspend fun generateRentCharges(today: LocalDate): Int {
        var generated = 0
        val billingMonth = YearMonth.from(today).toString()
        for (tenant in tenantDao.getAllActive()) {
            require(tenant.rentCycleDay in 1..31) {
                "Tenant ${tenant.id} has an invalid rent cycle day"
            }
            val rentDueDay = minOf(tenant.rentCycleDay, today.lengthOfMonth())
            if (rentDueDay != today.dayOfMonth) continue
            check(tenant.monthlyRent >= 0) { "Tenant ${tenant.id} has a negative monthly rent" }
            if (tenant.monthlyRent == 0L ||
                ledgerDao.hasMonthlyRentCharge(tenant.id, billingMonth)
            ) {
                continue
            }
            ledgerDao.insertCharge(
                LedgerChargeEntity(
                    tenantId = tenant.id,
                    propertyId = tenant.propertyId,
                    type = ChargeType.MONTHLY_RENT,
                    description = "Monthly rent $billingMonth",
                    amountDue = tenant.monthlyRent,
                    dueDate = today,
                    billingMonthYear = billingMonth,
                ),
            )
            applyAvailableCreditsInside(tenant.id)
            generated++
        }
        return generated
    }

    private suspend fun getTenantsDueBy(today: LocalDate): List<TenantDueSummary> {
        val tenants = tenantDao.getAllActive().associateBy(TenantEntity::id)
        return ledgerDao.getOpenChargesDueBy(today)
            .filter { it.tenantId in tenants }
            .groupBy(LedgerChargeEntity::tenantId)
            .map { (tenantId, charges) ->
                TenantDueSummary(
                    tenantId = tenantId,
                    tenantName = tenants.getValue(tenantId).name,
                    amountDue = charges.fold(0L) { total, charge ->
                        Math.addExact(total, charge.amountDue - charge.amountPaid)
                    },
                    earliestDueDate = charges.minOf(LedgerChargeEntity::dueDate),
                )
            }
            .sortedBy(TenantDueSummary::earliestDueDate)
    }

    private suspend fun applyAvailableCreditsInside(tenantId: Long): Long {
        val available = Math.subtractExact(
            ledgerDao.getTotalCredits(tenantId),
            ledgerDao.getTotalAllocated(tenantId),
        )
        check(available >= 0) { "Allocated payments exceed recorded credits for tenant $tenantId" }
        return allocate(tenantId, available).appliedAmount
    }

    private suspend fun allocate(tenantId: Long, amount: Long): PaymentAllocation {
        val result = FifoPaymentAllocator.allocate(
            charges = ledgerDao.getOpenChargesForTenant(tenantId),
            paymentAmount = amount,
        )
        result.updatedCharges.forEach { ledgerDao.updateCharge(it) }
        return result
    }

    private suspend fun updateUnitStatus(unitId: Long, today: LocalDate) {
        val unit: UnitEntity = unitDao.getById(unitId) ?: return
        val occupants = tenantDao.getActiveByUnit(unitId)
        val status = when {
            occupants.isEmpty() -> UnitStatus.VACANT
            occupants.any { tenant ->
                ledgerDao.getOpenChargesForTenant(tenant.id).any { it.dueDate.isBefore(today) }
            } -> UnitStatus.OCCUPIED_OVERDUE
            occupants.any(TenantEntity::isUnderNotice) -> UnitStatus.UNDER_NOTICE
            else -> UnitStatus.OCCUPIED_CLEAR
        }
        if (unit.status != status) {
            unitDao.update(unit.copy(status = status))
        }
    }
}
