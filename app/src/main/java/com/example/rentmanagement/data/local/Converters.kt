package com.example.rentmanagement.data.local

import androidx.room.TypeConverter
import com.example.rentmanagement.data.local.entity.ChargeStatus
import com.example.rentmanagement.data.local.entity.ChargeType
import com.example.rentmanagement.data.local.entity.ExpenseCategory
import com.example.rentmanagement.data.local.entity.PaymentMode
import com.example.rentmanagement.data.local.entity.PropertyType
import com.example.rentmanagement.data.local.entity.UnitStatus
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun propertyTypeToString(value: PropertyType): String = value.name

    @TypeConverter
    fun stringToPropertyType(value: String): PropertyType = PropertyType.valueOf(value)

    @TypeConverter
    fun unitStatusToString(value: UnitStatus): String = value.name

    @TypeConverter
    fun stringToUnitStatus(value: String): UnitStatus = UnitStatus.valueOf(value)

    @TypeConverter
    fun expenseCategoryToString(value: ExpenseCategory): String = value.name

    @TypeConverter
    fun stringToExpenseCategory(value: String): ExpenseCategory = ExpenseCategory.valueOf(value)

    @TypeConverter
    fun chargeTypeToString(value: ChargeType): String = value.name

    @TypeConverter
    fun stringToChargeType(value: String): ChargeType = ChargeType.valueOf(value)

    @TypeConverter
    fun chargeStatusToString(value: ChargeStatus): String = value.name

    @TypeConverter
    fun stringToChargeStatus(value: String): ChargeStatus = ChargeStatus.valueOf(value)

    @TypeConverter
    fun paymentModeToString(value: PaymentMode): String = value.name

    @TypeConverter
    fun stringToPaymentMode(value: String): PaymentMode = PaymentMode.valueOf(value)

    @TypeConverter
    fun localDateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun instantToEpochMilli(value: Instant): Long = value.toEpochMilli()

    @TypeConverter
    fun epochMilliToInstant(value: Long): Instant = Instant.ofEpochMilli(value)
}
