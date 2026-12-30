# Rent Management

An offline-first Android rent-management app built with Kotlin, Jetpack Compose
Material 3, MVVM, and Room/SQLite. The project has no cloud backend or network
permission; all data is stored locally on the device.

## Project layout

- `data/local/entity`: Room entities and domain enums
- `data/local/dao`: reactive `Flow` queries and database mutations
- `data/local`: Room database and type converters
- `data/repository`: repository interfaces and Room-backed implementations
- `ui`: ViewModel layer

The initial schema contains properties, floors, units, tenants, and expenses.
Foreign keys cascade deletion through their owning property/floor/unit and
prevent a unit or tenant from being attached across properties. Dates are
stored as epoch days; `createdAt` is stored as epoch milliseconds. Monetary
fields are `Long` values in the currency's minor unit (for example, paise or
cents) to avoid floating-point rounding.

Ledger debits and payment credits are stored separately. Payments are applied
to the oldest open charge first; excess remains as tenant credit and is
automatically applied when later charges are created. Tenant moves retain
ledger rows under the same tenant ID. Checkout settlement applies advance
credits and the security deposit to outstanding dues and reports any refund
and remaining balance. A database migration adds the ledger tables without
discarding existing data.

WorkManager runs an initial maintenance pass and then a daily periodic job.
It bills monthly rent once per tenant and billing month, reapplies advances,
updates unit occupancy/overdue status, and posts a local notification for due
or overdue tenants when notification permission is enabled.

The Material 3 interface has Dashboard, Properties, Dues & Ledger, and More
tabs. It includes a contacts picker for tenant entry, Android share intents
for reminders and PDF receipts/reports, CSV export, and user-selected JSON or
SQLite backup/restore through the Storage Access Framework. Currency is
formatted as Indian rupees and dates as `dd MMM yyyy`.

## Build

Open this directory in Android Studio with Android SDK 35 installed, or use
Gradle with JDK 17 to build the `app` module.

The project is distributed under the MIT License.
