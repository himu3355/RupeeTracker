package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import org.json.JSONArray

data class BackupInfo(
    val file: File,
    val name: String,
    val dateString: String,
    val sizeString: String,
    val timestamp: Long,
    val isAuto: Boolean
)

data class BackupLog(
    val timestamp: Long,
    val operation: String, // "BACKUP_AUTO", "BACKUP_MANUAL", "RESTORE", "RETENTION_CLEAN", "VALIDATE_SUCCESS", "VALIDATE_FAILED"
    val status: String,    // "SUCCESS", "FAILED"
    val detail: String
) {
    fun toFormattedString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val dateStr = sdf.format(Date(timestamp))
        return "[$dateStr] $operation - $status: $detail"
    }
}

object BackupManager {
    private const val BACKUPS_DIR = "db_backups"
    private const val PREFS_RETENTION = "backup_retention_days"
    private const val PREFS_LOGS = "backup_operation_logs"
    private const val LOGS_LIMIT = 50

    // Get the configured backup retention days (default: 15)
    fun getRetentionDays(context: Context): Int {
        val prefs = context.getSharedPreferences("rupee_tracker_backup_prefs", Context.MODE_PRIVATE)
        return prefs.getInt(PREFS_RETENTION, 15)
    }

    // Set backup retention days
    fun setRetentionDays(context: Context, days: Int) {
        val prefs = context.getSharedPreferences("rupee_tracker_backup_prefs", Context.MODE_PRIVATE)
        prefs.edit().putInt(PREFS_RETENTION, days).apply()
        logOperation(context, "SET_RETENTION", "SUCCESS", "Retention days updated to $days days")
    }

    // Get log of backup/restore operations
    fun getLogs(context: Context): List<BackupLog> {
        val prefs = context.getSharedPreferences("rupee_tracker_backup_prefs", Context.MODE_PRIVATE)
        val logsJson = prefs.getString(PREFS_LOGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(logsJson)
            val list = mutableListOf<BackupLog>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    BackupLog(
                        timestamp = obj.getLong("timestamp"),
                        operation = obj.getString("operation"),
                        status = obj.getString("status"),
                        detail = obj.getString("detail")
                    )
                )
            }
            list.sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Append log of operation
    fun logOperation(context: Context, operation: String, status: String, detail: String) {
        val prefs = context.getSharedPreferences("rupee_tracker_backup_prefs", Context.MODE_PRIVATE)
        val currentLogs = getLogs(context).toMutableList()
        currentLogs.add(0, BackupLog(System.currentTimeMillis(), operation, status, detail))
        
        // Trim logs to limit
        val truncated = if (currentLogs.size > LOGS_LIMIT) currentLogs.take(LOGS_LIMIT) else currentLogs
        
        val arr = JSONArray()
        for (log in truncated) {
            val obj = org.json.JSONObject()
            obj.put("timestamp", log.timestamp)
            obj.put("operation", log.operation)
            obj.put("status", log.status)
            obj.put("detail", log.detail)
            arr.put(obj)
        }
        prefs.edit().putString(PREFS_LOGS, arr.toString()).apply()
    }

    // Check if automatic daily backup should run, and trigger if yes
    fun checkAndRunAutoBackup(context: Context) {
        val prefs = context.getSharedPreferences("rupee_tracker_backup_prefs", Context.MODE_PRIVATE)
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val lastAutoBackupDate = prefs.getString("last_auto_backup_date", "")

        if (lastAutoBackupDate != todayStr) {
            // Do backup
            val result = backupDatabase(context, label = "auto", isAuto = true)
            if (result != null) {
                prefs.edit().putString("last_auto_backup_date", todayStr).apply()
            }
        }
    }

    // Create a backup of the current database file
    fun backupDatabase(context: Context, label: String = "manual", isAuto: Boolean = false): File? {
        val dbFile = context.getDatabasePath("rupee_tracker_database")
        if (!dbFile.exists()) {
            logOperation(context, if (isAuto) "BACKUP_AUTO" else "BACKUP_MANUAL", "FAILED", "Database file does not exist")
            return null
        }

        // Checkpoint the SQLite WAL logs before copying to ensure backup is fully synced
        try {
            val testDb = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            testDb.compileStatement("PRAGMA wal_checkpoint(FULL)").execute()
            testDb.close()
        } catch (e: Exception) {
            // WAL checkpoint error isn't fatal, but nice to log
        }

        val backupsDir = File(context.filesDir, BACKUPS_DIR)
        if (!backupsDir.exists()) {
            backupsDir.mkdirs()
        }

        val timestampStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val suffix = if (isAuto) "auto" else label
        val backupFileName = "rupee_tracker_backup_${timestampStr}_$suffix.db"
        val backupFile = File(backupsDir, backupFileName)

        return try {
            FileInputStream(dbFile).use { input ->
                FileOutputStream(backupFile).use { output ->
                    input.copyTo(output)
                }
            }
            val sizeStr = formatFileSize(backupFile.length())
            logOperation(
                context, 
                if (isAuto) "BACKUP_AUTO" else "BACKUP_MANUAL", 
                "SUCCESS", 
                "Backup created: $backupFileName ($sizeStr)"
            )
            
            // Clean up old backups according to retention
            cleanOldBackups(context)
            
            backupFile
        } catch (e: Exception) {
            logOperation(
                context, 
                if (isAuto) "BACKUP_AUTO" else "BACKUP_MANUAL", 
                "FAILED", 
                "Failed to write backup file: ${e.message}"
            )
            null
        }
    }

    // Clean up backups older than Retention setting
    private fun cleanOldBackups(context: Context) {
        val backupsDir = File(context.filesDir, BACKUPS_DIR)
        if (!backupsDir.exists()) return

        val retentionDays = getRetentionDays(context)
        val files = backupsDir.listFiles() ?: return
        val now = System.currentTimeMillis()
        val limitMillis = retentionDays * 24L * 60 * 60 * 1000

        var deletedCount = 0
        for (file in files) {
            if (file.name.startsWith("rupee_tracker_backup_") && file.name.endsWith(".db")) {
                val fileAge = now - file.lastModified()
                if (fileAge > limitMillis) {
                    val name = file.name
                    if (file.delete()) {
                        deletedCount++
                    }
                }
            }
        }
        if (deletedCount > 0) {
            logOperation(context, "RETENTION_CLEAN", "SUCCESS", "Removed $deletedCount backup files older than $retentionDays days")
        }
    }

    // List all existing local backups
    fun listBackups(context: Context): List<BackupInfo> {
        val backupsDir = File(context.filesDir, BACKUPS_DIR)
        if (!backupsDir.exists()) return emptyList()

        val files = backupsDir.listFiles() ?: return emptyList()
        val list = mutableListOf<BackupInfo>()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        for (file in files) {
            if (file.name.startsWith("rupee_tracker_backup_") && file.name.endsWith(".db")) {
                val name = file.name
                val dateStr = sdf.format(Date(file.lastModified()))
                val sizeStr = formatFileSize(file.length())
                val isAuto = name.contains("_auto.db")
                list.add(
                    BackupInfo(
                        file = file,
                        name = name,
                        dateString = dateStr,
                        sizeString = sizeStr,
                        timestamp = file.lastModified(),
                        isAuto = isAuto
                    )
                )
            }
        }
        return list.sortedByDescending { it.timestamp }
    }

    // Validate if backup SQLite file is uncorrupted and contains valid schema/tables
    fun validateBackupFile(backupFile: File): Boolean {
        if (!backupFile.exists() || backupFile.length() == 0L) return false
        var testDb: SQLiteDatabase? = null
        return try {
            // Attempt to open the backup file read-only
            testDb = SQLiteDatabase.openDatabase(backupFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            if (testDb != null) {
                // Query table schemas to confirm "expenses" or "Expense" table is present
                val cursor = testDb.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND (name='expenses' OR name='Expense')", null)
                val exists = cursor.moveToFirst()
                cursor.close()
                exists
            } else {
                false
            }
        } catch (e: Exception) {
            false
        } finally {
            testDb?.close()
        }
    }

    // Restore database from selected file
    fun restoreDatabase(context: Context, backupFile: File): Boolean {
        // 1. Validate first
        if (!validateBackupFile(backupFile)) {
            logOperation(context, "RESTORE", "FAILED", "Backup file validation failed for ${backupFile.name}")
            return false
        }

        val dbFile = context.getDatabasePath("rupee_tracker_database")
        val safetyBackupFile = File(context.filesDir, "rupee_tracker_safety_backup_temp.db")

        // Checkpoint existing database if it exists to make sure files on disk are complete
        if (dbFile.exists()) {
            try {
                val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
                db.compileStatement("PRAGMA wal_checkpoint(FULL)").execute()
                db.close()
            } catch (e: Exception) {
                // Not fatal
            }
        }

        // 2. Clear Room connection and INSTANCE representation
        try {
            AppDatabase.closeDatabase()
        } catch (e: Exception) {
            // Not fatal
        }

        // 3. Create a safety backup on disk of current database state
        var safetyCreated = false
        if (dbFile.exists()) {
            try {
                FileInputStream(dbFile).use { input ->
                    FileOutputStream(safetyBackupFile).use { output ->
                        input.copyTo(output)
                    }
                }
                safetyCreated = true
                logOperation(context, "RESTORE_PREP", "SUCCESS", "Created safety recovery backup of active state")
            } catch (e: Exception) {
                logOperation(context, "RESTORE_PREP", "FAILED", "Failed to create safety backup: ${e.message}")
                // If safety backup fails, abort the restore to prevent any risk of data loss!
                return false
            }
        }

        // 4. Delete current database WAL & SHM helper files to avoid pollution
        val parent = dbFile.parentFile
        if (parent != null) {
            File(parent, "${dbFile.name}-wal").delete()
            File(parent, "${dbFile.name}-shm").delete()
        }

        // 5. Replace database with target backup file
        try {
            FileInputStream(backupFile).use { input ->
                FileOutputStream(dbFile).use { output ->
                    input.copyTo(output)
                }
            }

            // Verify restoring results
            val verifyDb = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            verifyDb.close()

            // Success, remove the safety backup
            if (safetyBackupFile.exists()) {
                safetyBackupFile.delete()
            }

            logOperation(context, "RESTORE", "SUCCESS", "Database restored from ${backupFile.name}")
            
            // Reopen database
            AppDatabase.getDatabase(context)
            return true
        } catch (e: Exception) {
            logOperation(context, "RESTORE", "FAILED", "Restore failure: ${e.message}. Performing roll-back...")
            
            // ROLLBACK: Restore the safety backup to prevent data loss
            if (safetyCreated && safetyBackupFile.exists()) {
                try {
                    // Delete polluted db files
                    if (dbFile.exists()) dbFile.delete()
                    if (parent != null) {
                        File(parent, "${dbFile.name}-wal").delete()
                        File(parent, "${dbFile.name}-shm").delete()
                    }
                    // Copy safety backup back
                    FileInputStream(safetyBackupFile).use { input ->
                        FileOutputStream(dbFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    logOperation(context, "RESTORE_ROLLBACK", "SUCCESS", "Successfully rolled back to safety backup")
                } catch (rollbackEx: Exception) {
                    logOperation(context, "RESTORE_ROLLBACK", "FAILED", "Rollback failed: ${rollbackEx.message}!")
                } finally {
                    safetyBackupFile.delete()
                }
            }
            // Reopen database anyway to restore whatever possible
            try {
                AppDatabase.getDatabase(context)
            } catch (ex: Exception) {}
            return false
        }
    }

    // Delete individual backup file
    fun deleteBackup(context: Context, backupFile: File): Boolean {
        if (!backupFile.exists()) return false
        val name = backupFile.name
        val success = backupFile.delete()
        if (success) {
            logOperation(context, "DELETE_BACKUP", "SUCCESS", "Deleted backup: $name")
        } else {
            logOperation(context, "DELETE_BACKUP", "FAILED", "Failed to delete backup: $name")
        }
        return success
    }

    // Delete multiple files
    fun deleteMultipleBackups(context: Context, backupFiles: List<File>): Boolean {
        var successAll = true
        var count = 0
        for (file in backupFiles) {
            if (file.exists()) {
                val name = file.name
                if (file.delete()) {
                    count++
                } else {
                    successAll = false
                }
            }
        }
        if (count > 0) {
            logOperation(context, "DELETE_MULTIPLE", "SUCCESS", "Deleted $count selected backups")
        }
        return successAll
    }

    // Delete all except latest
    fun deleteAllExceptLatest(context: Context): Boolean {
        val backups = listBackups(context)
        if (backups.size <= 1) return true
        val latest = backups.first() // listBackups is sorted descending by timestamp
        var count = 0
        var successAll = true
        for (b in backups) {
            if (b.file.absolutePath != latest.file.absolutePath) {
                if (b.file.delete()) {
                    count++
                } else {
                    successAll = false
                }
            }
        }
        if (count > 0) {
            logOperation(context, "DELETE_EXCEPT_LATEST", "SUCCESS", "Deleted $count backups. Preserved: ${latest.name}")
        }
        return successAll
    }

    // Delete all
    fun deleteAllBackups(context: Context): Boolean {
        val backups = listBackups(context)
        var count = 0
        var successAll = true
        for (b in backups) {
            if (b.file.delete()) {
                count++
            } else {
                successAll = false
            }
        }
        if (count > 0) {
            logOperation(context, "DELETE_ALL_BACKUPS", "SUCCESS", "Deleted all $count backups")
        }
        return successAll
    }

    // Formatter helper
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.toDouble())).toInt()
        return String.format("%.1f %s", bytes / Math.pow(1024.toDouble(), digitGroups.toDouble()), units[digitGroups])
    }
}
