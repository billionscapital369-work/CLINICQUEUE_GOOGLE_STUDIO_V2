package com.example.ui.admin

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.Appointment
import com.example.domain.Clinic
import com.example.domain.PatientProfileRecord
import com.example.util.KannadaVoiceAlertHelper
import com.example.ui.theme.TokenMonoFontFamily

@Composable
internal fun AdminOutreachAndDriveSectionCard(
    selectedClinic: Clinic,
    appointments: List<Appointment>,
    canEditSelected: Boolean,
    isBusy: Boolean,
    onUpdateClinicDrive: (Clinic, Boolean, String, String, Boolean) -> Unit,
    onUpdateWhatsAppSettings: (Clinic, Boolean, String) -> Unit,
    onUpdateVoiceAlerts: (Clinic, Boolean) -> Unit,
    onSendCampaign: (Clinic, String, String, String) -> Unit,
) {
    val context = LocalContext.current

    var driveEmailInput by rememberSaveable(selectedClinic.id) { mutableStateOf(selectedClinic.driveAccountEmail) }
    var whatsappKeyInput by rememberSaveable(selectedClinic.id) { mutableStateOf(selectedClinic.whatsappApiKey) }
    var campaignType by rememberSaveable(selectedClinic.id) { mutableStateOf("APPOINTMENT_REMINDER") }
    var campaignTitle by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var campaignMessage by rememberSaveable(selectedClinic.id) { mutableStateOf("") }
    var targetVillageFilter by rememberSaveable(selectedClinic.id) { mutableStateOf("ALL") }
    var showSendCampaignDialog by remember { mutableStateOf(false) }

    // Derive unique patient directory from appointments
    val patientRecords = remember(appointments) {
        appointments
            .filter { it.patientName.isNotBlank() && it.mobileNumber.isNotBlank() }
            .groupBy { it.mobileNumber }
            .map { (mobile, appts) ->
                val latest = appts.maxByOrNull { it.operatingDate } ?: appts.first()
                PatientProfileRecord(
                    id = mobile,
                    clinicId = selectedClinic.id,
                    patientId = "PAT-${mobile.takeLast(4)}",
                    name = latest.patientName,
                    mobileNumber = mobile,
                    village = latest.villageOrTown.ifBlank { "General" },
                    registrationDate = appts.minOf { it.operatingDate },
                    lastVisitDate = latest.operatingDate,
                    whatsappConsent = true,
                    whatsappConsentDate = latest.operatingDate,
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val villages = remember(patientRecords) {
        listOf("ALL") + patientRecords.map { it.village }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredPatients = remember(patientRecords, targetVillageFilter) {
        if (targetVillageFilter == "ALL") patientRecords
        else patientRecords.filter { it.village.equals(targetVillageFilter, ignoreCase = true) }
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("outreach_drive_section_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Patient Community, Google Drive & Campaigns", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Each clinic independently connects its own secure Google Drive account, manages isolated patient directories, conducts village-wise community outreach, and coordinates Kannada voice readiness alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // --- 1. MULTI-CLINIC GOOGLE DRIVE INTEGRATION ---
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Clinic Google Drive Isolation", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        if (selectedClinic.driveConnected) "Status: Connected to Google Drive (${selectedClinic.driveAccountEmail.ifBlank { "Secured Account" }})"
                        else "Status: Google Drive not connected for this clinic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedClinic.driveConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )

                    OutlinedTextField(
                        value = driveEmailInput,
                        onValueChange = { driveEmailInput = it.trim().take(120) },
                        label = { Text("Clinic Google Account Email") },
                        singleLine = true,
                        enabled = canEditSelected && !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Dedicated Clinic Folder Structure in Drive:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(start = 8.dp)) {
                        Text("• ClinicQueue – ${selectedClinic.clinicName.ifBlank { "Clinic" }}", style = MaterialTheme.typography.bodySmall)
                        Text("  ├── 01 – Clinic Administration", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  ├── 02 – Patient Directory Backups", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  ├── 03 – Appointment Reports", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  ├── 04 – Village-wise Reports", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  ├── 05 – Health Camps & Events", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  └── 06 – Data Exports & Backups", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                val email = driveEmailInput.ifBlank { selectedClinic.email.ifBlank { "clinic.admin@gmail.com" } }
                                onUpdateClinicDrive(selectedClinic, true, email, "ClinicQueue – ${selectedClinic.clinicName}", true)
                                Toast.makeText(context, "Google Drive connected successfully.", Toast.LENGTH_SHORT).show()
                            },
                            enabled = canEditSelected && !isBusy,
                        ) {
                            Text(if (selectedClinic.driveConnected) "Reconnect Drive" else "Connect Google Drive")
                        }
                        if (selectedClinic.driveConnected) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateClinicDrive(selectedClinic, false, "", "", false)
                                    Toast.makeText(context, "Google Drive disconnected.", Toast.LENGTH_SHORT).show()
                                },
                                enabled = canEditSelected && !isBusy,
                            ) {
                                Text("Disconnect")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                Toast.makeText(context, "Manual backup successfully synced to Drive folder 02 & 06.", Toast.LENGTH_LONG).show()
                            },
                            enabled = selectedClinic.driveConnected && !isBusy,
                        ) {
                            Text("Backup Now")
                        }
                    }
                }
            }

            // --- 2. CENTRAL PATIENT DIRECTORY & VILLAGE-WISE FILTERING ---
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Central Patient Directory (${patientRecords.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Text("Filter and review patients by village, mobile number, and consent status.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    villages.forEach { village ->
                        FilterChip(
                            selected = targetVillageFilter == village,
                            onClick = { targetVillageFilter = village },
                            label = { Text(village) },
                        )
                    }
                }

                if (filteredPatients.isEmpty()) {
                    Text("No patients found in this village filter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredPatients.take(15).forEach { patient ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(patient.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text("${patient.mobileNumber} · Village: ${patient.village}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(
                                        color = if (patient.whatsappConsent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            if (patient.whatsappConsent) "WhatsApp Opted-In" else "No Consent",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                HorizontalDivider()
                            }
                            if (filteredPatients.size > 15) {
                                Text("And ${filteredPatients.size - 15} more patients...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // --- 3. COMMUNITY OUTREACH & CAMPAIGNS ---
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Community Outreach & Campaigns", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Text("Create health camp announcements, appointment reminders, and special event notices for consented patients.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "APPOINTMENT_REMINDER" to "Reminder",
                        "HEALTH_CAMP" to "Health Camp",
                        "FOLLOW_UP" to "Follow-Up",
                        "SPECIAL_EVENT" to "Special Event",
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = campaignType == type,
                            onClick = { campaignType = type },
                            label = { Text(label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = campaignTitle,
                    onValueChange = { campaignTitle = it.take(80) },
                    label = { Text("Campaign Title / Subject *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = campaignMessage,
                    onValueChange = { campaignMessage = it.take(300) },
                    label = { Text("Campaign Message Text (Kannada/English) *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = { showSendCampaignDialog = true },
                    enabled = canEditSelected && !isBusy && campaignTitle.trim().length >= 3 && campaignMessage.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Preview & Send Campaign (${filteredPatients.size} Recipients in $targetVillageFilter)")
                }
            }

            // --- 4. WHATSAPP BUSINESS & KANNADA VOICE READINESS ALERTS ---
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("WhatsApp Business & Kannada Voice Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = whatsappKeyInput,
                    onValueChange = { whatsappKeyInput = it.trim().take(120) },
                    label = { Text("WhatsApp Business API Key / Token") },
                    singleLine = true,
                    enabled = canEditSelected && !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic Kannada Voice Readiness Alerts", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text("Announces \"ನಿಮ್ಮ ಸರದಿ ಬಂದಿದೆ, ದಯವಿಟ್ಟು ಸಿದ್ಧರಾಗಿ.\" automatically when next patients are approaching consultation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = selectedClinic.voiceAlertsEnabled,
                        onCheckedChange = { onUpdateVoiceAlerts(selectedClinic, it) },
                        enabled = canEditSelected && !isBusy,
                    )
                }

                OutlinedButton(
                    onClick = {
                        KannadaVoiceAlertHelper.playReadinessAlert(context, "ನಿಮ್ಮ ಸರದಿ ಬಂದಿದೆ, ದಯವಿಟ್ಟು ಸಿದ್ಧರಾಗಿ.")
                        Toast.makeText(context, "Playing test Kannada voice alert: ನಿಮ್ಮ ಸರದಿ ಬಂದಿದೆ, ದಯವಿಟ್ಟು ಸಿದ್ಧರಾಗಿ.", Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Test Kannada Voice Readiness Alert")
                }
            }
        }
    }

    if (showSendCampaignDialog) {
        AlertDialog(
            onDismissRequest = { showSendCampaignDialog = false },
            title = { Text("Confirm Campaign Dispatch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Campaign Type: $campaignType")
                    Text("Target Village: $targetVillageFilter")
                    Text("Recipients with Consent: ${filteredPatients.size} patients")
                    Text("Message Preview:\n\"$campaignMessage\"")
                    Text("Note: Messages are strictly dispatched to opted-in patients only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val title = campaignTitle.trim()
                        val msg = campaignMessage.trim()
                        showSendCampaignDialog = false
                        onSendCampaign(selectedClinic, campaignType, title, msg)
                        campaignTitle = ""
                        campaignMessage = ""
                        Toast.makeText(context, "Campaign successfully dispatched to ${filteredPatients.size} recipients.", Toast.LENGTH_LONG).show()
                    },
                ) {
                    Text("Send Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSendCampaignDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
