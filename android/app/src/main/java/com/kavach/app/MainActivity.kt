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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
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

    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        ?.trim() ?: return null

    if (sharedText.isBlank()) return null

    val urlPattern = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    val extractedUrl = urlPattern.find(sharedText)
        ?.value
        ?.trimEnd('.', ',', ')', ']', '}', '!', '?')
        ?: ""

    fun getValue(vararg labels: String): String {
        val alternatives = labels.joinToString("|") {
            Regex.escape(it)
        }

        val pattern = Regex(
            "^\\s*($alternatives)\\s*[:：-]\\s*(.+?)\\s*$",
            RegexOption.IGNORE_CASE
        )

        return sharedText.lineSequence()
            .mapNotNull { pattern.find(it)?.groupValues?.get(2)?.trim() }
            .firstOrNull { it.isNotBlank() }
            ?: ""
    }

    val company = getValue("Company Name", "Company", "Organization", "Employer")
    val role = getValue("Internship Role", "Job Title", "Position", "Role", "Title")
    val stipend = getValue("Stipend", "Salary", "Pay", "Compensation")
    val duration = getValue("Internship Duration", "Duration", "Period", "Tenure")
    val location = getValue("Location", "Work Mode", "Work Location", "Place")
    val recruiterName = getValue("Recruiter Name", "Recruiter", "Contact Person", "Hiring Manager")
    val recruiterEmail = getValue("Recruiter Email", "Contact Email", "Email Address", "Email")

    val recognizedLabels = listOf(
        "Company Name", "Company", "Organization", "Employer",
        "Internship Role", "Job Title", "Position", "Role", "Title",
        "Stipend", "Salary", "Pay", "Compensation",
        "Internship Duration", "Duration", "Period", "Tenure",
        "Location", "Work Mode", "Work Location", "Place",
        "Recruiter Name", "Recruiter", "Contact Person",
        "Hiring Manager", "Recruiter Email", "Contact Email",
        "Email Address", "Email"
    )

    val labelPattern = Regex(
        "^\\s*(${recognizedLabels.joinToString("|") { Regex.escape(it) }})\\s*[:：-]",
        RegexOption.IGNORE_CASE
    )

    val description = sharedText.lineSequence()
        .filter { line ->
            line.isNotBlank() &&
                    !urlPattern.containsMatchIn(line) &&
                    !labelPattern.containsMatchIn(line)
        }
        .joinToString("\n")
        .trim()

    return SharedInternshipData(
        url = extractedUrl,
        company = company,
        role = role,
        stipend = stipend,
        duration = duration,
        location = location,
        description = description,
        recruiterName = recruiterName,
        recruiterEmail = recruiterEmail
    )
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
            NavigationBar(
                containerColor = CardColor,
                contentColor = Color.White
            ) {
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedScreen) {
                "SCAN" -> KavachHome(
                    sharedData = sharedData,
                    onSharedDataConsumed = onSharedDataConsumed
                )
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
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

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

    var hasResult by remember { mutableStateOf(false) }

    var scannedUrl by remember { mutableStateOf("") }
    var showContinueDialog by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf("") }

    LaunchedEffect(sharedData) {
        sharedData?.let { data ->

            if (data.url.isNotBlank()) link = data.url

            if (data.company.isNotBlank() && companyName.isBlank()) companyName = data.company
            if (data.role.isNotBlank() && internshipRole.isBlank()) internshipRole = data.role
            if (data.stipend.isNotBlank() && stipend.isBlank()) stipend = data.stipend
            if (data.duration.isNotBlank() && duration.isBlank()) duration = data.duration
            if (data.location.isNotBlank() && location.isBlank()) location = data.location
            if (data.description.isNotBlank() && offerText.isBlank()) offerText = data.description
            if (data.recruiterName.isNotBlank() && recruiterName.isBlank()) recruiterName = data.recruiterName
            if (data.recruiterEmail.isNotBlank() && recruiterEmail.isBlank()) recruiterEmail = data.recruiterEmail

            error = ""
            hasResult = false
            scannedUrl = ""
            actionMessage = ""

            val sharedUrl = data.url.trim()

            if (sharedUrl.isNotBlank()) {
                isExtracting = true

                thread {
                    var connection: HttpURLConnection? = null

                    try {
                        connection = URL(EXTRACT_URL).openConnection() as HttpURLConnection

                        connection.requestMethod = "POST"
                        connection.connectTimeout = 15000
                        connection.readTimeout = 30000
                        connection.doOutput = true

                        connection.setRequestProperty("Content-Type", "application/json")
                        connection.setRequestProperty("Accept", "application/json")

                        val requestBody = JSONObject().apply {
                            put("url", sharedUrl)
                        }

                        connection.outputStream.use {
                            it.write(requestBody.toString().toByteArray(Charsets.UTF_8))
                        }

                        val statusCode = connection.responseCode

                        val responseStream =
                            if (statusCode in 200..299) connection.inputStream
                            else connection.errorStream

                        val responseText = responseStream?.bufferedReader()?.use {
                            it.readText()
                        } ?: ""

                        if (statusCode !in 200..299) {
                            throw Exception("HTTP $statusCode")
                        }

                        val result = JSONObject(responseText)

                        if (!result.optBoolean("success", false)) {
                            throw Exception("Website extraction was unsuccessful.")
                        }

                        mainHandler.post {
                            if (link.trim() == sharedUrl) {
                                if (companyName.isBlank()) {
                                    companyName = result.optString("company_name")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (internshipRole.isBlank()) {
                                    internshipRole = result.optString("internship_role")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (stipend.isBlank()) {
                                    stipend = result.optString("stipend")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (duration.isBlank()) {
                                    duration = result.optString("duration")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (location.isBlank()) {
                                    location = result.optString("location")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (offerText.isBlank()) {
                                    offerText = result.optString("description")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (recruiterName.isBlank()) {
                                    recruiterName = result.optString("recruiter_name")
                                        .takeUnless { it == "null" } ?: ""
                                }

                                if (recruiterEmail.isBlank()) {
                                    recruiterEmail = result.optString("recruiter_email")
                                        .takeUnless { it == "null" } ?: ""
                                }
                            }
                        }

                    } catch (_: Exception) {
                        mainHandler.post {
                            if (link.trim() == sharedUrl) {
                                error = "Some website details could not be extracted. You can enter them manually."
                            }
                        }
                    } finally {
                        connection?.disconnect()
                        mainHandler.post {
                            if (link.trim() == sharedUrl) {
                                isExtracting = false
                            }
                        }
                    }
                }
            }

            onSharedDataConsumed()
        }
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val riskColor = when (riskLevel.trim().uppercase()) {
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
                    "KAVACH cannot guarantee that this internship link is safe. " +
                            "Opening it may expose you to fraudulent websites or requests " +
                            "for personal information. Continue only if you understand the risk.",
                    color = Muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showContinueDialog = false

                        val parsedUri = scannedUrl.trim().toUri()
                        val scheme = parsedUri.scheme?.lowercase()

                        val isValidUrl =
                            (scheme == "http" || scheme == "https") &&
                                    !parsedUri.host.isNullOrBlank()

                        if (!isValidUrl) {
                            actionMessage = "The scanned URL is invalid. It cannot be opened."
                        } else {
                            try {
                                val openIntent = Intent(Intent.ACTION_VIEW, parsedUri)
                                context.startActivity(openIntent)
                            } catch (_: ActivityNotFoundException) {
                                actionMessage = "No browser app was found to open this link."
                            } catch (_: Exception) {
                                actionMessage = "Unable to open this link. Please try again."
                            }
                        }
                    }
                ) {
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

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            "Stay Alert. Stay Protected.",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            "Check an internship opportunity before you trust it.",
            color = Muted,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    "Internship Details",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    "Enter the opportunity details for a better assessment.",
                    color = Muted,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                FormTextField(link, {
                    link = it
                    error = ""
                    hasResult = false
                    scannedUrl = ""
                }, "Internship URL *", "https://example.com/internship", !isLoading && !isExtracting)

                if (isExtracting) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = Pink,
                            strokeWidth = 2.dp
                        )
                        Text(
                            "Extracting available website details…",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(companyName, {
                    companyName = it
                    hasResult = false
                }, "Company Name", "e.g. Microsoft", !isLoading)

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(internshipRole, {
                    internshipRole = it
                    hasResult = false
                }, "Internship Role", "e.g. Data Analyst Intern", !isLoading)

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(stipend, {
                    stipend = it
                    hasResult = false
                }, "Stipend", "e.g. ₹10,000 per month", !isLoading)

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(duration, {
                    duration = it
                    hasResult = false
                }, "Duration", "e.g. 3 months", !isLoading)

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(location, {
                    location = it
                    hasResult = false
                }, "Location / Work Mode", "e.g. Remote, Bhopal, Hybrid", !isLoading)

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(
                    offerText,
                    {
                        offerText = it
                        hasResult = false
                    },
                    "Offer / Internship Description",
                    "Enter fees, selection process, responsibilities, etc.",
                    !isLoading,
                    singleLine = false,
                    minLines = 3
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Recruiter Information",
                    color = Pink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(recruiterName, {
                    recruiterName = it
                    hasResult = false
                }, "Recruiter Name", "Enter recruiter name", !isLoading)

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(recruiterEmail, {
                    recruiterEmail = it
                    hasResult = false
                }, "Recruiter Email", "example@company.com", !isLoading)

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    "* URL is required. Other details are optional.",
                    color = Muted,
                    fontSize = 10.sp
                )

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (isExtracting) {
                            error = "Please wait until website extraction is complete."
                            return@Button
                        }

                        keyboardController?.hide()
                        focusManager.clearFocus()

                        if (link.isBlank()) {
                            error = "Please enter an internship URL."
                            hasResult = false
                        } else {
                            isLoading = true
                            error = ""
                            actionMessage = ""
                            hasResult = false
                            scannedUrl = ""

                            val enteredLink = link.trim()
                            val enteredCompany = companyName.trim()
                            val enteredRole = internshipRole.trim()
                            val enteredStipend = stipend.trim()
                            val enteredDuration = duration.trim()
                            val enteredLocation = location.trim()
                            val enteredOffer = offerText.trim()
                            val enteredRecruiter = recruiterName.trim()
                            val enteredEmail = recruiterEmail.trim()

                            thread {
                                var connection: HttpURLConnection? = null

                                try {
                                    connection = URL(API_URL).openConnection() as HttpURLConnection

                                    connection.requestMethod = "POST"
                                    connection.connectTimeout = 15000
                                    connection.readTimeout = 30000
                                    connection.doOutput = true

                                    connection.setRequestProperty("Content-Type", "application/json")
                                    connection.setRequestProperty("Accept", "application/json")

                                    val recruiterDetails = buildString {
                                        if (enteredRecruiter.isNotBlank()) {
                                            append("Recruiter Name: $enteredRecruiter\n")
                                        }
                                        if (enteredEmail.isNotBlank()) {
                                            append("Recruiter Email: $enteredEmail")
                                        }
                                    }

                                    val requestBody = JSONObject().apply {
                                        put("url", enteredLink)
                                        put("company_name", enteredCompany)
                                        put("internship_role", enteredRole)
                                        put("stipend", enteredStipend)
                                        put("duration", enteredDuration)
                                        put("location", enteredLocation)
                                        put("offer_text", enteredOffer)
                                        put("recruiter_details", recruiterDetails)
                                        put("recruiter_name", enteredRecruiter)
                                        put("recruiter_email", enteredEmail)
                                        put("contact_info", "")
                                    }

                                    connection.outputStream.use {
                                        it.write(requestBody.toString().toByteArray(Charsets.UTF_8))
                                    }

                                    val statusCode = connection.responseCode

                                    val responseStream =
                                        if (statusCode in 200..299) connection.inputStream
                                        else connection.errorStream

                                    val responseText = responseStream?.bufferedReader()?.use {
                                        it.readText()
                                    } ?: ""

                                    if (statusCode !in 200..299) {
                                        throw Exception("Server returned HTTP $statusCode: $responseText")
                                    }

                                    val json = JSONObject(responseText)

                                    val analysis = json.optJSONObject("risk_analysis")
                                        ?: throw Exception("Unexpected response from server.")

                                    val newRiskLevel = analysis.optString("risk_level", "Not available")
                                    val newRiskScore = analysis.optString("risk_score", "Not available")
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

                                    val newImportantNote = analysis.optString("important_note", "")

                                    val companyVerification = json.optJSONObject("company_verification")
                                        ?: JSONObject()

                                    val newVerification = companyVerification.toString()

                                    val actionableNextSteps = json.optJSONObject("actionable_next_steps")
                                    val actionsArray = actionableNextSteps?.optJSONArray("actions")
                                    val avoidArray = actionableNextSteps?.optJSONArray("avoid")

                                    val newSafetyActions = jsonArrayToLines(actionsArray)
                                    val newSafetyAvoid = jsonArrayToLines(avoidArray)

                                    val newSafetyPriority = actionableNextSteps?.optString(
                                        "priority",
                                        ""
                                    ) ?: ""

                                    mainHandler.post {
                                        riskLevel = newRiskLevel
                                        riskScore = newRiskScore
                                        warnings = newWarnings
                                        verification = newVerification
                                        recommendation = newRecommendation
                                        importantNote = newImportantNote

                                        safetyActions = newSafetyActions
                                        safetyAvoid = newSafetyAvoid
                                        safetyPriority = newSafetyPriority

                                        scannedUrl = enteredLink
                                        hasResult = true
                                        isLoading = false
                                    }
                                } catch (e: Exception) {
                                    mainHandler.post {
                                        error = "Could not check this link.\n${e.message ?: "Please try again."}"
                                        isLoading = false
                                    }
                                } finally {
                                    connection?.disconnect()
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    enabled = !isLoading && !isExtracting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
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

        if (error.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                error,
                color = Color(0xFFFF7777),
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (hasResult) {
            Spacer(modifier = Modifier.height(18.dp))

            ResultCard("Risk Assessment") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(SoftPurple, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text("Risk Level", color = Muted, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            riskLevel,
                            color = riskColor,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(SoftPurple, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text("Risk Score", color = Muted, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            "$riskScore / 100",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                SectionHeading("Warnings")
                Spacer(modifier = Modifier.height(8.dp))
                ResultText(warnings)
            }

            Spacer(modifier = Modifier.height(16.dp))

            ResultCard("Company and Recruiter Verification") {
                val verificationObject = remember(verification) {
                    try {
                        if (verification.isNotBlank()) JSONObject(verification)
                        else JSONObject()
                    } catch (_: Exception) {
                        JSONObject()
                    }
                }

                val summary = verificationObject.optJSONObject("verification_summary")
                val emailCheck = verificationObject.optJSONObject("email_domain_check")
                val identityCheck = verificationObject.optJSONObject("recruiter_identity_check")
                val publicSearch = verificationObject.optJSONObject("public_search")

                SectionHeading("Company Information")
                Spacer(modifier = Modifier.height(8.dp))

                VerificationInfoRow(
                    "Company Name",
                    verificationObject.optString("company_name").takeIf {
                        it.isNotBlank() && it != "null"
                    } ?: "Not provided"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Company Status",
                    summary?.optString("company_status", "Not available")
                        ?: "Not available"
                )

                VerificationDivider()
                SectionHeading("Recruiter Information")
                Spacer(modifier = Modifier.height(8.dp))

                VerificationInfoRow(
                    "Recruiter Status",
                    summary?.optString("recruiter_status", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Recruiter Details",
                    verificationObject.optString("recruiter_verification")
                        .takeIf { it.isNotBlank() && it != "null" }
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Email Domain Status",
                    emailCheck?.optString("status", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Email Domain",
                    emailCheck?.optString("email_domain").let {
                        if (it.isNullOrBlank() || it == "null") "Not provided" else it
                    }
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Email Check Message",
                    emailCheck?.optString("message", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Recruiter Identity Check",
                    identityCheck?.optString("message", "Not available")
                        ?: "Not available"
                )

                VerificationDivider()
                SectionHeading("Verification Sources")
                Spacer(modifier = Modifier.height(8.dp))

                VerificationInfoRow(
                    "Public Search Status",
                    publicSearch?.optString("search_status", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Public Search Message",
                    publicSearch?.optString("message", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Matching Public Profiles",
                    summary?.optString("matching_public_profiles", "0")
                        ?: "0"
                )

                VerificationDivider()
                SectionHeading("Overall Status")
                Spacer(modifier = Modifier.height(8.dp))

                VerificationInfoRow(
                    "Overall Verification Status",
                    summary?.optString("overall_status", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Verification Message",
                    summary?.optString("final_message", "Not available")
                        ?: "Not available"
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Issues Found",
                    jsonArrayToLines(summary?.optJSONArray("issues_found"))
                        .ifBlank { "No issues were reported by the verification checks." }
                )

                Spacer(modifier = Modifier.height(9.dp))

                VerificationInfoRow(
                    "Missing Information",
                    jsonArrayToLines(verificationObject.optJSONArray("missing_information"))
                        .ifBlank { "No missing information was reported." }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    verificationObject.optString(
                        "note",
                        "These checks are preliminary. Company and recruiter authenticity have not been independently established."
                    ),
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "UNVERIFIED or NOT_CONFIRMED does not prove that a company or recruiter is fraudulent. Public search matches are only possible leads, not proof of identity.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ResultCard("Recommendation") {
                ResultText(recommendation)
            }

            Spacer(modifier = Modifier.height(16.dp))

            ResultCard("Safety Actions") {
                if (safetyPriority.isNotBlank()) {
                    Text(
                        "Priority: $safetyPriority",
                        color = Pink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                SectionHeading("Recommended Actions")
                Spacer(modifier = Modifier.height(8.dp))

                if (safetyActions.isNotBlank()) {
                    ResultText(safetyActions)
                } else {
                    ResultText("No additional actions were returned by the backend.")
                }

                Spacer(modifier = Modifier.height(16.dp))
                SectionHeading("Avoid")
                Spacer(modifier = Modifier.height(8.dp))

                if (safetyAvoid.isNotBlank()) {
                    ResultText(safetyAvoid)
                } else {
                    ResultText("No avoid-list items were returned by the backend.")
                }
            }

            if (importantNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                ResultCard("Important Note") {
                    ResultText(importantNote)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            ResultCard("What would you like to do?") {
                Text(
                    "Review the risk information before deciding whether to visit the original link.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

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

                Spacer(modifier = Modifier.height(10.dp))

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
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        actionMessage,
                        color = Color(0xFFFF7777),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                "A LOW risk score does not guarantee that an opportunity is safe.",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("YOUR SAFETY MATTERS", color = Pink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Never pay registration fees or share OTPs for an internship.",
            color = Muted,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text("KAVACH AI  •  Internship Fraud Awareness", color = Muted, fontSize = 10.sp)
        Spacer(modifier = Modifier.height(15.dp))
    }
}

private fun jsonArrayToLines(array: JSONArray?): String {
    if (array == null || array.length() == 0) return ""

    return (0 until array.length()).joinToString("\n\n") { index ->
        "${index + 1}. ${array.optString(index)}"
    }
}

@Composable
fun VerificationInfoRow(
    label: String,
    value: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            color = Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            value,
            color = Color.White,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}

@Composable
fun VerificationDivider() {
    Spacer(modifier = Modifier.height(13.dp))

    HorizontalDivider(
        color = SoftPurple,
        thickness = 1.dp
    )

    Spacer(modifier = Modifier.height(13.dp))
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Text(
                title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))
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