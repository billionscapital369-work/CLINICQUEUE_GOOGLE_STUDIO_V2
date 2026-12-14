package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.domain.Appointment
import com.example.domain.BookingSource
import com.example.domain.Clinic
import com.example.domain.DoctorProfile
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.QueueBusinessRules
import com.example.domain.QueueStatus
import com.example.util.DailyCollectionPdfExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun androidAppAndFirebaseConfigurationArePresent() {
        val resources = File("src/main/res/values/strings.xml").readText()
        assertTrue("ClinicQueue app name must be configured", resources.contains("<string name=\"app_name\">ClinicQueue</string>"))

        val firebaseConfig = File("google-services.json").readText()
        assertTrue("Firebase project must match ClinicQueue", firebaseConfig.contains("\"project_id\": \"gen-lang-client-0473210133\""))
        assertTrue("Firebase Android package must match the installed app", firebaseConfig.contains("\"package_name\": \"com.aistudio.clinicqueue.mvrkpx\""))
    }

    @Test
    fun applicationContext_andFileProviderConfiguration_areValid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ClinicQueue", context.getString(R.string.app_name))
        assertEquals("com.aistudio.clinicqueue.mvrkpx", context.packageName)

        val providerInfo = context.packageManager.resolveContentProvider(
            "${context.packageName}.fileprovider",
            PackageManager.GET_META_DATA,
        )
        assertTrue("FileProvider for local PDF sharing must be declared", providerInfo != null)
        assertEquals("androidx.core.content.FileProvider", providerInfo?.name)
    }

    @Test
    fun dailyCollectionReportData_andFileName_includeDoctorAndPaymentBreakdowns() {
        val clinic = Clinic(
            id = "c1",
            clinicName = "Nirmala Multi-Specialty Clinic",
            townOrCity = "Vijayapura",
            address = "Station Road, Vijayapura",
            contactNumber = "9845011223",
        )
        val doctors = listOf(
            DoctorProfile(id = "doc_1", doctorId = "DR001", name = "Dr. Asha Kulkarni", specialization = "Physician"),
            DoctorProfile(id = "doc_2", doctorId = "DR002", name = "Dr. Ravi Deshmukh", specialization = "Pediatrics"),
        )
        val appointments = listOf(
            Appointment(
                id = "a1",
                doctorId = "doc_1",
                doctorName = "Dr. Asha Kulkarni",
                queueNumber = 1,
                queueLabel = "D-DR001-001",
                bookingSource = BookingSource.ONLINE.name,
                patientName = "Ramesh Patil",
                queueStatus = QueueStatus.COMPLETED.name,
                paymentStatus = PaymentStatus.VERIFIED.name,
                paymentMethod = PaymentMethod.UPI.name,
                paidAmountInr = 200L,
            ),
            Appointment(
                id = "a2",
                doctorId = "doc_2",
                doctorName = "Dr. Ravi Deshmukh",
                queueNumber = 1,
                queueLabel = "D-DR002-001",
                bookingSource = BookingSource.WALK_IN.name,
                patientName = "Savitri Devi",
                queueStatus = QueueStatus.COMPLETED.name,
                paymentStatus = PaymentStatus.VERIFIED.name,
                paymentMethod = PaymentMethod.CASH.name,
                paidAmountInr = 300L,
            ),
            Appointment(
                id = "a3",
                doctorId = "",
                queueNumber = 7,
                bookingSource = BookingSource.WALK_IN.name,
                patientName = "Historical Patient",
                queueStatus = QueueStatus.CANCELLED.name,
                paymentStatus = PaymentStatus.REFUNDED.name,
                paymentMethod = PaymentMethod.UPI.name,
                paidAmountInr = 150L,
                refundedAmountInr = 150L,
            ),
        )
        val summary = QueueBusinessRules.computeDailyCollectionSummary(appointments, doctors)
        val fileName = DailyCollectionPdfExporter.buildFileName(
            clinic = clinic,
            operatingDate = "2026-12-20",
            suffixMillis = 1234L,
        )
        val reportData = DailyCollectionPdfExporter.buildReportData(
            clinic = clinic,
            operatingDate = "2026-12-20",
            doctorFilterLabel = "All Doctors",
            summary = summary,
            generatedByLabel = "Desk Coordinator",
        )

        assertEquals("nirmala-multi-specialty-clinic_collection_2026-12-20_1234.pdf", fileName)
        assertEquals("Nirmala Multi-Specialty Clinic", reportData.clinicTitle)
        assertTrue(reportData.netCollectedLine.contains("INR 500"))
        assertTrue(reportData.verifiedModesLine.contains("Cash Verified: INR 300 (1)"))
        assertTrue(reportData.verifiedModesLine.contains("UPI Verified: INR 200 (1)"))
        assertTrue(reportData.refundAndVisitsLine.contains("Refunded / Reversed: INR 150 (1)"))
    }
}
