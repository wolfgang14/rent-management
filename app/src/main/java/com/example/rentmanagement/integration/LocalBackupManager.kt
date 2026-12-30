package com.example.rentmanagement.integration

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.room.withTransaction
import com.example.rentmanagement.data.local.AppDatabase
import com.example.rentmanagement.data.local.entity.ChargeStatus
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
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object LocalBackupManager {
    suspend fun writeJson(context: Context, destination: Uri) = withContext(Dispatchers.IO) {
        val snapshot = readSnapshot(AppDatabase.getInstance(context))
        val json = snapshot.toJson().toString(2)
        val stream = context.contentResolver.openOutputStream(destination, "w")
            ?: throw IllegalStateException("Could not open the selected backup destination")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
    }

    suspend fun restoreJson(context: Context, source: Uri) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(source)
            ?: throw IllegalStateException("Could not open the selected backup file")
        val snapshot = stream.bufferedReader(Charsets.UTF_8).use { reader ->
            JSONObject(reader.readText()).toSnapshot()
        }
        replaceData(AppDatabase.getInstance(context), snapshot)
    }

    suspend fun writeSqlite(context: Context, destination: Uri) = withContext(Dispatchers.IO) {
        val database = AppDatabase.getInstance(context)
        val temporaryCopy = File(context.cacheDir, "rent-db-${UUID.randomUUID()}.db")
        try {
            val escapedPath = temporaryCopy.absolutePath.replace("'", "''")
            database.openHelper.writableDatabase.execSQL("VACUUM INTO '$escapedPath'")
            val output = context.contentResolver.openOutputStream(destination, "w")
                ?: throw IllegalStateException("Could not open the selected backup destination")
            output.use { file -> temporaryCopy.inputStream().use { it.copyTo(file) } }
        } finally {
            temporaryCopy.delete()
        }
    }

    suspend fun restoreSqlite(context: Context, source: Uri) = withContext(Dispatchers.IO) {
        val stagedName = "rent-restore-${UUID.randomUUID()}.db"
        val stagedFile = context.getDatabasePath(stagedName)
        stagedFile.parentFile?.let { parent ->
            check(parent.exists() || parent.mkdirs()) { "Could not create the restore staging directory" }
        }
        try {
            val input = context.contentResolver.openInputStream(source)
                ?: throw IllegalStateException("Could not open the selected SQLite backup")
            input.use { stream ->
                stagedFile.outputStream().use { output -> stream.copyTo(output) }
            }

            val stagedDatabase = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                stagedName,
            ).build()
            val snapshot = try {
                readSnapshot(stagedDatabase)
            } finally {
                stagedDatabase.close()
            }
            replaceData(AppDatabase.getInstance(context), snapshot)
        } finally {
            stagedFile.delete()
            File("${stagedFile.path}-wal").delete()
            File("${stagedFile.path}-shm").delete()
        }
    }

    private suspend fun readSnapshot(database: AppDatabase) = BackupSnapshot(
        properties = database.propertyDao().observeAll().first(),
        floors = database.floorDao().observeAll().first(),
        units = database.unitDao().observeAll().first(),
        tenants = database.tenantDao().observeAll().first(),
        expenses = database.expenseDao().observeAll().first(),
        charges = database.ledgerDao().observeAllCharges().first(),
        payments = database.ledgerDao().observeAllPayments().first(),
    )

    private suspend fun replaceData(database: AppDatabase, snapshot: BackupSnapshot) {
        database.withTransaction {
            database.ledgerDao().deleteAllCharges()
            database.ledgerDao().deleteAllPayments()
            database.expenseDao().deleteAll()
            database.tenantDao().deleteAll()
            database.unitDao().deleteAll()
            database.floorDao().deleteAll()
            database.propertyDao().deleteAll()

            database.propertyDao().insertAll(snapshot.properties)
            database.floorDao().insertAll(snapshot.floors)
            database.unitDao().insertAll(snapshot.units)
            database.tenantDao().insertAll(snapshot.tenants)
            database.expenseDao().insertAll(snapshot.expenses)
            database.ledgerDao().insertCharges(snapshot.charges)
            database.ledgerDao().insertPayments(snapshot.payments)
        }
    }
}

private data class BackupSnapshot(
    val properties: List<PropertyEntity>,
    val floors: List<FloorEntity>,
    val units: List<UnitEntity>,
    val tenants: List<TenantEntity>,
    val expenses: List<ExpenseEntity>,
    val charges: List<LedgerChargeEntity>,
    val payments: List<PaymentTransactionEntity>,
) {
    fun toJson() = JSONObject()
        .put("formatVersion", 1)
        .put("properties", JSONArray().also { array -> properties.forEach { array.put(it.toJson()) } })
        .put("floors", JSONArray().also { array -> floors.forEach { array.put(it.toJson()) } })
        .put("units", JSONArray().also { array -> units.forEach { array.put(it.toJson()) } })
        .put("tenants", JSONArray().also { array -> tenants.forEach { array.put(it.toJson()) } })
        .put("expenses", JSONArray().also { array -> expenses.forEach { array.put(it.toJson()) } })
        .put("charges", JSONArray().also { array -> charges.forEach { array.put(it.toJson()) } })
        .put("payments", JSONArray().also { array -> payments.forEach { array.put(it.toJson()) } })
}

private fun JSONObject.toSnapshot(): BackupSnapshot {
    require(getInt("formatVersion") == 1) { "Unsupported backup format version" }
    return BackupSnapshot(
        properties = getJSONArray("properties").mapObjects { it.toProperty() },
        floors = getJSONArray("floors").mapObjects { it.toFloor() },
        units = getJSONArray("units").mapObjects { it.toUnit() },
        tenants = getJSONArray("tenants").mapObjects { it.toTenant() },
        expenses = getJSONArray("expenses").mapObjects { it.toExpense() },
        charges = getJSONArray("charges").mapObjects { it.toCharge() },
        payments = getJSONArray("payments").mapObjects { it.toPayment() },
    )
}

private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
    List(length()) { index -> transform(getJSONObject(index)) }

private fun PropertyEntity.toJson() = JSONObject()
    .put("id", id).put("name", name).put("address", address)
    .put("propertyType", propertyType.name).put("defaultRentDueDay", defaultRentDueDay)
    .put("createdAt", createdAt.toString())

private fun JSONObject.toProperty() = PropertyEntity(
    id = getLong("id"),
    name = getString("name"),
    address = getString("address"),
    propertyType = PropertyType.valueOf(getString("propertyType")),
    defaultRentDueDay = getInt("defaultRentDueDay"),
    createdAt = Instant.parse(getString("createdAt")),
)

private fun FloorEntity.toJson() = JSONObject()
    .put("id", id).put("propertyId", propertyId).put("floorName", floorName).put("floorOrder", floorOrder)

private fun JSONObject.toFloor() = FloorEntity(
    id = getLong("id"),
    propertyId = getLong("propertyId"),
    floorName = getString("floorName"),
    floorOrder = getInt("floorOrder"),
)

private fun UnitEntity.toJson() = JSONObject()
    .put("id", id).put("floorId", floorId).put("propertyId", propertyId)
    .put("unitName", unitName).put("capacity", capacity).put("status", status.name)

private fun JSONObject.toUnit() = UnitEntity(
    id = getLong("id"),
    floorId = getLong("floorId"),
    propertyId = getLong("propertyId"),
    unitName = getString("unitName"),
    capacity = getInt("capacity"),
    status = UnitStatus.valueOf(getString("status")),
)

private fun TenantEntity.toJson() = JSONObject()
    .put("id", id).put("unitId", unitId).put("propertyId", propertyId).put("name", name)
    .put("phone", phone).putNullable("alternatePhone", alternatePhone)
    .put("moveInDate", moveInDate.toString()).put("monthlyRent", monthlyRent)
    .put("securityDeposit", securityDeposit).put("rentCycleDay", rentCycleDay)
    .putNullable("notes", notes).put("isUnderNotice", isUnderNotice)
    .putNullable("expectedExitDate", expectedExitDate?.toString()).put("isActive", isActive)
    .putNullable("checkoutDate", checkoutDate?.toString())

private fun JSONObject.toTenant() = TenantEntity(
    id = getLong("id"),
    unitId = getLong("unitId"),
    propertyId = getLong("propertyId"),
    name = getString("name"),
    phone = getString("phone"),
    alternatePhone = nullableString("alternatePhone"),
    moveInDate = LocalDate.parse(getString("moveInDate")),
    monthlyRent = getLong("monthlyRent"),
    securityDeposit = getLong("securityDeposit"),
    rentCycleDay = getInt("rentCycleDay"),
    notes = nullableString("notes"),
    isUnderNotice = getBoolean("isUnderNotice"),
    expectedExitDate = nullableString("expectedExitDate")?.let(LocalDate::parse),
    isActive = getBoolean("isActive"),
    checkoutDate = nullableString("checkoutDate")?.let(LocalDate::parse),
)

private fun ExpenseEntity.toJson() = JSONObject()
    .put("id", id).put("propertyId", propertyId).put("category", category.name)
    .put("amount", amount).put("date", date.toString()).putNullable("notes", notes)

private fun JSONObject.toExpense() = ExpenseEntity(
    id = getLong("id"),
    propertyId = getLong("propertyId"),
    category = ExpenseCategory.valueOf(getString("category")),
    amount = getLong("amount"),
    date = LocalDate.parse(getString("date")),
    notes = nullableString("notes"),
)

private fun LedgerChargeEntity.toJson() = JSONObject()
    .put("id", id).put("tenantId", tenantId).put("propertyId", propertyId)
    .put("type", type.name).put("description", description).put("amountDue", amountDue)
    .put("amountPaid", amountPaid).put("dueDate", dueDate.toString())
    .put("status", status.name).put("billingMonthYear", billingMonthYear)

private fun JSONObject.toCharge() = LedgerChargeEntity(
    id = getLong("id"),
    tenantId = getLong("tenantId"),
    propertyId = getLong("propertyId"),
    type = ChargeType.valueOf(getString("type")),
    description = getString("description"),
    amountDue = getLong("amountDue"),
    amountPaid = getLong("amountPaid"),
    dueDate = LocalDate.parse(getString("dueDate")),
    status = ChargeStatus.valueOf(getString("status")),
    billingMonthYear = getString("billingMonthYear"),
)

private fun PaymentTransactionEntity.toJson() = JSONObject()
    .put("id", id).put("tenantId", tenantId).put("propertyId", propertyId)
    .put("amount", amount).put("paymentDate", paymentDate.toString())
    .put("paymentMode", paymentMode.name).putNullable("referenceId", referenceId).putNullable("notes", notes)

private fun JSONObject.toPayment() = PaymentTransactionEntity(
    id = getLong("id"),
    tenantId = getLong("tenantId"),
    propertyId = getLong("propertyId"),
    amount = getLong("amount"),
    paymentDate = LocalDate.parse(getString("paymentDate")),
    paymentMode = PaymentMode.valueOf(getString("paymentMode")),
    referenceId = nullableString("referenceId"),
    notes = nullableString("notes"),
)

private fun JSONObject.putNullable(key: String, value: String?) = put(key, value ?: JSONObject.NULL)

private fun JSONObject.nullableString(key: String): String? =
    if (isNull(key)) null else getString(key)
