package com.example.ui.admin

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.Appointment
import com.example.domain.Clinic
import com.example.domain.DoctorLocationStatus
import com.example.domain.DoctorProfile
import com.example.domain.QueueBusinessRules
import com.example.ui.theme.TokenMonoFontFamily
import com.example.util.ImageEncodingHelper
import kotlinx.coroutines.launch

@Composable
internal fun AdminDoctorsSectionCard(
    selectedClinic: Clinic,
    doctors: List<DoctorProfile>,
    canEditSelected: Boolean,
    isBusy: Boolean,
    onSaveDoctor: (DoctorProfile) -> Unit,
    onSetDoctorActive: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editingDoctorId by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docNameInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docDesignationInput by rememberSaveable(selectedClinic.id) { mutableStateOf("Consultant") }
    var docSpecInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docQualInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docContactInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docEmailInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docUidInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docDescInput by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var docPhotoData by remember(selectedClinic.id) { mutableStateOf("") }
    var docDaysInput by rememberSaveable(selectedClinic.id) { mutableStateOf(setOf(1, 2, 3, 4, 5, 6)) }
    var docStartInput by rememberSaveable(selectedClinic.id) { mutableStateOf("09:00") }
    var docEndInput by rememberSaveable(selectedClinic.id) { mutableStateOf("17:00") }

    val doctorPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageEncodingHelper.encodeImageUriToDataUrl(context, uri)
                    .onSuccess { docPhotoData = it }
                    .onFailure { Toast.makeText(context, it.message ?: "Could not load doctor photo.", Toast.LENGTH_LONG).show() }
            }
        }
    }
    val docPhotoPreviewBitmap = remember(docPhotoData) { ImageEncodingHelper.decodeBase64ImageBitmap(docPhotoData) }

    fun resetDoctorForm() {
        editingDoctorId = ""
        docNameInput = ""
        docDesignationInput = "Consultant"
        docSpecInput = ""
        docQualInput = ""
        docContactInput = ""
        docEmailInput = ""
        docUidInput = ""
        docDescInput = ""
        docPhotoData = ""
        docDaysInput = setOf(1, 2, 3, 4, 5, 6)
        docStartInput = "09:00"
        docEndInput = "17:00"
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("doctor_directory_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Clinic Doctors", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { resetDoctorForm() }) { Text("+ Add Doctor") }
            }
            Text(
                "Each doctor gets a permanent ID (DR001, DR002…). Link a doctor's Firebase UID or Google Email so they only access their own consultation queue.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (doctors.isEmpty()) {
                Text("No doctor profiles added yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            doctors.forEach { doctor ->
                DoctorDirectoryRow(
                    doctor = doctor,
                    canEditSelected = canEditSelected,
                    isBusy = isBusy,
                    onToggleActive = { onSetDoctorActive(doctor.id, it) },
                    onEdit = {
                        editingDoctorId = doctor.id
                        docNameInput = doctor.name
                        docDesignationInput = doctor.designation.ifBlank { "Consultant" }
                        docSpecInput = doctor.specialization
                        docQualInput = doctor.qualification
                        docContactInput = doctor.contactNumber
                        docEmailInput = doctor.email
                        docUidInput = doctor.uid
                        docDescInput = doctor.description
                        docPhotoData = doctor.photoImageData
                        docDaysInput = doctor.workingDays.toSet()
                        docStartInput = doctor.startTime
                        docEndInput = doctor.endTime
                    },
                )
            }

            HorizontalDivider()
            val nextDocCode = remember(doctors, editingDoctorId) {
                doctors.firstOrNull { it.id == editingDoctorId }?.displayCode()
                    ?: QueueBusinessRules.generateNextDoctorId(doctors)
            }
            Text(
                text = if (editingDoctorId.isBlank()) "Add Doctor ($nextDocCode)" else "Edit Doctor ($nextDocCode)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (docPhotoPreviewBitmap != null) {
                        Image(bitmap = docPhotoPreviewBitmap.asImageBitmap(), contentDescription = "Doctor photo preview", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Filled.Person, contentDescription = null)
                    }
                }
                OutlinedButton(
                    onClick = { doctorPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = canEditSelected && !isBusy,
                ) { Text(if (docPhotoData.isBlank()) "Upload Photo" else "Change Photo") }
                if (docPhotoData.isNotBlank()) {
                    TextButton(onClick = { docPhotoData = "" }) { Text("Remove") }
                }
            }

            OutlinedTextField(value = docNameInput, onValueChange = { docNameInput = it.take(80) }, label = { Text("Doctor Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = docDesignationInput, onValueChange = { docDesignationInput = it.take(80) }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = docQualInput, onValueChange = { docQualInput = it.take(80) }, label = { Text("Qualification") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = docSpecInput, onValueChange = { docSpecInput = it.take(80) }, label = { Text("Speciality *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = docContactInput, onValueChange = { docContactInput = it.take(20) }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = docEmailInput, onValueChange = { docEmailInput = it.trim().take(120) }, label = { Text("Doctor Google Email") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = docUidInput, onValueChange = { docUidInput = it.trim().take(128) }, label = { Text("Doctor Account UID (for individual doctor dashboard access)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = docDescInput, onValueChange = { docDescInput = it.take(300) }, label = { Text("Patient-facing Description (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Text("Working days", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEachIndexed { day, label ->
                    FilterChip(
                        selected = day in docDaysInput,
                        onClick = { docDaysInput = if (day in docDaysInput) docDaysInput - day else docDaysInput + day },
                        label = { Text(label) },
                        enabled = canEditSelected && !isBusy,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = docStartInput, onValueChange = { docStartInput = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = docEndInput, onValueChange = { docEndInput = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = canEditSelected && !isBusy && docNameInput.trim().length >= 2 && docSpecInput.trim().length >= 2 && docDaysInput.isNotEmpty(),
                    onClick = {
                        val existing = doctors.firstOrNull { it.id == editingDoctorId }
                        onSaveDoctor(
                            DoctorProfile(
                                id = editingDoctorId,
                                clinicId = selectedClinic.id,
                                doctorId = existing?.doctorId?.ifBlank { existing.id } ?: "",
                                uid = docUidInput.trim(),
                                email = docEmailInput.trim(),
                                name = docNameInput.trim(),
                                designation = docDesignationInput.trim(),
                                specialization = docSpecInput.trim(),
                                qualification = docQualInput.trim(),
                                contactNumber = docContactInput.trim(),
                                photoImageData = docPhotoData,
                                description = docDescInput.trim(),
                                active = existing?.active ?: true,
                                workingDays = docDaysInput.sorted(),
                                startTime = docStartInput,
                                endTime = docEndInput,
                                currentLocationStatus = existing?.currentLocationStatus ?: DoctorLocationStatus.IN_CLINIC.name,
                                consultationStatus = existing?.consultationStatus ?: "NOT_STARTED",
                                activeOperatingDate = existing?.activeOperatingDate.orEmpty(),
                                currentQueueNumber = existing?.currentQueueNumber ?: 0L,
                                currentAppointmentId = existing?.currentAppointmentId.orEmpty(),
                                extendedHoursNote = existing?.extendedHoursNote.orEmpty(),
                            )
                        )
                        resetDoctorForm()
                    },
                ) { Text(if (editingDoctorId.isBlank()) "Add Doctor" else "Save Changes") }
                if (editingDoctorId.isNotBlank()) {
                    TextButton(onClick = { resetDoctorForm() }) { Text("Cancel Edit") }
                }
            }
        }
    }
}

@Composable
private fun DoctorDirectoryRow(
    doctor: DoctorProfile,
    canEditSelected: Boolean,
    isBusy: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val thumb = remember(doctor.photoImageData) { ImageEncodingHelper.decodeBase64ImageBitmap(doctor.photoImageData) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumb != null) {
                        Image(bitmap = thumb.asImageBitmap(), contentDescription = doctor.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                doctor.displayCode(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TokenMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(doctor.name, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        listOfNotNull(
                            doctor.designation.takeIf { it.isNotBlank() },
                            doctor.specialization.takeIf { it.isNotBlank() },
                            doctor.qualification.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "${doctor.startTime}–${doctor.endTime} · " +
                            doctor.workingDays.sorted().joinToString { listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").getOrElse(it) { "?" } } +
                            (if (doctor.uid.isNotBlank()) " · UID linked" else " · UID not linked"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = doctor.active, onCheckedChange = onToggleActive, enabled = canEditSelected && !isBusy)
            }
            Text("Deactivating keeps past appointments and audit history intact.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(enabled = canEditSelected && !isBusy, onClick = onEdit) { Text("Edit Doctor Profile") }
        }
    }
}

@Composable
internal fun AdminQueueMonitorCard(
    clinicId: String,
    doctors: List<DoctorProfile>,
    appointments: List<Appointment>,
    canEditSelected: Boolean,
    isBusy: Boolean,
    onRequestReassign: (Appointment) -> Unit,
) {
    var doctorQueueFilter by rememberSaveable(clinicId) { mutableStateOf("ALL") }
    var queueDateFilter by rememberSaveable(clinicId) { mutableStateOf("") }
    var queueStatusFilter by rememberSaveable(clinicId) { mutableStateOf("ALL") }

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Appointments & Queue by Doctor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Each doctor maintains an independent daily queue. Historic clinic-wide records without a doctor remain Unassigned / Historical.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = doctorQueueFilter == "ALL", onClick = { doctorQueueFilter = "ALL" }, label = { Text("All doctors") })
                doctors.forEach { doctor -> FilterChip(selected = doctorQueueFilter == doctor.id, onClick = { doctorQueueFilter = doctor.id }, label = { Text("${doctor.displayCode()} ${doctor.name.take(12)}") }) }
                FilterChip(selected = doctorQueueFilter == "UNASSIGNED", onClick = { doctorQueueFilter = "UNASSIGNED" }, label = { Text("Unassigned") })
            }
            OutlinedTextField(
                value = queueDateFilter,
                onValueChange = { queueDateFilter = it.filter { char -> char.isDigit() || char == '-' }.take(10) },
                label = { Text("Filter operating date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "WAITING", "IN_CONSULTATION", "COMPLETED", "ABSENT", "CANCELLED").forEach { status ->
                    FilterChip(
                        selected = queueStatusFilter == status,
                        onClick = { queueStatusFilter = status },
                        label = { Text(if (status == "ALL") "All status" else status.replace('_', ' ')) },
                    )
                }
            }
            val matchingAppointments = appointments.filter { appt ->
                val doctorMatches = when (doctorQueueFilter) {
                    "ALL" -> true
                    "UNASSIGNED" -> appt.doctorId.isBlank()
                    else -> appt.doctorId == doctorQueueFilter
                }
                val dateMatches = queueDateFilter.isBlank() || appt.operatingDate == queueDateFilter
                val statusMatches = queueStatusFilter == "ALL" || appt.queueStatusEnum().name == queueStatusFilter
                doctorMatches && dateMatches && statusMatches
            }
            val filtered = matchingAppointments.sortedWith(
                compareByDescending<Appointment> { it.operatingDate }
                    .thenBy { it.doctorId }
                    .thenBy { it.queueNumber }
            ).take(60)
            Text("Showing ${filtered.size} of ${matchingAppointments.size} matching appointments", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (filtered.isEmpty()) Text("No appointments in this filter.")
            filtered.forEach { appt ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(appt.patientName, fontWeight = FontWeight.SemiBold)
                        val assigned = if (appt.doctorId.isBlank()) "Unassigned / Historical" else doctors.firstOrNull { it.id == appt.doctorId }?.name ?: appt.doctorName.ifBlank { "Unassigned / Historical" }
                        Text("$assigned · ${appt.operatingDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(appt.queueLabel(), fontWeight = FontWeight.Bold)
                        Text(appt.queueStatusEnum().name.replace('_', ' '), style = MaterialTheme.typography.labelSmall)
                        val reassignmentAllowed = appt.doctorId.isNotBlank() && appt.queueStatusEnum().name !in setOf("CANCELLED", "COMPLETED", "IN_CONSULTATION")
                        if (reassignmentAllowed) {
                            TextButton(enabled = canEditSelected && !isBusy, onClick = { onRequestReassign(appt) }) { Text("Reassign") }
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
internal fun AdminReassignDialog(
    target: Appointment,
    doctors: List<DoctorProfile>,
    canEditSelected: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Appointment, String, String, String) -> Unit,
) {
    var reassignmentDoctorId by remember(target.id) {
        mutableStateOf(
            doctors.firstOrNull { it.active && it.id != target.doctorId }?.id
                ?: doctors.firstOrNull { it.active }?.id.orEmpty()
        )
    }
    var reassignmentDate by remember(target.id) { mutableStateOf(target.operatingDate) }
    var reassignmentReason by remember(target.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reassign Appointment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current: ${target.doctorName.ifBlank { "Unassigned" }} · ${target.queueLabel()}")
                doctors.filter { it.active }.forEach { doctor ->
                    FilterChip(
                        selected = reassignmentDoctorId == doctor.id,
                        onClick = { reassignmentDoctorId = doctor.id },
                        label = { Text("${doctor.name} · ${doctor.specialization}") },
                        enabled = !isBusy,
                    )
                }
                OutlinedTextField(
                    value = reassignmentDate,
                    onValueChange = { reassignmentDate = it.filter { char -> char.isDigit() || char == '-' }.take(10) },
                    label = { Text("Destination date (YYYY-MM-DD)") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = reassignmentReason,
                    onValueChange = { reassignmentReason = it.take(200) },
                    label = { Text("Reason for reassignment") },
                    minLines = 2,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canEditSelected && !isBusy && reassignmentDoctorId.isNotBlank() &&
                    reassignmentDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) &&
                    reassignmentReason.trim().length in 3..200,
                onClick = { onConfirm(target, reassignmentDoctorId, reassignmentDate, reassignmentReason.trim()) },
            ) { Text("Confirm Reassignment") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") } },
    )
}
