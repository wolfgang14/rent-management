package com.example.rentmanagement.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

enum class PropertyType {
    PG,
    HOSTEL,
    FLATS,
    COMMERCIAL,
}

enum class UnitStatus {
    VACANT,
    OCCUPIED_CLEAR,
    OCCUPIED_OVERDUE,
    UNDER_NOTICE,
}

enum class ExpenseCategory {
    ELECTRICITY,
    REPAIRS,
    PLUMBING,
    CLEANING,
    WIFI,
    STAFF_SALARY,
    OTHER,
}

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String,
    val propertyType: PropertyType,
    val defaultRentDueDay: Int,
    val createdAt: Instant = Instant.now(),
)

@Entity(
    tableName = "floors",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("propertyId"),
        Index(value = ["id", "propertyId"], unique = true),
    ],
)
data class FloorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val propertyId: Long,
    val floorName: String,
    val floorOrder: Int,
)

@Entity(
    tableName = "units",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FloorEntity::class,
            parentColumns = ["id", "propertyId"],
            childColumns = ["floorId", "propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("propertyId"),
        Index("floorId"),
        Index(value = ["id", "propertyId"], unique = true),
    ],
)
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val floorId: Long,
    val propertyId: Long,
    val unitName: String,
    val capacity: Int,
    val status: UnitStatus = UnitStatus.VACANT,
)

@Entity(
    tableName = "tenants",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id", "propertyId"],
            childColumns = ["unitId", "propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("propertyId"),
        Index("unitId"),
    ],
)
data class TenantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val propertyId: Long,
    val name: String,
    val phone: String,
    val alternatePhone: String? = null,
    val moveInDate: LocalDate,
    val monthlyRent: Long,
    val securityDeposit: Long,
    val rentCycleDay: Int,
    val notes: String? = null,
    val isUnderNotice: Boolean = false,
    val expectedExitDate: LocalDate? = null,
    val isActive: Boolean = true,
    val checkoutDate: LocalDate? = null,
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("propertyId"), Index(value = ["propertyId", "date"])],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val propertyId: Long,
    val category: ExpenseCategory,
    val amount: Long,
    val date: LocalDate,
    val notes: String? = null,
)
