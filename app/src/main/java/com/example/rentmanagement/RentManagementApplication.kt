package com.example.rentmanagement

import android.app.Application
import com.example.rentmanagement.data.local.AppDatabase
import com.example.rentmanagement.data.repository.ExpenseRepository
import com.example.rentmanagement.data.repository.FloorRepository
import com.example.rentmanagement.data.repository.LedgerRepository
import com.example.rentmanagement.data.repository.PropertyRepository
import com.example.rentmanagement.data.repository.RoomExpenseRepository
import com.example.rentmanagement.data.repository.RoomFloorRepository
import com.example.rentmanagement.data.repository.RoomLedgerRepository
import com.example.rentmanagement.data.repository.RoomPropertyRepository
import com.example.rentmanagement.data.repository.RoomTenantRepository
import com.example.rentmanagement.data.repository.RoomUnitRepository
import com.example.rentmanagement.data.repository.TenantRepository
import com.example.rentmanagement.data.repository.UnitRepository
import com.example.rentmanagement.work.DailyRentWorkScheduler

class RentManagementApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    val propertyRepository: PropertyRepository by lazy {
        RoomPropertyRepository(database.propertyDao())
    }
    val floorRepository: FloorRepository by lazy {
        RoomFloorRepository(database.floorDao())
    }
    val unitRepository: UnitRepository by lazy {
        RoomUnitRepository(database.unitDao())
    }
    val tenantRepository: TenantRepository by lazy {
        RoomTenantRepository(database.tenantDao())
    }
    val expenseRepository: ExpenseRepository by lazy {
        RoomExpenseRepository(database.expenseDao())
    }
    val ledgerRepository: LedgerRepository by lazy {
        RoomLedgerRepository(database)
    }

    override fun onCreate() {
        super.onCreate()
        DailyRentWorkScheduler.enqueue(this)
    }
}
