package com.kavach.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.kavach.app.ui.theme.KAVACHTheme
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private val Background = Color(0xFF130D19)
private val CardColor = Color(0xFF24172B)
private val Pink = Color(0xFFE84B91)
private val Muted = Color(0xFFB9A9BE)
private val SoftPurple = Color(0xFF49304C)

private const val API_URL = "http://127.0.0.1:8000/analyze"
private const val EXTRACT_URL = "http://127.0.0.1:8000/extract"

data class SharedInternshipData(
    val url: String = "",
    val company: String = "",
    val role: String = "",
    val stipend: String = "",
    val duration: String = "",
    val location: String = "",
    val description: String = "",
    val recruiterName: String = "",
    val recruiterEmail: String = ""
)

private fun extractSharedData(intent: Intent?): SharedInternshipData? {
    if (intent?.action != Intent.ACTION_SEND) return null

    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim() ?: return null
    if (sharedText.isBlank()) return null

    val urlPattern = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
    val extractedUrl = urlPattern.find(sharedText)?.value
        ?.trimEnd('.', ',', ')', ']', '}', '!', '?') ?: ""

    fun getValue(vararg labels: String): String {
        val alternatives = labels.joinToString("|") { Regex.escape(it) }
        val pattern = Regex(
            "^\\s*($alternatives)\\s*[:：-]\\s*(.+?)\\s*$",
            RegexOption.IGNORE_CASE
        )
        return sharedText.lineSequence()
            .mapNotNull { pattern.find(it)?.groupValues?.get(2)?.trim() }
            .firstOrNull { it.isNotBlank() } ?: ""
    }

    val company = getValue("Company Name", "Company", "Organization", "Employer")
    val role = getValue("Internship Role", "Job Title", "Position", "Role", "Title")
    val stipend = getValue("Stipend", "Salary", "Pay", "Compensation")
    val duration = getValue("Internship Duration", "Duration", "Period", "Tenure")
    val location = getValue("Location", "Work Mode", "Work Location", "Place")
    val recruiterName = getValue("Recruiter Name", "Recruiter", "Contact Person", "Hiring Manager")
    val recruiterEmail = getValue("Recruiter Email", "Contact Email", "Email Address", "Email")

    val labels = listOf(
        "Company Name", "Company", "Organization", "Employer",
        "Internship Role", "Job Title", "Position", "Role", "Title",
        "Stipend", "Salary", "Pay", "Compensation",
        "Internship Duration", "Duration", "Period", "Tenure",
        "Location", "Work Mode", "Work Location", "Place",
        "Recruiter Name", "Recruiter", "Contact Person", "Hiring Manager",
        "Recruiter Email", "Contact Email", "Email Address", "Email"
    )

    val labelPattern = Regex(
        "^\\s*(${labels.joinToString("|") { Regex.escape(it) }})\\s*[:：-]",
        RegexOption.IGNORE_CASE
    )

    val description = sharedText.lineSequence()
        .filter {
            it.isNotBlank() &&
                    !urlPattern.containsMatchIn(it) &&
                    !labelPattern.containsMatchIn(it)
        }
        .joinToString("\n")
        .trim()

    return SharedInternshipData(
        extractedUrl, company, role, stipend, duration,
        location, description, recruiterName, recruiterEmail
    )
}

private fun jsonArrayToLines(array: JSONArray?): String {
    if (array == null || array.length() == 0) return ""

    return (0 until array.length()).joinToString("\n\n") { index ->
        "${index + 1}. ${array.optString(index)}"
    }
}

private fun parseVerificationJson(value: String): JSONObject {
    return try {
        JSONObject(value)
    } catch (_: Exception) {
        JSONObject()
    }
}

class MainActivity : ComponentActivity() {
    private var sharedData by mutableStateOf<SharedInternshipData?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedData = extractSharedData(intent)

        setContent {
            KAVACHTheme {
                KavachNavigation(
                    sharedData = sharedData,
                    onSharedDataConsumed = { sharedData = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedData = extractSharedData(intent)
    }
}

@Composable
fun KavachNavigation(
    sharedData: SharedInternshipData?,
    onSharedDataConsumed: () -> Unit
) {
    var selectedScreen by remember { mutableStateOf("SCAN") }

    Scaffold(
        containerColor = Background,
        bottomBar = {
            NavigationBar(containerColor = CardColor, contentColor = Color.White) {
                NavigationBarItem(
                    selected = selectedScreen == "SCAN",
                    onClick = { selectedScreen = "SCAN" },
                    icon = { Text("🔍", fontSize = 20.sp) },
                    label = { Text("Scan") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Pink,
                        selectedTextColor = Pink,
                        indicatorColor = SoftPurple,
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted
                    )
                )

                NavigationBarItem(
                    selected = selectedScreen == "HISTORY",
                    onClick = { selectedScreen = "HISTORY" },
                    icon = { Text("📋", fontSize = 20.sp) },
                    label = { Text("History") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Pink,
                        selectedTextColor = Pink,
                        indicatorColor = SoftPurple,
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted
                    )
                )
            }
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedScreen) {
                "SCAN" -> KavachHome(sharedData, onSharedDataConsumed)
                "HISTORY" -> HistoryScreen()
            }
        }
    }
}

@Composable
fun KavachHome(
    sharedData: SharedInternshipData?,
    onSharedDataConsumed: () -> Unit
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var link by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var internshipRole by remember { mutableStateOf("") }
    var stipend by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var offerText by remember { mutableStateOf("") }
    var recruiterName by remember { mutableStateOf("") }
    var recruiterEmail by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var isExtracting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    var riskLevel by remember { mutableStateOf("") }
    var riskScore by remember { mutableStateOf("") }
    var warnings by remember { mutableStateOf("") }
    var verification by remember { mutableStateOf("") }
    var recommendation by remember { mutableStateOf("") }
    var importantNote by remember { mutableStateOf("") }
    var safetyActions by remember { mutableStateOf("") }
    var safetyAvoid by remember { mutableStateOf("") }
    var safetyPriority by remember { mutableStateOf("") }

    var extractedDetails by remember { mutableStateOf(JSONObject()) }
    var hasResult by remember { mutableStateOf(false) }
    var scannedUrl by remember { mutableStateOf("") }
    var showContinueDialog by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf("") }

    LaunchedEffect(sharedData) {
        sharedData?.let { data ->
            if (data.url.isNotBlank()) link = data.url
            if (companyName.isBlank()) companyName = data.company
            if (internshipRole.isBlank()) internshipRole = data.role
            if (stipend.isBlank()) stipend = data.stipend
            if (duration.isBlank()) duration = data.duration
            if (location.isBlank()) location = data.location
            if (offerText.isBlank()) offerText = data.description
            if (recruiterName.isBlank()) recruiterName = data.recruiterName
            if (recruiterEmail.isBlank()) recruiterEmail = data.recruiterEmail
            error = ""
            hasResult = false
            onSharedDataConsumed()
        }
    }

    val riskColor = when (riskLevel.uppercase()) {
        "LOW" -> Color(0xFF4CAF50)
        "MEDIUM" -> Color(0xFFFFA726)
        "HIGH" -> Color(0xFFEF5350)
        else -> Pink
    }

    if (showContinueDialog) {
        AlertDialog(
            onDismissRequest = { showContinueDialog = false },
            containerColor = CardColor,
            title = {
                Text(
                    "Continue at your own risk?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "KAVACH cannot guarantee that this internship link is safe. Opening it may expose you to fraudulent websites or requests for personal information.",
                    color = Muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showContinueDialog = false
                    val uri = scannedUrl.toUri()

                    if (uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank()) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: ActivityNotFoundException) {
                            actionMessage = "No browser app was found."
                        } catch (_: Exception) {
                            actionMessage = "Unable to open this link."
                        }
                    } else {
                        actionMessage = "Invalid URL."
                    }
                }) {
                    Text("CONTINUE", color = Pink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showContinueDialog = false }) {
                    Text("CANCEL", color = Muted)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("KAVACH", color = Pink, fontSize = 27.sp, fontWeight = FontWeight.Bold)

        Text(
            "YOUR INTERNSHIP SAFETY SHIELD",
            color = Muted,
            fontSize = 10.sp,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Stay Alert. Stay Protected.",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(5.dp))

        Text(
            "Check an internship opportunity before you trust it.",
            color = Muted,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardColor)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text(
                    "Internship Details",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(3.dp))

                Text(
                    "Enter the opportunity details for a better assessment.",
                    color = Muted,
                    fontSize = 11.sp
                )

                Spacer(Modifier.height(10.dp))

                FormTextField(
                    link,
                    {
                        link = it
                        error = ""
                        hasResult = false
                    },
                    "Internship URL *",
                    "https://example.com/internship",
                    !isLoading
                )

                if (isExtracting) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            Modifier.size(14.dp),
                            color = Pink,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Extracting website details…", color = Muted, fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    companyName,
                    { companyName = it; hasResult = false },
                    "Company Name",
                    "e.g. Microsoft",
                    !isLoading
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    internshipRole,
                    { internshipRole = it; hasResult = false },
                    "Internship Role",
                    "e.g. Data Analyst Intern",
                    !isLoading
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    stipend,
                    { stipend = it; hasResult = false },
                    "Stipend",
                    "e.g. ₹10,000 per month",
                    !isLoading
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    duration,
                    { duration = it; hasResult = false },
                    "Duration",
                    "e.g. 3 months",
                    !isLoading
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    location,
                    { location = it; hasResult = false },
                    "Location / Work Mode",
                    "e.g. Remote, Bhopal, Hybrid",
                    !isLoading
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    offerText,
                    { offerText = it; hasResult = false },
                    "Offer / Internship Description",
                    "Enter fees, selection process, responsibilities, etc.",
                    !isLoading,
                    singleLine = false,
                    minLines = 3
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    "Recruiter Information",
                    color = Pink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    recruiterName,
                    { recruiterName = it; hasResult = false },
                    "Recruiter Name",
                    "Enter recruiter name",
                    !isLoading
                )

                Spacer(Modifier.height(8.dp))

                FormTextField(
                    recruiterEmail,
                    { recruiterEmail = it; hasResult = false },
                    "Recruiter Email",
                    "example@company.com",
                    !isLoading
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    "* URL is required. Other details are optional.",
                    color = Muted,
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        keyboard?.hide()
                        focusManager.clearFocus()

                        val enteredLink = link.trim()
                        val uri = enteredLink.toUri()

                        if (enteredLink.isBlank()) {
                            error = "Please enter an internship URL."
                            return@Button
                        }

                        if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
                            error = "Please enter a valid HTTP or HTTPS URL."
                            return@Button
                        }

                        isLoading = true
                        isExtracting = true
                        error = ""
                        hasResult = false
                        actionMessage = ""

                        val manualCompany = companyName.trim()
                        val manualRole = internshipRole.trim()
                        val manualStipend = stipend.trim()
                        val manualDuration = duration.trim()
                        val manualLocation = location.trim()
                        val manualOffer = offerText.trim()
                        val manualRecruiter = recruiterName.trim()
                        val manualEmail = recruiterEmail.trim()

                        thread {
                            var extractConnection: HttpURLConnection? = null
                            var analyzeConnection: HttpURLConnection? = null

                            try {
                                extractConnection =
                                    URL(EXTRACT_URL).openConnection() as HttpURLConnection

                                extractConnection.requestMethod = "POST"
                                extractConnection.connectTimeout = 15000
                                extractConnection.readTimeout = 45000
                                extractConnection.doOutput = true
                                extractConnection.setRequestProperty(
                                    "Content-Type",
                                    "application/json"
                                )
                                extractConnection.setRequestProperty(
                                    "Accept",
                                    "application/json"
                                )

                                val extractBody = JSONObject().put("url", enteredLink)

                                extractConnection.outputStream.use {
                                    it.write(extractBody.toString().toByteArray(Charsets.UTF_8))
                                }

                                val extractStatus = extractConnection.responseCode
                                val extractStream = if (extractStatus in 200..299) {
                                    extractConnection.inputStream
                                } else {
                                    extractConnection.errorStream
                                }

                                val extractText = extractStream
                                    ?.bufferedReader()
                                    ?.use { it.readText() } ?: ""

                                if (extractStatus !in 200..299) {
                                    throw Exception(
                                        "Website extraction failed: HTTP $extractStatus"
                                    )
                                }

                                val extracted = JSONObject(extractText)

                                if (!extracted.optBoolean("success", false)) {
                                    throw Exception("Website details could not be extracted.")
                                }

                                fun choose(manual: String, key: String): String {
                                    if (manual.isNotBlank()) return manual

                                    return extracted.optString(key).takeUnless {
                                        it.isBlank() || it == "null"
                                    } ?: ""
                                }

                                val finalCompany = choose(manualCompany, "company_name")
                                val finalRole = choose(manualRole, "internship_role")
                                val finalStipend = choose(manualStipend, "stipend")
                                val finalDuration = choose(manualDuration, "duration")
                                val finalLocation = choose(manualLocation, "location")
                                val finalRecruiter = choose(manualRecruiter, "recruiter_name")
                                val finalEmail = choose(manualEmail, "recruiter_email")

                                val detailKeys = listOf(
                                    "skills",
                                    "eligibility",
                                    "responsibilities",
                                    "preferred_qualifications",
                                    "experience",
                                    "application_deadline",
                                    "application_process",
                                    "selection_process",
                                    "openings",
                                    "work_mode"
                                )

                                val finalOffer = buildString {
                                    if (manualOffer.isNotBlank()) append(manualOffer)

                                    fun add(label: String, value: String) {
                                        if (value.isNotBlank() && value != "null") {
                                            if (isNotEmpty()) append("\n\n")
                                            append("$label: $value")
                                        }
                                    }

                                    add("Website Description", extracted.optString("description"))
                                    add("Stipend", finalStipend)
                                    add("Duration", finalDuration)
                                    add("Location", finalLocation)

                                    detailKeys.forEach { key ->
                                        val value = extracted.optString(key)
                                        add(
                                            key.replace("_", " ")
                                                .replaceFirstChar { it.uppercase() },
                                            value
                                        )
                                    }
                                }

                                val emails = extracted.optJSONArray("contact_emails")
                                val numbers = extracted.optJSONArray("contact_numbers")

                                val contactInfo = buildString {
                                    if (emails != null && emails.length() > 0) {
                                        append("Contact Emails:\n")
                                        append(jsonArrayToLines(emails))
                                    }

                                    if (numbers != null && numbers.length() > 0) {
                                        if (isNotEmpty()) append("\n")
                                        append("Contact Numbers:\n")
                                        append(jsonArrayToLines(numbers))
                                    }
                                }

                                val recruiterDetails = buildString {
                                    if (finalRecruiter.isNotBlank()) {
                                        append("Recruiter Name: $finalRecruiter\n")
                                    }
                                    if (finalEmail.isNotBlank()) {
                                        append("Recruiter Email: $finalEmail")
                                    }
                                }

                                handler.post {
                                    isExtracting = false
                                }

                                analyzeConnection =
                                    URL(API_URL).openConnection() as HttpURLConnection

                                analyzeConnection.requestMethod = "POST"
                                analyzeConnection.connectTimeout = 15000
                                analyzeConnection.readTimeout = 45000
                                analyzeConnection.doOutput = true
                                analyzeConnection.setRequestProperty(
                                    "Content-Type",
                                    "application/json"
                                )
                                analyzeConnection.setRequestProperty(
                                    "Accept",
                                    "application/json"
                                )

                                val analyzeBody = JSONObject().apply {
                                    put("url", enteredLink)
                                    put("company_name", finalCompany)
                                    put("internship_role", finalRole)
                                    put("offer_text", finalOffer)
                                    put("recruiter_details", recruiterDetails)
                                    put("recruiter_name", finalRecruiter)
                                    put("recruiter_email", finalEmail)
                                    put("contact_info", contactInfo)
                                }

                                analyzeConnection.outputStream.use {
                                    it.write(analyzeBody.toString().toByteArray(Charsets.UTF_8))
                                }

                                val status = analyzeConnection.responseCode

                                val responseStream = if (status in 200..299) {
                                    analyzeConnection.inputStream
                                } else {
                                    analyzeConnection.errorStream
                                }

                                val responseText = responseStream
                                    ?.bufferedReader()
                                    ?.use { it.readText() } ?: ""

                                if (status !in 200..299) {
                                    throw Exception(
                                        "Analysis failed: HTTP $status - $responseText"
                                    )
                                }

                                val json = JSONObject(responseText)

                                val analysis = json.optJSONObject("risk_analysis")
                                    ?: throw Exception("Unexpected response from server.")

                                val newRiskLevel =
                                    analysis.optString("risk_level", "Not available")

                                val newRiskScore =
                                    analysis.optString("risk_score", "Not available")

                                val newRecommendation = analysis.optString(
                                    "recommendation",
                                    "No recommendation available."
                                )

                                val warningArray = analysis.optJSONArray("warnings")

                                val newWarnings =
                                    if (warningArray != null && warningArray.length() > 0) {
                                        (0 until warningArray.length()).joinToString("\n\n") {
                                            "• ${warningArray.optString(it)}"
                                        }
                                    } else {
                                        "No major warning signs detected."
                                    }

                                val companyVerification =
                                    json.optJSONObject("company_verification") ?: JSONObject()

                                val actions = json.optJSONObject("actionable_next_steps")

                                val newSafetyActions =
                                    jsonArrayToLines(actions?.optJSONArray("actions"))

                                val newSafetyAvoid =
                                    jsonArrayToLines(actions?.optJSONArray("avoid"))

                                val newSafetyPriority =
                                    actions?.optString("priority", "") ?: ""

                                handler.post {
                                    companyName = finalCompany
                                    internshipRole = finalRole
                                    stipend = finalStipend
                                    duration = finalDuration
                                    location = finalLocation
                                    recruiterName = finalRecruiter
                                    recruiterEmail = finalEmail

                                    if (offerText.isBlank()) {
                                        offerText = extracted.optString("description")
                                    }

                                    extractedDetails = extracted
                                    riskLevel = newRiskLevel
                                    riskScore = newRiskScore
                                    warnings = newWarnings
                                    verification = companyVerification.toString()
                                    recommendation = newRecommendation
                                    importantNote = analysis.optString("important_note", "")
                                    safetyActions = newSafetyActions
                                    safetyAvoid = newSafetyAvoid
                                    safetyPriority = newSafetyPriority
                                    scannedUrl = enteredLink
                                    hasResult = true
                                    isLoading = false
                                    isExtracting = false
                                }
                            } catch (e: Exception) {
                                handler.post {
                                    error =
                                        "Could not check this link.\n${e.message ?: "Please try again."}"
                                    isLoading = false
                                    isExtracting = false
                                }
                            } finally {
                                extractConnection?.disconnect()
                                analyzeConnection?.disconnect()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "SCAN OPPORTUNITY",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        if (error.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                error,
                color = Color(0xFFFF7777),
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (hasResult) {
            Spacer(Modifier.height(18.dp))

            ResultCard("Risk Assessment") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        Modifier
                            .weight(1f)
                            .background(SoftPurple, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text("Risk Level", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(7.dp))
                        Text(
                            riskLevel,
                            color = riskColor,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        Modifier
                            .weight(1f)
                            .background(SoftPurple, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text("Risk Score", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(7.dp))
                        Text(
                            "$riskScore / 100",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                SectionHeading("Warnings")
                Spacer(Modifier.height(8.dp))
                ResultText(warnings)
            }

            Spacer(Modifier.height(16.dp))

            ResultCard("Extracted Internship Details") {
                val fields = listOf(
                    "Company Name" to "company_name",
                    "Internship Role" to "internship_role",
                    "Description" to "description",
                    "Stipend" to "stipend",
                    "Duration" to "duration",
                    "Location" to "location",
                    "Work Mode" to "work_mode",
                    "Skills" to "skills",
                    "Eligibility" to "eligibility",
                    "Responsibilities" to "responsibilities",
                    "Preferred Qualifications" to "preferred_qualifications",
                    "Experience" to "experience",
                    "Application Deadline" to "application_deadline",
                    "Application URL" to "application_url",
                    "Application Process" to "application_process",
                    "Selection Process" to "selection_process",
                    "Openings" to "openings",
                    "Contact Emails" to "contact_emails",
                    "Contact Numbers" to "contact_numbers"
                )

                fields.forEach { (label, key) ->
                    val value = extractedDetails.opt(key)

                    val display = when (value) {
                        is JSONArray -> jsonArrayToLines(value)
                        null, JSONObject.NULL -> ""
                        else -> value.toString()
                    }

                    SectionHeading(label)
                    Spacer(Modifier.height(5.dp))
                    ResultText(display.ifBlank { "Not mentioned on webpage" })
                    Spacer(Modifier.height(12.dp))
                }

                Text(
                    "Source: ${extractedDetails.optString("source_url", scannedUrl)}",
                    color = Muted,
                    fontSize = 10.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            ResultCard("Company Verification") {
                val verificationObject = remember(verification) {
                    parseVerificationJson(verification)
                }

                val summary = verificationObject.optJSONObject("verification_summary")
                val publicSearch = verificationObject.optJSONObject("public_search")

                SectionHeading("Company Information")
                Spacer(Modifier.height(8.dp))

                VerificationInfoRow(
                    "Company Name",
                    verificationObject.optString("company_name").ifBlank { "Not provided" }
                )

                Spacer(Modifier.height(9.dp))

                VerificationInfoRow(
                    "Company Status",
                    summary?.optString("company_status", "Not available") ?: "Not available"
                )

                VerificationDivider()
                SectionHeading("Verification Sources")
                Spacer(Modifier.height(8.dp))

                VerificationInfoRow(
                    "Public Search Status",
                    publicSearch?.optString("search_status", "Not available") ?: "Not available"
                )

                Spacer(Modifier.height(9.dp))

                VerificationInfoRow(
                    "Public Search Message",
                    publicSearch?.optString("message", "Not available") ?: "Not available"
                )

                Spacer(Modifier.height(9.dp))

                VerificationInfoRow(
                    "Matching Public Profiles",
                    summary?.optString("matching_public_profiles", "0") ?: "0"
                )

                VerificationDivider()
                SectionHeading("Overall Status")
                Spacer(Modifier.height(8.dp))

                VerificationInfoRow(
                    "Overall Verification Status",
                    summary?.optString("overall_status", "Not available") ?: "Not available"
                )

                Spacer(Modifier.height(9.dp))

                VerificationInfoRow(
                    "Verification Message",
                    summary?.optString("final_message", "Not available") ?: "Not available"
                )

                Spacer(Modifier.height(9.dp))

                VerificationInfoRow(
                    "Issues Found",
                    jsonArrayToLines(summary?.optJSONArray("issues_found"))
                        .ifBlank { "No issues reported." }
                )

                Spacer(Modifier.height(9.dp))

                VerificationInfoRow(
                    "Missing Information",
                    jsonArrayToLines(verificationObject.optJSONArray("missing_information"))
                        .ifBlank { "No missing information reported." }
                )

                Spacer(Modifier.height(12.dp))

                ResultText(
                    verificationObject.optString(
                        "note",
                        "These checks are preliminary. Company and recruiter authenticity have not been independently established."
                    )
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "UNVERIFIED or NOT_CONFIRMED does not prove fraud. Public search matches are possible leads, not proof of identity.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            ResultCard("Recommendation") {
                ResultText(recommendation)
            }

            Spacer(Modifier.height(16.dp))

            ResultCard("Safety Actions") {
                if (safetyPriority.isNotBlank()) {
                    Text(
                        "Priority: $safetyPriority",
                        color = Pink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(12.dp))
                }

                SectionHeading("Recommended Actions")
                Spacer(Modifier.height(8.dp))
                ResultText(safetyActions.ifBlank { "No additional actions were returned." })

                Spacer(Modifier.height(16.dp))

                SectionHeading("Avoid")
                Spacer(Modifier.height(8.dp))
                ResultText(safetyAvoid.ifBlank { "No avoid-list items were returned." })
            }

            if (importantNote.isNotBlank()) {
                Spacer(Modifier.height(16.dp))

                ResultCard("Important Note") {
                    ResultText(importantNote)
                }
            }

            Spacer(Modifier.height(18.dp))

            ResultCard("What would you like to do?") {
                Text(
                    "Review the risk information before deciding whether to visit the original link.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )

                Spacer(Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        hasResult = false
                        showContinueDialog = false
                        actionMessage = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Pink)
                ) {
                    Text("GO BACK", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = {
                        actionMessage = ""
                        showContinueDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) {
                    Text(
                        "CONTINUE AT OWN RISK",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (actionMessage.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(actionMessage, color = Color(0xFFFF7777), fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                "A LOW risk score does not guarantee that an opportunity is safe.",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "YOUR SAFETY MATTERS",
            color = Pink,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Never pay registration fees or share OTPs for an internship.",
            color = Muted,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(20.dp))

        Text(
            "KAVACH AI  •  Internship Fraud Awareness",
            color = Muted,
            fontSize = 10.sp
        )

        Spacer(Modifier.height(15.dp))
    }
}

@Composable
fun VerificationInfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        Text(value, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
fun VerificationDivider() {
    Spacer(Modifier.height(13.dp))
    HorizontalDivider(color = SoftPurple, thickness = 1.dp)
    Spacer(Modifier.height(13.dp))
}

@Composable
fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (singleLine) 54.dp else 76.dp),
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, fontSize = 11.sp) },
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Pink,
            unfocusedBorderColor = Muted,
            focusedLabelColor = Pink,
            unfocusedLabelColor = Muted,
            focusedPlaceholderColor = Muted,
            unfocusedPlaceholderColor = Muted,
            cursorColor = Pink
        )
    )
}

@Composable
fun ResultCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardColor)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun SectionHeading(text: String) {
    Text(
        text,
        color = Pink,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
fun ResultText(text: String) {
    Text(
        text,
        color = Color.White,
        fontSize = 13.sp,
        lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth()
    )
}