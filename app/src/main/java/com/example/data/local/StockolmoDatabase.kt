package com.example.data.local

import android.content.Context
import android.os.Build
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.FlavorItem
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

@Database(
    entities = [OrderEntity::class, FlavorEntity::class],
    version = 3,
    exportSchema = false
)
abstract class StockolmoDatabase : RoomDatabase() {
    abstract fun orderDao(): OrderDao
    abstract fun flavorDao(): FlavorDao

    companion object {
        private const val DB_NAME = "stockolmo_pedidos.db"

        @Volatile
        private var INSTANCE: StockolmoDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `flavors` (
                        `id` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `tagline` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                seedDefaultFlavorsV2(db)

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `orders_new` (
                        `id` TEXT NOT NULL,
                        `clientName` TEXT NOT NULL,
                        `clientPhone` TEXT,
                        `flavorsJson` TEXT NOT NULL,
                        `totalUnits` INTEGER NOT NULL,
                        `unitPrice` INTEGER NOT NULL,
                        `totalPrice` INTEGER NOT NULL,
                        `isPaid` INTEGER NOT NULL,
                        `paymentMethod` TEXT,
                        `paymentDate` TEXT,
                        `isDelivered` INTEGER NOT NULL,
                        `deliveredAt` TEXT,
                        `notes` TEXT,
                        `createdAt` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `orders_new` (
                        id, clientName, clientPhone, flavorsJson, totalUnits, unitPrice, totalPrice,
                        isPaid, paymentMethod, paymentDate, isDelivered, deliveredAt, notes, createdAt
                    )
                    SELECT
                        id,
                        clientName,
                        clientPhone,
                        '{"cuatro_quesos":' || cuatroQuesos || ',"jamon_queso":' || jamonQueso || ',"capresse":' || capresse || ',"ricota_nuez":' || ricotaNuez || '}',
                        totalUnits,
                        unitPrice,
                        totalPrice,
                        isPaid,
                        paymentMethod,
                        paymentDate,
                        0,
                        NULL,
                        notes,
                        createdAt
                    FROM `orders`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `orders`")
                db.execSQL("ALTER TABLE `orders_new` RENAME TO `orders`")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `flavors` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private fun seedDefaultFlavorsV2(db: SupportSQLiteDatabase) {
            FlavorItem.defaultFlavors.forEach { flavor ->
                db.execSQL(
                    "INSERT OR IGNORE INTO `flavors` (`id`, `displayName`, `emoji`, `tagline`, `colorHex`, `isActive`, `sortOrder`) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    arrayOf<Any>(
                        flavor.id,
                        flavor.displayName,
                        flavor.emoji,
                        flavor.tagline,
                        flavor.colorHex,
                        if (flavor.isActive) 1 else 0,
                        flavor.sortOrder
                    )
                )
            }
        }

        private fun seedDefaultFlavorsV3(db: SupportSQLiteDatabase) {
            FlavorItem.defaultFlavors.forEach { flavor ->
                db.execSQL(
                    "INSERT OR IGNORE INTO `flavors` (`id`, `displayName`, `emoji`, `tagline`, `colorHex`, `isActive`, `sortOrder`, `isArchived`) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf<Any>(
                        flavor.id,
                        flavor.displayName,
                        flavor.emoji,
                        flavor.tagline,
                        flavor.colorHex,
                        if (flavor.isActive) 1 else 0,
                        flavor.sortOrder,
                        0
                    )
                )
            }
        }

        private fun isPlainTextSqlite(dbFile: File): Boolean {
            if (!dbFile.exists() || dbFile.length() < 16L) return false
            val header = ByteArray(16)
            val read = dbFile.inputStream().use { it.read(header) }
            if (read < 15) return false
            return String(header, 0, 15, Charsets.US_ASCII) == "SQLite format 3"
        }

        private fun migratePlainTextToEncryptedIfNeeded(
            context: Context,
            dbFile: File,
            passphrase: ByteArray
        ) {
            if (!isPlainTextSqlite(dbFile)) return
            val tempFile = File(context.noBackupFilesDir, "${DB_NAME}.enc.tmp")
            if (tempFile.exists()) tempFile.delete()
            val escapedTempPath = tempFile.absolutePath.replace("'", "''")
            val passphraseStr = String(passphrase, Charsets.US_ASCII)

            var plainDb: SQLiteDatabase? = null
            var encryptedDb: SQLiteDatabase? = null
            try {
                plainDb = SQLiteDatabase.openDatabase(
                    dbFile.absolutePath,
                    "",
                    null,
                    SQLiteDatabase.OPEN_READWRITE,
                    null
                )
                val schemaVersion = plainDb.version
                plainDb.rawExecSQL(
                    "ATTACH DATABASE '$escapedTempPath' AS encrypted KEY '$passphraseStr';"
                )
                plainDb.rawExecSQL("SELECT sqlcipher_export('encrypted');")
                plainDb.rawExecSQL("DETACH DATABASE encrypted;")
                plainDb.close()
                plainDb = null

                encryptedDb = SQLiteDatabase.openDatabase(
                    tempFile.absolutePath,
                    passphrase,
                    null,
                    SQLiteDatabase.OPEN_READWRITE,
                    null
                )
                encryptedDb.version = schemaVersion
                encryptedDb.close()
                encryptedDb = null

                File("${dbFile.absolutePath}-wal").delete()
                File("${dbFile.absolutePath}-shm").delete()
                if (!dbFile.delete()) {
                    error("No se pudo reemplazar la base de datos sin cifrar")
                }
                if (!tempFile.renameTo(dbFile)) {
                    tempFile.copyTo(dbFile, overwrite = true)
                    tempFile.delete()
                }
            } finally {
                runCatching { plainDb?.close() }
                runCatching { encryptedDb?.close() }
                if (tempFile.exists()) tempFile.delete()
            }
        }

        fun getInstance(context: Context): StockolmoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    val builder = Room.databaseBuilder(
                        appContext,
                        StockolmoDatabase::class.java,
                        DB_NAME
                    )
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                        .addCallback(object : Callback() {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                super.onCreate(db)
                                seedDefaultFlavorsV3(db)
                            }
                        })

                    val isRobolectric = "robolectric".equals(Build.FINGERPRINT, ignoreCase = true)
                    if (!isRobolectric) {
                        System.loadLibrary("sqlcipher")
                        val passphrase = DatabaseKeyManager.getOrCreatePassphrase(appContext)
                        val dbFile = appContext.getDatabasePath(DB_NAME)
                        dbFile.parentFile?.mkdirs()
                        migratePlainTextToEncryptedIfNeeded(appContext, dbFile, passphrase)
                        builder.openHelperFactory(SupportOpenHelperFactory(passphrase))
                    }

                    builder.build().also { INSTANCE = it }
                }
            }
        }
    }
}
