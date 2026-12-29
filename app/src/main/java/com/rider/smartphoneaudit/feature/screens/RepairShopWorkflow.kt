package com.rider.smartphoneaudit.feature.screens

import com.rider.smartphoneaudit.R

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.rider.smartphoneaudit.core.data.*
import com.rider.smartphoneaudit.core.domain.isValidRepairLink
import com.rider.smartphoneaudit.core.domain.nextRepairStatus
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private fun deletePassportReportFile(context: Context, fileName: String) {
    if (!LocalBackupManager.isSafeReportFileName(fileName)) return
    val reportsDirectory = File(context.filesDir, "reports").canonicalFile
    val reportFile = File(reportsDirectory, fileName).canonicalFile
    if (reportFile.parentFile == reportsDirectory) reportFile.delete()
}

private fun repairResultStatusLabel(status: String): String = when (status.uppercase()) {
    "PASS", "MEASURED", "GUIDED" -> "Passed / recorded"
    "FAIL", "FAILED", "CRITICAL" -> "Failed"
    "SKIPPED" -> "Skipped by user"
    "UNAVAILABLE" -> "Unavailable on this device"
    "INCONCLUSIVE" -> "Inconclusive"
    "NOT_TESTED" -> "Not tested"
    else -> "Inconclusive (unknown status)"
}

@Composable
fun RepairShopWorkflowScreen(db: AuditDatabase, context: Context, navigate: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val customersFlow = remember(db) { db.customerDao().observeAll() }
    val allDevicesFlow = remember(db) { db.deviceDao().observeAll() }
    val allSessionsFlow = remember(db) { db.inspectionDao().observeAll() }
    val repairsFlow = remember(db) { db.repairRecordDao().observeAll() }
    val notesFlow = remember(db) { db.technicianNoteDao().observeAll() }
    val customers by customersFlow.collectAsState(initial = emptyList())
    val allDevices by allDevicesFlow.collectAsState(initial = emptyList())
    val allSessions by allSessionsFlow.collectAsState(initial = emptyList())
    val repairs by repairsFlow.collectAsState(initial = emptyList())
    val notes by notesFlow.collectAsState(initial = emptyList())

    var customerName by rememberSaveable { mutableStateOf("") }
    var customerPhone by rememberSaveable { mutableStateOf("") }
    var editCustomerName by rememberSaveable { mutableStateOf("") }
    var editCustomerPhone by rememberSaveable { mutableStateOf("") }
    var customerSearch by rememberSaveable { mutableStateOf("") }
    var deviceSearch by rememberSaveable { mutableStateOf("") }
    var sessionStatusFilter by rememberSaveable { mutableStateOf("ALL") }
    var selectedCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedDeviceId by rememberSaveable { mutableStateOf<Long?>(null) }
    var manufacturer by rememberSaveable { mutableStateOf(Build.MANUFACTURER.orEmpty()) }
    var model by rememberSaveable { mutableStateOf("") }
    var deviceLabel by rememberSaveable { mutableStateOf("") }
    var editDeviceLabel by rememberSaveable { mutableStateOf("") }
    var jobTitle by rememberSaveable { mutableStateOf("") }
    var reportedIssue by rememberSaveable { mutableStateOf("") }
    var technician by rememberSaveable { mutableStateOf("") }
    var workSummary by rememberSaveable { mutableStateOf("") }
    var serviceNotes by rememberSaveable { mutableStateOf("") }
    var linkedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var sessionMenu by rememberSaveable { mutableStateOf(false) }
    var technicianProfileMenu by rememberSaveable { mutableStateOf(false) }
    var noteText by rememberSaveable { mutableStateOf("") }
    var jobSearch by rememberSaveable { mutableStateOf("") }
    var jobStatusFilter by rememberSaveable { mutableStateOf("ALL") }
    var message by rememberSaveable { mutableStateOf(context.getString(R.string.shop_initial_message)) }
    var pendingDeleteCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDeleteDeviceId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDeleteJobId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDeleteNoteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val pendingDeleteCustomer = customers.firstOrNull { it.id == pendingDeleteCustomerId }
    val pendingDeleteDevice = allDevices.firstOrNull { it.id == pendingDeleteDeviceId }
    val pendingDeleteJob = repairs.firstOrNull { it.id == pendingDeleteJobId }
    val pendingDeleteNote = notes.firstOrNull { it.id == pendingDeleteNoteId }

    val customerById = remember(customers) { customers.associateBy { it.id } }
    val deviceById = remember(allDevices) { allDevices.associateBy { it.id } }
    val devicesForCustomer = remember(allDevices, selectedCustomerId) {
        allDevices.filter { it.customerId == selectedCustomerId }
    }
    val sessionsForDevice = remember(allSessions, selectedDeviceId) {
        allSessions.filter { it.deviceId == selectedDeviceId }.sortedByDescending { it.createdAt }
    }
    val visibleDevices = devicesForCustomer.filter {
        deviceSearch.isBlank() || it.model.contains(deviceSearch, true) ||
            it.manufacturer.contains(deviceSearch, true) || it.label.contains(deviceSearch, true)
    }
    val visibleSessions = sessionsForDevice.filter {
        sessionStatusFilter == "ALL" ||
            (sessionStatusFilter == "COMPLETED" && it.isCompleted) ||
            (sessionStatusFilter == "IN_PROGRESS" && !it.isCompleted)
    }
    val visibleCustomers = customers.filter {
        it.name.contains(customerSearch, ignoreCase = true) || it.phone.contains(customerSearch, ignoreCase = true)
    }
    val visibleJobs = repairs.filter { job ->
        val customer = job.customerId?.let { customerById[it] }
        val device = deviceById[job.deviceId]
        val matchesSearch = jobSearch.isBlank() ||
            job.title.contains(jobSearch, true) ||
            job.customerReportedIssue.contains(jobSearch, true) ||
            job.technician.contains(jobSearch, true) ||
            customer?.name.orEmpty().contains(jobSearch, true) ||
            device?.model.orEmpty().contains(jobSearch, true)
        val matchesStatus = jobStatusFilter == "ALL" || job.status == jobStatusFilter
        val matchesCustomer = selectedCustomerId == null || job.customerId == selectedCustomerId
        matchesSearch && matchesStatus && matchesCustomer
    }.sortedByDescending { it.updatedAt }

    if (pendingDeleteCustomerId != null) AlertDialog(
        onDismissRequest = { pendingDeleteCustomerId = null },
        modifier = Modifier.testTag("delete_customer_confirmation_dialog"),
        title = { Text(auditText("Delete customer and linked records?"), modifier = Modifier.testTag("delete_customer_confirmation_title")) },
        text = { Text(auditText("This permanently deletes this customer, their devices, inspections, test results, repair jobs and technician notes from this phone.")) },
        confirmButton = {
            TextButton(onClick = {
                val customerId = pendingDeleteCustomerId
                if (customerId != null) scope.launch {
                    try {
                        val customer = db.customerDao().getById(customerId)
                        if (customer != null) {
                            val reportFilesToDelete = mutableListOf<String>()
                            db.withTransaction {
                                val linkedDevices = db.deviceDao().getForCustomer(customer.id)
                                linkedDevices.forEach { device ->
                                    db.inspectionDao().getForDevice(device.id).forEach { session ->
                                        db.auditTestRecordDao().deleteForInspection(session.id)
                                        db.reportRecordDao().getForInspection(session.id).forEach { report ->
                                            reportFilesToDelete += report.fileName
                                        }
                                        db.reportRecordDao().deleteForInspection(session.id)
                                        db.retestReminderDao().deleteForInspection(session.id)
                                    }
                                    db.comparisonRecordDao().deleteForDevice(device.id)
                                    db.retestReminderDao().deleteForDevice(device.id)
                                    db.repairRecordDao().deleteForDevice(device.id)
                                    db.technicianNoteDao().deleteForDevice(device.id)
                                    db.inspectionDao().deleteForDevice(device.id)
                                    db.deviceDao().deleteById(device.id)
                                }
                                db.repairRecordDao().deleteForCustomer(customer.id)
                                db.technicianNoteDao().deleteForCustomer(customer.id)
                                db.customerDao().deleteById(customer.id)
                            }
                            reportFilesToDelete.forEach { deletePassportReportFile(context, it) }
                            if (selectedCustomerId == customer.id) {
                                selectedCustomerId = null
                                selectedDeviceId = null
                            }
                            message = context.getString(R.string.customer_records_deleted)
                        } else {
                            message = context.getString(R.string.delete_failed, context.getString(R.string.database_error))
                        }
                    } catch (error: Exception) {
                        message = context.getString(R.string.delete_failed, error.localizedMessage ?: context.getString(R.string.database_error))
                    }
                    pendingDeleteCustomerId = null
                }
            }) { Text(auditText("Delete records")) }
        },
        dismissButton = { TextButton(onClick = { pendingDeleteCustomerId = null }) { Text(auditText("Cancel")) } }
    )

    if (pendingDeleteDevice != null) AlertDialog(
        onDismissRequest = { pendingDeleteDeviceId = null },
        title = { Text(auditText("Delete device and linked records?")) },
        text = { Text(auditText("This removes the device, its inspection sessions and test results, repair jobs and linked technician notes.")) },
        confirmButton = {
            TextButton(onClick = {
                val device = pendingDeleteDevice
                if (device != null) scope.launch {
                    try {
                        val reportFilesToDelete = mutableListOf<String>()
                        db.withTransaction {
                            db.inspectionDao().getForDevice(device.id).forEach { session ->
                                db.auditTestRecordDao().deleteForInspection(session.id)
                                db.reportRecordDao().getForInspection(session.id).forEach { report ->
                                    reportFilesToDelete += report.fileName
                                }
                                db.reportRecordDao().deleteForInspection(session.id)
                                db.retestReminderDao().deleteForInspection(session.id)
                            }
                            db.comparisonRecordDao().deleteForDevice(device.id)
                            db.retestReminderDao().deleteForDevice(device.id)
                            db.repairRecordDao().deleteForDevice(device.id)
                            db.technicianNoteDao().deleteForDevice(device.id)
                            db.inspectionDao().deleteForDevice(device.id)
                            db.deviceDao().deleteById(device.id)
                        }
                        reportFilesToDelete.forEach { deletePassportReportFile(context, it) }
                        if (selectedDeviceId == device.id) selectedDeviceId = null
                        message = context.getString(R.string.device_records_deleted)
                    } catch (error: Exception) {
                        message = context.getString(R.string.device_delete_failed, error.localizedMessage ?: context.getString(R.string.database_error))
                    }
                    pendingDeleteDeviceId = null
                }
            }) { Text(auditText("Delete device")) }
        },
        dismissButton = { TextButton(onClick = { pendingDeleteDeviceId = null }) { Text(auditText("Cancel")) } }
    )

    if (pendingDeleteJob != null) AlertDialog(
        onDismissRequest = { pendingDeleteJobId = null },
        title = { Text(auditText("Delete job?")) },
        text = { Text(auditText("This permanently deletes the selected service job.")) },
        confirmButton = {
            TextButton(onClick = {
                val job = pendingDeleteJob
                if (job != null) scope.launch {
                    db.repairRecordDao().deleteById(job.id)
                    message = context.getString(R.string.service_intake_saved)
                    pendingDeleteJobId = null
                }
            }) { Text(auditText("Delete job")) }
        },
        dismissButton = { TextButton(onClick = { pendingDeleteJobId = null }) { Text(auditText("Cancel")) } }
    )
    if (pendingDeleteNote != null) AlertDialog(
        onDismissRequest = { pendingDeleteNoteId = null },
        title = { Text(auditText("Delete note?")) },
        text = { Text(auditText("This permanently deletes the selected technician note.")) },
        confirmButton = {
            TextButton(onClick = {
                val note = pendingDeleteNote
                if (note != null) scope.launch {
                    db.technicianNoteDao().deleteById(note.id)
                    pendingDeleteNoteId = null
                }
            }) { Text(auditText("Delete note")) }
        },
        dismissButton = { TextButton(onClick = { pendingDeleteNoteId = null }) { Text(auditText("Cancel")) } }
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp).testTag("repair_shop_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(auditText("SMARTPHONE AUDIT · RIDER"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(auditText("Repair Shop Mode"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(auditText("Offline customer intake, linked devices, service jobs, inspection history and customer-ready reports."))

        Text(auditText("1. Customer records"), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(customerName, { customerName = it }, label = { Text(auditText("Customer name")) }, modifier = Modifier.fillMaxWidth().testTag("customer_name_input"))
        OutlinedTextField(customerPhone, { customerPhone = it }, label = { Text(auditText("Contact (optional)")) }, modifier = Modifier.fillMaxWidth())
        Button(
            enabled = customerName.isNotBlank(),
            onClick = {
                scope.launch {
                    db.customerDao().insert(CustomerEntity(name = customerName.trim(), phone = customerPhone.trim()))
                    customerName = ""; customerPhone = ""
                    message = context.getString(R.string.customer_saved)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("create_customer_button")
        ) { Text(auditText("Create customer")) }
        OutlinedTextField(customerSearch, { customerSearch = it }, label = { Text(auditText("Search customers by name or contact")) }, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { selectedCustomerId = null; selectedDeviceId = null }) { Text(auditText("Show all customers and jobs")) }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibleCustomers, key = { it.id }) { customer ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(customer.name, Modifier.testTag("customer_record"), style = MaterialTheme.typography.titleMedium)
                    Text(if (customer.phone.isBlank()) stringResource(R.string.no_contact_supplied) else customer.phone)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            selectedCustomerId = customer.id
                            selectedDeviceId = null
                            linkedSessionId = null
                            editCustomerName = customer.name
                            editCustomerPhone = customer.phone
                        }) { Text(if (selectedCustomerId == customer.id) stringResource(R.string.selected) else stringResource(R.string.open_customer)) }
                        TextButton(onClick = { pendingDeleteCustomerId = customer.id }, modifier = Modifier.testTag("delete_customer_action")) { Text(auditText("Delete")) }
                    }
                }
            }
            }
        }

        HorizontalDivider()
        Text(auditText("2. Customer devices"), style = MaterialTheme.typography.titleLarge)
        Text(selectedCustomerId?.let { customerById[it]?.name } ?: stringResource(R.string.select_customer_for_devices))
        if (selectedCustomerId != null) {
            OutlinedTextField(editCustomerName, { editCustomerName = it }, label = { Text(auditText("Edit customer name")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(editCustomerPhone, { editCustomerPhone = it }, label = { Text(auditText("Edit customer contact")) }, modifier = Modifier.fillMaxWidth())
            Button(enabled = editCustomerName.isNotBlank(), onClick = {
                scope.launch {
                    val customerId = selectedCustomerId ?: return@launch
                    val selected = db.customerDao().getById(customerId)
                    if (selected == null) {
                        selectedCustomerId = null
                        message = context.getString(R.string.unknown_error)
                        return@launch
                    }
                    db.customerDao().update(selected.copy(name = editCustomerName.trim(), phone = editCustomerPhone.trim()))
                    message = context.getString(R.string.customer_profile_updated)
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(auditText("Save customer profile")) }
            OutlinedTextField(manufacturer, { manufacturer = it }, label = { Text(auditText("Manufacturer")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(model, { model = it }, label = { Text(auditText("Device model")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(deviceLabel, { deviceLabel = it }, label = { Text(auditText("Device label (optional)")) }, modifier = Modifier.fillMaxWidth())
            Button(
                enabled = model.isNotBlank(),
                onClick = {
                    scope.launch {
                        val newId = db.deviceDao().insert(
                            DeviceEntity(
                                manufacturer = manufacturer.trim(), model = model.trim(),
                                deviceName = deviceLabel.ifBlank { model }.trim(),
                                androidVersion = Build.VERSION.RELEASE.orEmpty(), sdkVersion = Build.VERSION.SDK_INT,
                                label = deviceLabel.trim(), customerId = selectedCustomerId
                            )
                        )
                        selectedDeviceId = newId
                        model = ""; deviceLabel = ""
                        message = context.getString(R.string.device_linked)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(auditText("Add device to customer")) }
            OutlinedTextField(deviceSearch, { deviceSearch = it }, label = { Text(auditText("Search linked devices")) }, modifier = Modifier.fillMaxWidth())
            if (visibleDevices.isEmpty()) Text(auditText("No devices match this customer and search."))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visibleDevices, key = { it.id }) { device ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${device.manufacturer} ${device.model}", style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.device_label_android, device.label.ifBlank { device.deviceName }, device.androidVersion))
                        OutlinedButton(onClick = { selectedDeviceId = device.id; linkedSessionId = null; editDeviceLabel = device.label }) {
                            Text(if (selectedDeviceId == device.id) stringResource(R.string.selected_device) else stringResource(R.string.use_this_device))
                        }
                        if (selectedDeviceId == device.id) {
                            OutlinedTextField(editDeviceLabel, { editDeviceLabel = it }, label = { Text(auditText("Edit device label")) }, modifier = Modifier.fillMaxWidth())
                            Button(onClick = {
                                scope.launch {
                                    db.deviceDao().update(device.copy(label = editDeviceLabel.trim(), deviceName = editDeviceLabel.ifBlank { device.model }.trim()))
                                    message = context.getString(R.string.device_label_updated)
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(auditText("Save device details")) }
                            TextButton(onClick = { pendingDeleteDeviceId = device.id }) { Text(auditText("Delete this device and its history")) }
                            Text(auditText("Inspection history"), style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL", "COMPLETED", "IN_PROGRESS").forEach { filter ->
                                    FilterChip(selected = sessionStatusFilter == filter, onClick = { sessionStatusFilter = filter }, label = { Text(when (filter) { "COMPLETED" -> stringResource(R.string.completed); "IN_PROGRESS" -> stringResource(R.string.in_progress); else -> stringResource(R.string.filter_all) }) })
                                }
                            }
                            if (visibleSessions.isEmpty()) Text(auditText("No inspection sessions match this filter."))
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
                                items(visibleSessions, key = { it.id }) { session ->
                                    Text(stringResource(R.string.shop_session_line, session.id, session.title, if (session.isCompleted) stringResource(R.string.completed) else stringResource(R.string.in_progress)))
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        HorizontalDivider()
        Text(auditText("3. Service intake and repair jobs"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text(selectedDeviceId?.let { id -> deviceById[id]?.let { "${it.manufacturer} ${it.model}" } } ?: stringResource(R.string.select_device_for_job))
        if (selectedDeviceId != null) {
            OutlinedTextField(jobTitle, { jobTitle = it }, label = { Text(auditText("Job title")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(reportedIssue, { reportedIssue = it }, label = { Text(auditText("Customer-reported issue")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            val savedTechnicians = remember(repairs) { repairs.map { it.technician.trim() }.filter { it.isNotBlank() }.distinct().sorted() }
            Box {
                OutlinedButton(onClick = { technicianProfileMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.shop_select_technician_profile))
                }
                DropdownMenu(expanded = technicianProfileMenu, onDismissRequest = { technicianProfileMenu = false }) {
                    if (savedTechnicians.isEmpty()) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.shop_no_saved_technicians)) }, enabled = false, onClick = {})
                    }
                    savedTechnicians.forEach { profile ->
                        DropdownMenuItem(text = { Text(profile) }, onClick = { technician = profile; technicianProfileMenu = false })
                    }
                }
            }
            OutlinedTextField(technician, { technician = it }, label = { Text(auditText("Technician name / label")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(workSummary, { workSummary = it }, label = { Text(auditText("Initial work summary")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedTextField(serviceNotes, { serviceNotes = it }, label = { Text(auditText("Service notes")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Box {
                OutlinedButton(onClick = { sessionMenu = true }) {
                    Text(linkedSessionId?.let { stringResource(R.string.link_inspection_number, it) } ?: stringResource(R.string.link_inspection_optional))
                }
                DropdownMenu(expanded = sessionMenu, onDismissRequest = { sessionMenu = false }) {
                    DropdownMenuItem(text = { Text(auditText("No linked inspection")) }, onClick = { linkedSessionId = null; sessionMenu = false })
                    sessionsForDevice.forEach { session ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.session_button, session.id, session.title)) }, onClick = { linkedSessionId = session.id; sessionMenu = false })
                    }
                }
            }
            Button(
                enabled = jobTitle.isNotBlank() && reportedIssue.isNotBlank(),
                onClick = {
                    scope.launch {
                        try {
                            val deviceId = selectedDeviceId ?: error("Select a customer device first.")
                            val customerId = selectedCustomerId ?: error("Select the device's customer first.")
                            db.withTransaction {
                                val currentCustomer = db.customerDao().getById(customerId)
                                    ?: error("The selected customer no longer exists.")
                                val currentDevice = db.deviceDao().getById(deviceId)
                                    ?: error("The selected device no longer exists.")
                                val currentInspection = linkedSessionId?.let { db.inspectionDao().getById(it) }
                                require(linkedSessionId == null || currentInspection != null) {
                                    "The linked inspection no longer exists."
                                }
                                require(isValidRepairLink(currentCustomer.id, currentDevice.customerId, currentDevice.id, currentInspection?.deviceId)) {
                                    "The selected device or linked inspection does not belong to the selected customer and device."
                                }
                                db.repairRecordDao().insert(
                                    RepairRecordEntity(
                                        deviceId = currentDevice.id, inspectionId = currentInspection?.id,
                                        title = jobTitle.trim(), customerReportedIssue = reportedIssue.trim(), notes = serviceNotes.trim(),
                                        technician = technician.trim(), workSummary = workSummary.trim(),
                                        customerId = currentCustomer.id, status = "OPEN"
                                    )
                                )
                            }
                            jobTitle = ""; reportedIssue = ""; workSummary = ""; serviceNotes = ""; linkedSessionId = null
                            message = context.getString(R.string.service_intake_saved)
                        } catch (error: Exception) {
                            message = context.getString(R.string.delete_failed, error.localizedMessage ?: context.getString(R.string.database_error))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(auditText("Create service job")) }
        }

        OutlinedTextField(jobSearch, { jobSearch = it }, label = { Text(auditText("Search jobs, customers, devices or technician")) }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "OPEN", "IN_PROGRESS", "READY", "CLOSED").forEach { status ->
                FilterChip(selected = jobStatusFilter == status, onClick = { jobStatusFilter = status }, label = { Text(when (status) { "IN_PROGRESS" -> stringResource(R.string.status_in_progress); "READY" -> stringResource(R.string.status_ready); "CLOSED" -> stringResource(R.string.status_closed); else -> stringResource(R.string.filter_all) }) })
            }
        }
        if (visibleJobs.isEmpty()) Text(auditText("No jobs match the selected search and filters."))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(visibleJobs, key = { it.id }) { job ->
            val customer = job.customerId?.let { customerById[it] }
            val device = deviceById[job.deviceId]
            var editedSummary by rememberSaveable(job.id, job.workSummary) { mutableStateOf(job.workSummary) }
            var editedTechnician by rememberSaveable(job.id, job.technician) { mutableStateOf(job.technician) }
            var editedNotes by rememberSaveable(job.id, job.notes) { mutableStateOf(job.notes) }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(job.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.job_customer_device, customer?.name ?: stringResource(R.string.no_customer), "${device?.manufacturer.orEmpty()} ${device?.model.orEmpty()}"))
                    Text(stringResource(R.string.job_issue, job.customerReportedIssue))
                    Text(stringResource(R.string.job_intake_date, DateFormat.getDateTimeInstance().format(Date(job.createdAt))))
                    Text(stringResource(R.string.job_status_updated, when (job.status) { "IN_PROGRESS" -> stringResource(R.string.status_in_progress); "READY" -> stringResource(R.string.status_ready); "CLOSED" -> stringResource(R.string.status_closed); else -> stringResource(R.string.status_open) }, DateFormat.getDateTimeInstance().format(Date(job.updatedAt))))
                    Text(stringResource(R.string.job_technician, job.technician.ifBlank { stringResource(R.string.not_assigned) }))
                    Text(stringResource(R.string.job_linked_inspection, job.inspectionId?.let { "#$it" } ?: stringResource(R.string.none)))
                    OutlinedTextField(editedTechnician, { editedTechnician = it }, label = { Text(auditText("Assigned technician")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(editedSummary, { editedSummary = it }, label = { Text(auditText("Work summary")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(editedNotes, { editedNotes = it }, label = { Text(auditText("Service / handover notes")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Button(onClick = {
                        scope.launch { db.repairRecordDao().update(job.copy(technician = editedTechnician, workSummary = editedSummary, notes = editedNotes, updatedAt = System.currentTimeMillis())) }
                    }, modifier = Modifier.fillMaxWidth()) { Text(auditText("Save job details")) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val next = nextRepairStatus(job.status)
                        OutlinedButton(enabled = job.status != "CLOSED", onClick = {
                            scope.launch { db.repairRecordDao().update(job.copy(status = next, updatedAt = System.currentTimeMillis())) }
                        }) { Text(if (job.status == "CLOSED") stringResource(R.string.status_closed) else stringResource(R.string.move_to_status, when (next) { "IN_PROGRESS" -> stringResource(R.string.status_in_progress); "READY" -> stringResource(R.string.status_ready); else -> stringResource(R.string.status_closed) })) }
                        OutlinedButton(onClick = {
                            scope.launch {
                                try {
                                    shareRepairJobReport(context, db, job)
                                    message = context.getString(R.string.customer_report_share_opened)
                                } catch (error: Exception) {
                                    message = context.getString(R.string.report_export_failed, error.localizedMessage ?: context.getString(R.string.unknown_error))
                                }
                            }
                        }) { Text(auditText("Share report")) }
                    }
                    if (job.acknowledgementAt == null) {
                        TextButton(onClick = {
                            scope.launch {
                                db.repairRecordDao().update(job.copy(acknowledgementAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
                            }
                        }) { Text(auditText("Record customer acknowledgement")) }
                    } else {
                        Text(stringResource(R.string.customer_acknowledgement_recorded, DateFormat.getDateTimeInstance().format(Date(job.acknowledgementAt))))
                    }
                    Text(auditText("Acknowledgement records receipt/confirmation only; it is not a legal certification."), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { pendingDeleteJobId = job.id }) { Text(auditText("Delete job record")) }
                }
            }
        }
        }

        HorizontalDivider()
        Text(auditText("4. Technician notes"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(noteText, { noteText = it }, label = { Text(auditText("Service / handover note")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Button(
            enabled = noteText.isNotBlank() && selectedCustomerId != null,
            onClick = {
                scope.launch {
                    try {
                        val customerId = selectedCustomerId ?: error("Select a customer first.")
                        db.withTransaction {
                            val customer = db.customerDao().getById(customerId)
                                ?: error("The selected customer no longer exists.")
                            val deviceId = selectedDeviceId
                            if (deviceId != null) {
                                val device = db.deviceDao().getById(deviceId)
                                    ?: error("The selected device no longer exists.")
                                require(isValidRepairLink(customer.id, device.customerId, device.id, null)) {
                                    "The selected device is not linked to the selected customer."
                                }
                            }
                            db.technicianNoteDao().insert(
                                TechnicianNoteEntity(customerId = customer.id, deviceId = deviceId, note = noteText.trim())
                            )
                        }
                        noteText = ""
                        message = context.getString(R.string.technician_note_saved)
                    } catch (error: Exception) {
                        message = context.getString(R.string.delete_failed, error.localizedMessage ?: context.getString(R.string.database_error))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(auditText("Save linked technician note")) }
        notes.filter { selectedCustomerId == null || it.customerId == selectedCustomerId }.forEach { note ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(note.note)
                    Text(stringResource(R.string.note_customer_device_date, note.customerId?.toString() ?: "—", note.deviceId?.toString() ?: "—", DateFormat.getDateTimeInstance().format(Date(note.createdAt))), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { pendingDeleteNoteId = note.id }) { Text(auditText("Delete note")) }
                }
            }
        }

        Text(auditText(message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        Text(auditText("All shop records remain local. Customer/device deletion removes linked inspection and service history."), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(60.dp))
    }
}

private suspend fun shareRepairJobReport(context: Context, db: AuditDatabase, job: RepairRecordEntity) {
    val file = withContext(Dispatchers.IO) {
    val customer = job.customerId?.let { db.customerDao().getById(it) }
    val device = db.deviceDao().getById(job.deviceId)
    val session = job.inspectionId?.let { db.inspectionDao().getById(it) }
    val results = session?.let { db.auditTestRecordDao().getForInspection(it.id) }.orEmpty()
    val lines = buildList {
        add("SMARTPHONE AUDIT by RIDER")
        add("CUSTOMER SERVICE REPORT · Job #${job.id}")
        add("Customer: ${customer?.name ?: "Not linked"}")
        add("Contact: ${customer?.phone?.ifBlank { "Not supplied" } ?: "Not supplied"}")
        add("Device: ${device?.manufacturer.orEmpty()} ${device?.model.orEmpty()}")
        add("Device label: ${device?.label.orEmpty()}")
        add("Job: ${job.title}")
        add("Customer-reported issue: ${job.customerReportedIssue}")
        add("Status: ${job.status}")
        add("Technician: ${job.technician.ifBlank { "Not assigned" }}")
        add("Work summary: ${job.workSummary.ifBlank { "Not supplied" }}")
        add("Service notes: ${job.notes.ifBlank { "None" }}")
        add("Customer acknowledgement: ${job.acknowledgementAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "Not recorded"}")
        add("Linked inspection: ${session?.let { "Session #${it.id} · ${it.title}" } ?: "None"}")
        if (results.isNotEmpty()) {
            add("INSPECTION RESULTS")
            results.forEach { add("${it.testName}: ${repairResultStatusLabel(it.status)} · ${it.measuredValue ?: "—"} ${it.unit.orEmpty()}") }
        }
        add("")
        add("Acknowledgement records receipt/confirmation only; it is not a legal certification.")
        add("This report records checks and service details at a specific time. It is not a manufacturer certificate or guarantee.")
        add("Generated: ${DateFormat.getDateTimeInstance().format(Date())}")
    }
    val pdf = PdfDocument()
    val paint = Paint().apply { textSize = 11f }
    var pageNumber = 1
    var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
    var y = 44f
    lines.flatMap { line -> wrapPassportPdfLine(line, paint, 520f) }.forEach { line ->
        if (y > 800f) {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            y = 44f
        }
        page.canvas.drawText(line, 36f, y, paint)
        y += 17f
    }
    pdf.finishPage(page)
    val reportDirectory = File(context.cacheDir, "reports").apply { mkdirs() }
    val outputFile = File(reportDirectory, "repair-job-${job.id}.pdf")
    try { outputFile.outputStream().use { pdf.writeTo(it) } } finally { pdf.close() }
    outputFile
    }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(send, "Share customer service report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
