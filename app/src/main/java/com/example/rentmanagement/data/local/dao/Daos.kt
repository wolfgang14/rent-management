package com.example.rentmanagement.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.rentmanagement.data.local.entity.ExpenseEntity
import com.example.rentmanagement.data.local.entity.FloorEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PropertyDao {
    @Query("SELECT * FROM properties ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties WHERE id = :id")
    fun observeById(id: Long): Flow<PropertyEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(property: PropertyEntity): Long

    @Update
    suspend fun update(property: PropertyEntity)

    @Delete
    suspend fun delete(property: PropertyEntity)

    @Query("DELETE FROM properties")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(properties: List<PropertyEntity>)
}

@Dao
interface FloorDao {
    @Query("SELECT * FROM floors ORDER BY propertyId, floorOrder, id")
    fun observeAll(): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors WHERE propertyId = :propertyId ORDER BY floorOrder, id")
    fun observeByProperty(propertyId: Long): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors WHERE id = :id")
    fun observeById(id: Long): Flow<FloorEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(floor: FloorEntity): Long

    @Update
    suspend fun update(floor: FloorEntity)

    @Delete
    suspend fun delete(floor: FloorEntity)

    @Query("DELETE FROM floors")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(floors: List<FloorEntity>)
}

@Dao
interface UnitDao {
    @Query("SELECT * FROM units ORDER BY propertyId, unitName COLLATE NOCASE")
    fun observeAll(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE floorId = :floorId ORDER BY unitName COLLATE NOCASE")
    fun observeByFloor(floorId: Long): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE propertyId = :propertyId ORDER BY unitName COLLATE NOCASE")
    fun observeByProperty(propertyId: Long): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE id = :id")
    fun observeById(id: Long): Flow<UnitEntity?>

    @Query("SELECT * FROM units WHERE id = :id")
    suspend fun getById(id: Long): UnitEntity?

    @Query("SELECT * FROM units")
    suspend fun getAll(): List<UnitEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(unit: UnitEntity): Long

    @Update
    suspend fun update(unit: UnitEntity)

    @Delete
    suspend fun delete(unit: UnitEntity)

    @Query("DELETE FROM units")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(units: List<UnitEntity>)
}

@Dao
interface TenantDao {
    @Query("SELECT * FROM tenants ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE unitId = :unitId ORDER BY isActive DESC, name COLLATE NOCASE")
    fun observeByUnit(unitId: Long): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE propertyId = :propertyId ORDER BY isActive DESC, name COLLATE NOCASE")
    fun observeByProperty(propertyId: Long): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE propertyId = :propertyId AND isActive = 1 ORDER BY name COLLATE NOCASE")
    fun observeActiveByProperty(propertyId: Long): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE id = :id")
    fun observeById(id: Long): Flow<TenantEntity?>

    @Query("SELECT * FROM tenants WHERE id = :id")
    suspend fun getById(id: Long): TenantEntity?

    @Query("SELECT * FROM tenants WHERE isActive = 1")
    suspend fun getAllActive(): List<TenantEntity>

    @Query("SELECT * FROM tenants WHERE unitId = :unitId AND isActive = 1")
    suspend fun getActiveByUnit(unitId: Long): List<TenantEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tenant: TenantEntity): Long

    @Update
    suspend fun update(tenant: TenantEntity)

    @Delete
    suspend fun delete(tenant: TenantEntity)

    @Query("DELETE FROM tenants")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(tenants: List<TenantEntity>)
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_charges ORDER BY dueDate DESC, id DESC")
    fun observeAllCharges(): Flow<List<LedgerChargeEntity>>

    @Query("SELECT * FROM payment_transactions ORDER BY paymentDate DESC, id DESC")
    fun observeAllPayments(): Flow<List<PaymentTransactionEntity>>

    @Query(
        """
        SELECT t.id AS tenantId, t.name AS tenantName, t.propertyId AS propertyId,
            COALESCE((SELECT SUM(c.amountDue) FROM ledger_charges c WHERE c.tenantId = t.id), 0) AS totalDebits,
            COALESCE((SELECT SUM(p.amount) FROM payment_transactions p WHERE p.tenantId = t.id), 0) AS totalCredits,
            COALESCE((SELECT SUM(c.amountDue) FROM ledger_charges c WHERE c.tenantId = t.id), 0) -
            COALESCE((SELECT SUM(p.amount) FROM payment_transactions p WHERE p.tenantId = t.id), 0) AS netBalanceDue
        FROM tenants t
        ORDER BY t.name COLLATE NOCASE
        """,
    )
    fun observeBalances(): Flow<List<TenantBalance>>

    @Query(
        """
        SELECT t.id AS tenantId, t.name AS tenantName, t.propertyId AS propertyId,
            COALESCE((SELECT SUM(c.amountDue) FROM ledger_charges c WHERE c.tenantId = t.id), 0) AS totalDebits,
            COALESCE((SELECT SUM(p.amount) FROM payment_transactions p WHERE p.tenantId = t.id), 0) AS totalCredits,
            COALESCE((SELECT SUM(c.amountDue) FROM ledger_charges c WHERE c.tenantId = t.id), 0) -
            COALESCE((SELECT SUM(p.amount) FROM payment_transactions p WHERE p.tenantId = t.id), 0) AS netBalanceDue
        FROM tenants t
        WHERE t.propertyId = :propertyId
        ORDER BY t.name COLLATE NOCASE
        """,
    )
    fun observeBalancesByProperty(propertyId: Long): Flow<List<TenantBalance>>

    @Query("SELECT * FROM ledger_charges WHERE propertyId = :propertyId ORDER BY dueDate DESC, id DESC")
    fun observeChargesByProperty(propertyId: Long): Flow<List<LedgerChargeEntity>>

    @Query("SELECT * FROM payment_transactions WHERE propertyId = :propertyId ORDER BY paymentDate DESC, id DESC")
    fun observePaymentsByProperty(propertyId: Long): Flow<List<PaymentTransactionEntity>>


    @Query(
        """
        SELECT * FROM ledger_charges
        WHERE tenantId = :tenantId AND amountDue > amountPaid
            AND status IN ('UNPAID', 'PARTIALLY_PAID')
        ORDER BY dueDate ASC, id ASC
        """,
    )
    suspend fun getOpenChargesForTenant(tenantId: Long): List<LedgerChargeEntity>

    @Query(
        """
        SELECT * FROM ledger_charges
        WHERE amountDue > amountPaid AND status IN ('UNPAID', 'PARTIALLY_PAID')
            AND dueDate <= :date
        ORDER BY dueDate ASC, id ASC
        """,
    )
    suspend fun getOpenChargesDueBy(date: java.time.LocalDate): List<LedgerChargeEntity>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM ledger_charges
            WHERE tenantId = :tenantId AND type = 'MONTHLY_RENT'
                AND billingMonthYear = :billingMonthYear
        )
        """,
    )
    suspend fun hasMonthlyRentCharge(tenantId: Long, billingMonthYear: String): Boolean

    @Query("SELECT COALESCE(SUM(amount), 0) FROM payment_transactions WHERE tenantId = :tenantId")
    suspend fun getTotalCredits(tenantId: Long): Long

    @Query("SELECT COALESCE(SUM(amountPaid), 0) FROM ledger_charges WHERE tenantId = :tenantId")
    suspend fun getTotalAllocated(tenantId: Long): Long

    @Query(
        """
        SELECT COALESCE(SUM(amountDue - amountPaid), 0) FROM ledger_charges
        WHERE tenantId = :tenantId AND amountDue > amountPaid
        """,
    )
    suspend fun getOutstandingBalance(tenantId: Long): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCharge(charge: LedgerChargeEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCharges(charges: List<LedgerChargeEntity>)

    @Update
    suspend fun updateCharge(charge: LedgerChargeEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayments(payments: List<PaymentTransactionEntity>)

    @Query("DELETE FROM ledger_charges")
    suspend fun deleteAllCharges()

    @Query("DELETE FROM payment_transactions")
    suspend fun deleteAllPayments()

    @Query("SELECT * FROM payment_transactions WHERE tenantId = :tenantId ORDER BY paymentDate DESC, id DESC")
    fun observePaymentsByTenant(tenantId: Long): Flow<List<PaymentTransactionEntity>>

    @Query("SELECT * FROM ledger_charges WHERE tenantId = :tenantId ORDER BY dueDate DESC, id DESC")
    fun observeChargesByTenant(tenantId: Long): Flow<List<LedgerChargeEntity>>
}

data class TenantBalance(
    val tenantId: Long,
    val tenantName: String,
    val propertyId: Long,
    val totalDebits: Long,
    val totalCredits: Long,
    val netBalanceDue: Long,
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE propertyId = :propertyId ORDER BY date DESC, id DESC")
    fun observeByProperty(propertyId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    fun observeById(id: Long): Flow<ExpenseEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
