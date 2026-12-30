package com.example.rentmanagement.data.repository

import com.example.rentmanagement.data.local.dao.ExpenseDao
import com.example.rentmanagement.data.local.dao.FloorDao
import com.example.rentmanagement.data.local.dao.PropertyDao
import com.example.rentmanagement.data.local.dao.TenantDao
import com.example.rentmanagement.data.local.dao.UnitDao
import com.example.rentmanagement.data.local.entity.ExpenseEntity
import com.example.rentmanagement.data.local.entity.FloorEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity
import kotlinx.coroutines.flow.Flow

interface PropertyRepository {
    fun observeAll(): Flow<List<PropertyEntity>>
    fun observeById(id: Long): Flow<PropertyEntity?>
    suspend fun add(property: PropertyEntity): Long
    suspend fun update(property: PropertyEntity)
    suspend fun delete(property: PropertyEntity)
}

class RoomPropertyRepository(private val dao: PropertyDao) : PropertyRepository {
    override fun observeAll() = dao.observeAll()
    override fun observeById(id: Long) = dao.observeById(id)
    override suspend fun add(property: PropertyEntity) = dao.insert(property)
    override suspend fun update(property: PropertyEntity) = dao.update(property)
    override suspend fun delete(property: PropertyEntity) = dao.delete(property)
}

interface FloorRepository {
    fun observeByProperty(propertyId: Long): Flow<List<FloorEntity>>
    fun observeById(id: Long): Flow<FloorEntity?>
    suspend fun add(floor: FloorEntity): Long
    suspend fun update(floor: FloorEntity)
    suspend fun delete(floor: FloorEntity)
}

class RoomFloorRepository(private val dao: FloorDao) : FloorRepository {
    override fun observeByProperty(propertyId: Long) = dao.observeByProperty(propertyId)
    override fun observeById(id: Long) = dao.observeById(id)
    override suspend fun add(floor: FloorEntity) = dao.insert(floor)
    override suspend fun update(floor: FloorEntity) = dao.update(floor)
    override suspend fun delete(floor: FloorEntity) = dao.delete(floor)
}

interface UnitRepository {
    fun observeByFloor(floorId: Long): Flow<List<UnitEntity>>
    fun observeByProperty(propertyId: Long): Flow<List<UnitEntity>>
    fun observeById(id: Long): Flow<UnitEntity?>
    suspend fun add(unit: UnitEntity): Long
    suspend fun update(unit: UnitEntity)
    suspend fun delete(unit: UnitEntity)
}

class RoomUnitRepository(private val dao: UnitDao) : UnitRepository {
    override fun observeByFloor(floorId: Long) = dao.observeByFloor(floorId)
    override fun observeByProperty(propertyId: Long) = dao.observeByProperty(propertyId)
    override fun observeById(id: Long) = dao.observeById(id)
    override suspend fun add(unit: UnitEntity) = dao.insert(unit)
    override suspend fun update(unit: UnitEntity) = dao.update(unit)
    override suspend fun delete(unit: UnitEntity) = dao.delete(unit)
}

interface TenantRepository {
    fun observeByUnit(unitId: Long): Flow<List<TenantEntity>>
    fun observeByProperty(propertyId: Long): Flow<List<TenantEntity>>
    fun observeActiveByProperty(propertyId: Long): Flow<List<TenantEntity>>
    fun observeById(id: Long): Flow<TenantEntity?>
    suspend fun add(tenant: TenantEntity): Long
    suspend fun update(tenant: TenantEntity)
    suspend fun delete(tenant: TenantEntity)
}

class RoomTenantRepository(private val dao: TenantDao) : TenantRepository {
    override fun observeByUnit(unitId: Long) = dao.observeByUnit(unitId)
    override fun observeByProperty(propertyId: Long) = dao.observeByProperty(propertyId)
    override fun observeActiveByProperty(propertyId: Long) = dao.observeActiveByProperty(propertyId)
    override fun observeById(id: Long) = dao.observeById(id)
    override suspend fun add(tenant: TenantEntity) = dao.insert(tenant)
    override suspend fun update(tenant: TenantEntity) = dao.update(tenant)
    override suspend fun delete(tenant: TenantEntity) = dao.delete(tenant)
}

interface ExpenseRepository {
    fun observeByProperty(propertyId: Long): Flow<List<ExpenseEntity>>
    fun observeById(id: Long): Flow<ExpenseEntity?>
    suspend fun add(expense: ExpenseEntity): Long
    suspend fun update(expense: ExpenseEntity)
    suspend fun delete(expense: ExpenseEntity)
}

class RoomExpenseRepository(private val dao: ExpenseDao) : ExpenseRepository {
    override fun observeByProperty(propertyId: Long) = dao.observeByProperty(propertyId)
    override fun observeById(id: Long) = dao.observeById(id)
    override suspend fun add(expense: ExpenseEntity) = dao.insert(expense)
    override suspend fun update(expense: ExpenseEntity) = dao.update(expense)
    override suspend fun delete(expense: ExpenseEntity) = dao.delete(expense)
}
