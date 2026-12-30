package com.example.rentmanagement.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class ChargeType {
    MONTHLY_RENT,
    ELECTRICITY,
    WATER,
    MAINTENANCE,
    LATE_FEE,
    DAMAGE,
}

enum class ChargeStatus {
    UNPAID,
    PARTIALLY_PAID,
    PAID,
}

enum class PaymentMode {
    CASH,
    UPI,
    BANK_TRANSFER,
    CHEQUE,
}

@Entity(
    tableName = "ledger_charges",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("tenantId"),
        Index("propertyId"),
        Index(value = ["tenantId", "dueDate", "id"]),
        Index(value = ["tenantId", "billingMonthYear", "type"]),
    ],
)
data class LedgerChargeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val propertyId: Long,
    val type: ChargeType,
    val description: String,
    val amountDue: Long,
    val amountPaid: Long = 0,
    val dueDate: LocalDate,
    val status: ChargeStatus = ChargeStatus.UNPAID,
    val billingMonthYear: String,
)

@Entity(
    tableName = "payment_transactions",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("tenantId"),
        Index("propertyId"),
        Index(value = ["tenantId", "paymentDate", "id"]),
    ],
)
data class PaymentTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val propertyId: Long,
    val amount: Long,
    val paymentDate: LocalDate,
    val paymentMode: PaymentMode,
    val referenceId: String? = null,
    val notes: String? = null,
)
