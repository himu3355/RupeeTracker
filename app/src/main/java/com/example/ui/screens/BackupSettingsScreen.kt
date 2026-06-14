package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.ExpenseViewModel
import com.example.data.local.BackupInfo
import com.example.data.local.BackupManager
import com.example.ui.components.PDFReportGenerator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Custom Notification categories
enum class NotificationType { SUCCESS, WARNING, ERROR }
data class NotificationMessage(val text: String, val type: NotificationType)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSettingsScreen(
    viewModel: ExpenseViewModel
) {
    val context = LocalContext.current
    val backups by viewModel.backups.collectAsState()
    val backupLogs by viewModel.backupLogs.collectAsState()
    val retentionDays by viewModel.retentionDays.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    
    val isViewModelLoading by viewModel.isBackupRestoreLoading.collectAsState()
    val progressPercent by viewModel.backupRestoreProgress.collectAsState()

    var customBackupLabel by remember { mutableStateOf("") }
    var selectedRetention by remember { mutableStateOf(retentionDays) }

    // Dialog & Multi-selection state
    var backupFileToRestore by remember { mutableStateOf<BackupInfo?>(null) }
    var showNukeConfirmDialog by remember { mutableStateOf(false) }
    var showManualBackupDialog by remember { mutableStateOf(false) }
    var backupForDetails by remember { mutableStateOf<BackupInfo?>(null) }
    
    // Multi-selection set
    var selectedBackups by remember { mutableStateOf(setOf<BackupInfo>()) }
    var isMultiSelectMode by remember { mutableStateOf(false) }

    // State for local notification banner
    var notificationMessageState by remember { mutableStateOf<NotificationMessage?>(null) }

    // Deletion states
    var singleBackupToDelete by remember { mutableStateOf<BackupInfo?>(null) }
    var bulkBackupsToDelete by remember { mutableStateOf<List<BackupInfo>?>(null) }
    var confirmDeleteLatestChecked by remember { mutableStateOf(false) }

    // Dismiss notification automatically
    LaunchedEffect(notificationMessageState) {
        if (notificationMessageState != null) {
            kotlinx.coroutines.delay(4500)
            notificationMessageState = null
        }
    }

    // Refresh backups lists initial
    LaunchedEffect(Unit) {
        viewModel.loadBackupsAndLogs()
        selectedRetention = viewModel.retentionDays.value
    }

    // Identify standard latest backup
    val latestBackup = remember(backups) { backups.firstOrNull() }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Box {
                    // Empty or header
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("backup_settings_screen")
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // App Title Section
                item {
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = "Robust Backup & Restore Desk",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Manage your offline SQLite ledger states, verify schemas, export reports, and safely delete archives.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Interactive Export Center Card (CSV, Excel, PDF, Raw DB Shares)
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = "Polished File Export Panel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "Export reports dynamically or package the SQLite file directly to transfer between devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            // Export buttons grid layout
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { exportTextData(context, viewModel.generateExportDataString("CSV"), "rupee_tracker_export.csv", "text/csv") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_export_csv"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.TextSnippet, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("CSV Table", fontSize = 12.sp)
                                    }

                                    Button(
                                        onClick = { exportTextData(context, viewModel.generateExportDataString("EXCEL"), "rupee_tracker_export.xls", "application/vnd.ms-excel") },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_export_xls"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Excel Sheet", fontSize = 12.sp)
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            val pdfFile = PDFReportGenerator.generatePDFReport(context, expenses)
                                            if (pdfFile != null) {
                                                shareFileIntent(context, pdfFile, "application/pdf")
                                                notificationMessageState = NotificationMessage("PDF Report loaded successfully!", NotificationType.SUCCESS)
                                            } else {
                                                notificationMessageState = NotificationMessage("Failed to build PDF Report.", NotificationType.ERROR)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .testTag("btn_export_pdf"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("PDF Reports 📊", fontSize = 12.sp)
                                    }

                                    Button(
                                        onClick = {
                                            val dbFile = context.getDatabasePath("rupee_tracker_database")
                                            if (dbFile.exists()) {
                                                val tempShareFile = File(context.cacheDir, "rupee_tracker_database_export.db")
                                                try {
                                                    dbFile.inputStream().use { input ->
                                                        tempShareFile.outputStream().use { output ->
                                                            input.copyTo(output)
                                                        }
                                                    }
                                                    shareFileIntent(context, tempShareFile, "application/octet-stream")
                                                    notificationMessageState = NotificationMessage("Raw SQLite file ready to export!", NotificationType.SUCCESS)
                                                } catch (e: Exception) {
                                                    notificationMessageState = NotificationMessage("Database export failed: ${e.message}", NotificationType.ERROR)
                                                }
                                            } else {
                                                notificationMessageState = NotificationMessage("No local DB file found to export.", NotificationType.WARNING)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_export_sqlite"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("SQLite DB", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Automatic Daily Backup Settings & Retention
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SettingsBackupRestore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = "Auto-Backup & Retention",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "Daily backups automatically trigger once a day upon launch. Limit saved histories versions count:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(7, 15, 30).forEach { days ->
                                    FilterChip(
                                        selected = selectedRetention == days,
                                        onClick = {
                                            selectedRetention = days
                                            viewModel.updateRetentionDays(days)
                                            notificationMessageState = NotificationMessage("Retention limit adjusted to $days days.", NotificationType.SUCCESS)
                                        },
                                        label = { Text("$days Days Limit") },
                                        modifier = Modifier.weight(1f).testTag("retention_chip_$days")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = { showManualBackupDialog = true },
                                modifier = Modifier.fillMaxWidth().testTag("btn_trigger_manual_backup"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("New Manual Backup Stamp")
                            }
                        }
                    }
                }

                // Header for Available Backups List + Selection Panel Controls
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Local Backups Archive (${backups.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            
                            if (backups.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = {
                                            isMultiSelectMode = !isMultiSelectMode
                                            if (!isMultiSelectMode) {
                                                selectedBackups = emptySet()
                                            }
                                        }
                                    ) {
                                        Text(if (isMultiSelectMode) "Done Selecting" else "Multi-Select")
                                    }
                                }
                            }
                        }

                        // Bulk Actions Bar (visible when selections are made or in multi-select mode)
                        AnimatedVisibility(
                            visible = isMultiSelectMode && backups.isNotEmpty(),
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Selected: ${selectedBackups.size} files",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            TextButton(
                                                onClick = {
                                                    selectedBackups = if (selectedBackups.size == backups.size) emptySet() else backups.toSet()
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp)
                                            ) {
                                                Text(if (selectedBackups.size == backups.size) "Select None" else "Select All", fontSize = 11.sp)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Action buttons row for mass cleanups
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Delete Selected
                                        Button(
                                            onClick = {
                                                if (selectedBackups.isEmpty()) {
                                                    notificationMessageState = NotificationMessage("No backups selected to delete.", NotificationType.WARNING)
                                                } else {
                                                    bulkBackupsToDelete = selectedBackups.toList()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp),
                                            enabled = selectedBackups.isNotEmpty()
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Delete Selected", fontSize = 11.sp)
                                        }

                                        // Keep Only Latest
                                        Button(
                                            onClick = {
                                                // Identify bulk items to delete as everything EXCEPT the first (latest)
                                                if (backups.size <= 1) {
                                                    notificationMessageState = NotificationMessage("Only one or zero backups exist. Nothing to prune.", NotificationType.WARNING)
                                                } else {
                                                    // Trigger prune latest confirmation
                                                    val latest = backups.first()
                                                    val itemsToDelete = backups.filter { it.file.absolutePath != latest.file.absolutePath }
                                                    bulkBackupsToDelete = itemsToDelete
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1.2f).height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Prune Old (Keep Latest)", fontSize = 10.sp)
                                        }

                                        // Delete All
                                        Button(
                                            onClick = {
                                                bulkBackupsToDelete = backups
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 4.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Purge All", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Render Dynamic Backups List or Placeholder Card
                if (backups.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth().border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        ) {
                            Box(modifier = Modifier.padding(32.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(40.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "No database backup archives found.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Tap 'New Manual Backup Stamp' above to snapshot state.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.LightGray
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(backups) { backup ->
                        val isSelected = selectedBackups.contains(backup)
                        val isLatest = latestBackup?.file?.absolutePath == backup.file.absolutePath

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isLatest) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(if (isLatest) 1.5.dp else 0.5.dp, if (isLatest) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_card_${backup.name}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Multi-select checkbox
                                if (isMultiSelectMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedBackups = if (checked) {
                                                selectedBackups + backup
                                            } else {
                                                selectedBackups - backup
                                            }
                                        },
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .testTag("select_checkbox_${backup.name}")
                                    )
                                }

                                // Info Core Content Block
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (backup.isAuto) Icons.Default.Autorenew else Icons.Default.Fingerprint,
                                            contentDescription = null,
                                            tint = if (backup.isAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (backup.isAuto) "System Daily Auto" else "User Stamp Mark",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (backup.isAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isLatest) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape,
                                                modifier = Modifier.padding(horizontal = 2.dp)
                                            ) {
                                                Text(
                                                    text = "LATEST FALLBACK",
                                                    fontSize = 8.sp,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = backup.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Dated: ${backup.dateString}  •  Size: ${backup.sizeString}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Interactive Quick actions row
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // RESTORE
                                    IconButton(
                                        onClick = { backupFileToRestore = backup },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("btn_restore_${backup.name}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Restore,
                                            contentDescription = "Restore",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    // DETAILS
                                    IconButton(
                                        onClick = { backupForDetails = backup },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = "Details",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    // MORE ACTIONS DROPDOWN MENU
                                    var showItemDropDownMenu by remember { mutableStateOf(false) }
                                    Box {
                                        IconButton(
                                            onClick = { showItemDropDownMenu = true },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "More Actions",
                                                tint = Color.Gray,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = showItemDropDownMenu,
                                            onDismissRequest = { showItemDropDownMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Share Archive File") },
                                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                                onClick = {
                                                    showItemDropDownMenu = false
                                                    shareFileIntent(context, backup.file, "application/octet-stream")
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Export to Downloads folder") },
                                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                                onClick = {
                                                    showItemDropDownMenu = false
                                                    exportBackupToDownloads(context, backup.file) { msg, success ->
                                                        notificationMessageState = NotificationMessage(msg, if (success) NotificationType.SUCCESS else NotificationType.ERROR)
                                                    }
                                                }
                                            )
                                            HorizontalDivider()
                                            DropdownMenuItem(
                                                text = { Text("Delete Backup File", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) },
                                                onClick = {
                                                    showItemDropDownMenu = false
                                                    singleBackupToDelete = backup
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Danger Control Zone Card: Global resets
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "DANGER CONTROL CENTRE",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            Text(
                                text = "Nuking active ledger content wipes current expenses/incomes. A safety recovery DB is automatically generated beforehand.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            Button(
                                onClick = { showNukeConfirmDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_nuke_database")
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Reset Ledger Database (Nuke All)")
                            }
                        }
                    }
                }

                // System SQLite Activity Diagnostics Logs Terminal Console
                item {
                    Text(
                        text = "Diagnostics Logging Terminal Engine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Black),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp)
                    ) {
                        if (backupLogs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    "Safety logging console is active. No logs generated.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Green,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            ) {
                                items(backupLogs) { log ->
                                    Text(
                                        text = log.toFormattedString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.status == "FAILED") Color.Red else Color.Green,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- EXTREMELY SAFE FULL PROCESS MODAL DIALOGS OVERLAY (LOADING & PROGRESS) ---
        if (isViewModelLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(54.dp)
                        )
                        
                        Text(
                            text = if (progressPercent == null) "Processing operations..." else "Transferring SQLite archive...",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp
                        )

                        // Real visual progress bar
                        progressPercent?.let { p ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                LinearProgressIndicator(
                                    progress = p,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Completed ${String.format("%.0f", p * 100)}%",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- FLOATING POPUP NOTIFICATIONS BAR ---
        AnimatedVisibility(
            visible = notificationMessageState != null,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 56.dp)
        ) {
            notificationMessageState?.let { note ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when(note.type) {
                            NotificationType.SUCCESS -> Color(0xFFE8F5E9)
                            NotificationType.WARNING -> Color(0xFFFFF3E0)
                            NotificationType.ERROR -> Color(0xFFFFEBEE)
                        }
                    ),
                    border = BorderStroke(1.dp, when(note.type) {
                        NotificationType.SUCCESS -> Color(0xFF2E7D32)
                        NotificationType.WARNING -> Color(0xFFEF6C00)
                        NotificationType.ERROR -> Color(0xFFC62828)
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { notificationMessageState = null }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when(note.type) {
                                NotificationType.SUCCESS -> Icons.Default.CheckCircle
                                NotificationType.WARNING -> Icons.Default.Warning
                                NotificationType.ERROR -> Icons.Default.Error
                            },
                            contentDescription = null,
                            tint = when(note.type) {
                                NotificationType.SUCCESS -> Color(0xFF2E7D32)
                                NotificationType.WARNING -> Color(0xFFEF6C00)
                                NotificationType.ERROR -> Color(0xFFC62828)
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when(note.type) {
                                NotificationType.SUCCESS -> Color(0xFF1B5E20)
                                NotificationType.WARNING -> Color(0xFFE65100)
                                NotificationType.ERROR -> Color(0xFFB71C1C)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { notificationMessageState = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    // --- VIEW BACKUP DETAILS POPUP MODEL ---
    if (backupForDetails != null) {
        val details = backupForDetails!!
        var integrityVerified by remember { mutableStateOf<Boolean?>(null) }
        
        LaunchedEffect(details) {
            integrityVerified = BackupManager.validateBackupFile(details.file)
        }

        AlertDialog(
            onDismissRequest = { backupForDetails = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Archive Detailed Analysis", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = details.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Backup File Name") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = details.file.absolutePath,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Absolute Storage Path") },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = details.sizeString,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("System Size") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = if (details.isAuto) "Automatic System" else "Manual Snapshot",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Creation Category") },
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    OutlinedTextField(
                        value = details.dateString,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Snapshot Time Stamp") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Scheme integrity verification feedback M3 pill wrapper
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Database Integrity: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        
                        when (integrityVerified) {
                            null -> {
                                Text(text = "Verifying structures...", fontSize = 12.sp, color = Color.Gray)
                            }
                            true -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFE8F5E9))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "✅ VALIDATED & SAFE TO RESTORE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                            }
                            false -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFFFEBEE))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "❌ RAW CORRUPT OR INVALID FORREST",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFC62828)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { backupForDetails = null }) {
                    Text("Dimiss Analyze")
                }
            }
        )
    }

    // --- RECONFIRM SINGLE OVERWRITE ACTION (RESTORE) ---
    if (backupFileToRestore != null) {
        val fileInfo = backupFileToRestore!!
        var safetyBackupCheckbox by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { backupFileToRestore = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Overwrite Active Ledger DB State?") },
            text = {
                Column {
                    Text(
                        "Are you absolutely certain you want to RESTORE from this backup file?",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "File Point: ${fileInfo.name}\nTime Stamp: ${fileInfo.dateString}\nSize: ${fileInfo.sizeString}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(8.dp)
                    ) {
                        Checkbox(
                            checked = safetyBackupCheckbox,
                            onCheckedChange = { safetyBackupCheckbox = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Generate a safety recovery checkpoint of actual state first (Recommended)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "WARNING: This completely overwrites active expenses/incomes. Application will perform a fresh reboot immediately upon completion to sync SQLite cache contexts correctly.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val activeFile = fileInfo.file
                        viewModel.restoreBackup(activeFile) { success ->
                            backupFileToRestore = null
                            if (success) {
                                notificationMessageState = NotificationMessage("Database successfully restored! Reloading system...", NotificationType.SUCCESS)
                                rebootApp(context)
                            } else {
                                notificationMessageState = NotificationMessage("Restore failed! The current state remains unscathed.", NotificationType.ERROR)
                            }
                        }
                    }
                ) {
                    Text("Overwrite & Core Restart")
                }
            },
            dismissButton = {
                TextButton(onClick = { backupFileToRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- NUKE ZONE ERASE ACTION CONFIRM ---
    if (showNukeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNukeConfirmDialog = false },
            icon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Confirm All Ledger Erasure?") },
            text = {
                Text("This deletes ALL expenses/incomes in local storage. A fallback safety backup of your current database will automatically be generated in the background. Do you wish to proceed?")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showNukeConfirmDialog = false
                        viewModel.clearAllExpensesAndData()
                        notificationMessageState = NotificationMessage("All expenses fully cleared! Recovery point saved.", NotificationType.SUCCESS)
                    }
                ) {
                    Text("Confirm Core Nuke")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNukeConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- MANUAL BACKUP SNAPSHOT DIALOG ---
    if (showManualBackupDialog) {
        AlertDialog(
            onDismissRequest = { showManualBackupDialog = false },
            title = { Text("Snapshot Label Identifier") },
            text = {
                Column {
                    Text("Provide a custom label/name descriptor to find this manual state easily in histories List:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customBackupLabel,
                        onValueChange = { customBackupLabel = it },
                        placeholder = { Text("e.g. before-q2-taxes-audit") },
                        modifier = Modifier.fillMaxWidth().testTag("input_manual_backup_label"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalLabel = if (customBackupLabel.trim().isEmpty()) "manual" else customBackupLabel.trim().replace(" ", "_").replace("/", "_")
                        viewModel.createManualBackup(finalLabel)
                        customBackupLabel = ""
                        showManualBackupDialog = false
                        notificationMessageState = NotificationMessage("Database snapshot backing up successfully!", NotificationType.SUCCESS)
                    }
                ) {
                    Text("Snapshot Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualBackupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- CONFIRM SINGLE DELETE ACTION ---
    if (singleBackupToDelete != null) {
        val targetFile = singleBackupToDelete!!
        val isTargetLatest = latestBackup?.file?.absolutePath == targetFile.file.absolutePath
        
        LaunchedEffect(singleBackupToDelete) {
            confirmDeleteLatestChecked = false
        }

        AlertDialog(
            onDismissRequest = { singleBackupToDelete = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Backup Archive?")
                }
            },
            text = {
                Column {
                    Text("Are you certain you wish to delete this backup archive from storage? This action cannot be reversed.", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Filename: ${targetFile.name}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    
                    if (isTargetLatest) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "⚠️ PROTECTION TRIGGERED: This is the latest backup file! Erasing it might leave you with no fallback point.",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = confirmDeleteLatestChecked,
                                        onCheckedChange = { confirmDeleteLatestChecked = it },
                                        modifier = Modifier.testTag("checkbox_confirm_delete_latest")
                                    )
                                    Text("Yes, delete latest recovery file anyway", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.deleteBackup(targetFile.file)
                        singleBackupToDelete = null
                        selectedBackups = selectedBackups - targetFile
                        notificationMessageState = NotificationMessage("Backup file deleted successfully.", NotificationType.SUCCESS)
                    },
                    enabled = !isTargetLatest || confirmDeleteLatestChecked
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { singleBackupToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- CONFIRM BULK / MULTIPLE DELETIONS ---
    if (bulkBackupsToDelete != null) {
        val deleteList = bulkBackupsToDelete!!
        val containsLatest = deleteList.any { it.file.absolutePath == latestBackup?.file?.absolutePath }
        
        LaunchedEffect(bulkBackupsToDelete) {
            confirmDeleteLatestChecked = false
        }

        AlertDialog(
            onDismissRequest = { bulkBackupsToDelete = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Multiple Backup Archives?")
                }
            },
            text = {
                Column {
                    Text("Are you certain you wish to delete the selected ${deleteList.size} backup archive(s) from storage? This cannot be undone.", fontSize = 13.sp)
                    
                    if (containsLatest) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "⚠️ PROTECTION TRIGGERED: One of the selected files is your latest backup recovery point!",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = confirmDeleteLatestChecked,
                                        onCheckedChange = { confirmDeleteLatestChecked = it },
                                        modifier = Modifier.testTag("checkbox_confirm_delete_latest_bulk")
                                    )
                                    Text("Yes, allow deleting the latest recovery file", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val filesList = deleteList.map { it.file }
                        viewModel.deleteMultipleBackups(filesList)
                        bulkBackupsToDelete = null
                        // Clear selected
                        selectedBackups = selectedBackups.filter { item -> !deleteList.contains(item) }.toSet()
                        notificationMessageState = NotificationMessage("Successfully removed ${filesList.size} backups.", NotificationType.SUCCESS)
                    },
                    enabled = !containsLatest || confirmDeleteLatestChecked
                ) {
                    Text("Delete selected permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { bulkBackupsToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// Share text file helper
private fun exportTextData(context: Context, text: String, defaultName: String, mime: String) {
    try {
        val file = File(context.cacheDir, defaultName)
        file.writeText(text)
        shareFileIntent(context, file, mime)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

// Shares generated files with local intents
private fun shareFileIntent(context: Context, file: File, mime: String) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Export RupeeTracker Report"))
}

// Copy backup file to Downloads folder
private fun exportBackupToDownloads(context: Context, backupFile: File, onMessage: (String, Boolean) -> Unit) {
    try {
        val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
        if (downloadsDir != null) {
            val targetFile = File(downloadsDir, backupFile.name)
            backupFile.inputStream().use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            onMessage("Saved to Downloads: ${targetFile.name}", true)
        } else {
            // Fail safe share export
            shareFileIntent(context, backupFile, "application/octet-stream")
            onMessage("Exports requested using standard shares chooser.", true)
        }
    } catch (e: Exception) {
        // Fallback for scope-restrictions: copy to internal cache & trigger chooser
        try {
            val cacheFile = File(context.cacheDir, backupFile.name)
            backupFile.inputStream().use { input ->
                cacheFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            shareFileIntent(context, cacheFile, "application/octet-stream")
            onMessage("Standard exports storage fallback triggered.", true)
        } catch (ex: Exception) {
            onMessage("Exports process failed: ${ex.message}", false)
        }
    }
}

// Hard restart Android app securely
private fun rebootApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
    if (intent != null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
