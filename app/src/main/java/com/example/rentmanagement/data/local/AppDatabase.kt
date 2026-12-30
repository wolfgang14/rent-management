package com.example.rentmanagement.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.rentmanagement.data.local.dao.ExpenseDao
import com.example.rentmanagement.data.local.dao.FloorDao
import com.example.rentmanagement.data.local.dao.LedgerDao
import com.example.rentmanagement.data.local.dao.PropertyDao
import com.example.rentmanagement.data.local.dao.TenantDao
import com.example.rentmanagement.data.local.dao.UnitDao
import com.example.rentmanagement.data.local.entity.ExpenseEntity
import com.example.rentmanagement.data.local.entity.FloorEntity
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import com.example.rentmanagement.data.local.entity.PaymentTransactionEntity
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.local.entity.TenantEntity
import com.example.rentmanagement.data.local.entity.UnitEntity

@Database(
    entities = [
        PropertyEntity::class,
        FloorEntity::class,
        UnitEntity::class,
        TenantEntity::class,
        ExpenseEntity::class,
        LedgerChargeEntity::class,
        PaymentTransactionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun propertyDao(): PropertyDao
    abstract fun floorDao(): FloorDao
    abstract fun unitDao(): UnitDao
    abstract fun tenantDao(): TenantDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun ledgerDao(): LedgerDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rent-management.db",
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ledger_charges (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        tenantId INTEGER NOT NULL,
                        propertyId INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        description TEXT NOT NULL,
                        amountDue INTEGER NOT NULL,
                        amountPaid INTEGER NOT NULL,
                        dueDate INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        billingMonthYear TEXT NOT NULL,
                        FOREIGN KEY(tenantId) REFERENCES tenants(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(propertyId) REFERENCES properties(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payment_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        tenantId INTEGER NOT NULL,
                        propertyId INTEGER NOT NULL,
                        amount INTEGER NOT NULL,
                        paymentDate INTEGER NOT NULL,
                        paymentMode TEXT NOT NULL,
                        referenceId TEXT,
                        notes TEXT,
                        FOREIGN KEY(tenantId) REFERENCES tenants(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(propertyId) REFERENCES properties(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_ledger_charges_tenantId ON ledger_charges(tenantId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_ledger_charges_propertyId ON ledger_charges(propertyId)")
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_ledger_charges_tenantId_dueDate_id ON ledger_charges(tenantId, dueDate, id)",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_ledger_charges_tenantId_billingMonthYear_type ON ledger_charges(tenantId, billingMonthYear, type)",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_payment_transactions_tenantId ON payment_transactions(tenantId)",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_payment_transactions_propertyId ON payment_transactions(propertyId)",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_payment_transactions_tenantId_paymentDate_id ON payment_transactions(tenantId, paymentDate, id)",
                )
            }
        }
    }
}
