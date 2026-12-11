
package com.kavach.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private val HistoryBackground = Color(0xFF100B18)
private val HistoryCard = Color(0xFF21172B)
private val HistoryPink = Color(0xFFE85AAE)
private val HistoryPurple = Color(0xFF9B72E8)

private const val HISTORY_API_URL = "http://127.0.0.1:8000/history"

data class ScanHistoryItem(
    val id: Int,
    val company: String,
    val role: String,
    val score: Int,
    val risk: String
)

@Composable
fun HistoryScreen() {

    var history by remember { mutableStateOf<List<ScanHistoryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }

    var selectedScanId by remember { mutableStateOf<Int?>(null) }

    if (selectedScanId != null) {
        ScanDetailScreen(
            scanId = selectedScanId!!,
            onBack = { selectedScanId = null }
        )
        return
    }

    LaunchedEffect(refreshKey) {

        isLoading = true
        error = ""

        thread {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(HISTORY_API_URL)
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.setRequestProperty("Accept", "application/json")

                val statusCode = connection.responseCode

                val stream = if (statusCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val response = stream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""

                if (statusCode !in 200..299) {
                    throw Exception("Server error: HTTP $statusCode")
                }

                val json = JSONObject(response)
                val array = json.optJSONArray("history")

                val loadedHistory = mutableListOf<ScanHistoryItem>()

                if (array != null) {
                    for (i in 0 until array.length()) {

                        val item = array.optJSONObject(i) ?: continue

                        loadedHistory.add(
                            ScanHistoryItem(
                                id = item.optInt("id"),
                                company = item.optString(
                                    "company_name",
                                    "Unknown Company"
                                ).ifBlank { "Unknown Company" },

                                role = item.optString(
                                    "internship_role",
                                    "Role not provided"
                                ).ifBlank { "Role not provided" },

                                score = item.optInt("risk_score", 0),

                                risk = item.optString(
                                    "risk_level",
                                    "UNKNOWN"
                                ).uppercase()
                            )
                        )
                    }
                }

                android.os.Handler(
                    android.os.Looper.getMainLooper()
                ).post {
                    history = loadedHistory
                    isLoading = false
                }

            } catch (e: Exception) {

                android.os.Handler(
                    android.os.Looper.getMainLooper()
                ).post {
                    error = "Could not load scan history. Please try again."
                    isLoading = false
                }

            } finally {
                connection?.disconnect()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HistoryBackground)
            .padding(20.dp)
    ) {

        Text(
            text = "KAVACH",
            color = HistoryPink,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Scan History",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Your previous internship checks",
            color = Color.LightGray,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = "RECENT SCANS",
                color = HistoryPurple,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            TextButton(
                onClick = { refreshKey++ },
                enabled = !isLoading
            ) {
                Text("Refresh", color = HistoryPink)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {

            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = HistoryPink)
                }
            }

            error.isNotEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(error, color = Color(0xFFFF7777))

                    TextButton(onClick = { refreshKey++ }) {
                        Text("Try Again", color = HistoryPink)
                    }
                }
            }

            history.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No scans found yet.",
                        color = Color.LightGray
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(history, key = { it.id }) { item ->
                        HistoryCardItem(item) {
                            selectedScanId = item.id
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryCardItem(
    item: ScanHistoryItem,
    onClick: () -> Unit
) {

    val riskColor = when (item.risk) {
        "HIGH" -> Color(0xFFFF5B70)
        "MEDIUM" -> Color(0xFFFFB74D)
        "LOW" -> Color(0xFF55D6A0)
        else -> Color.LightGray
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = HistoryCard
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = item.company,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = item.risk,
                    color = riskColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.role,
                color = Color.LightGray,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Risk Score",
                color = Color.Gray,
                fontSize = 12.sp
            )

            Text(
                text = "${item.score}/100",
                color = riskColor,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Text(
                    text = "Scan ID: #${item.id}",
                    color = Color.Gray,
                    fontSize = 11.sp
                )

                Text(
                    text = "VIEW DETAILS →",
                    color = HistoryPink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ScanDetailScreen(
    scanId: Int,
    onBack: () -> Unit
) {

    var isLoading by remember(scanId) { mutableStateOf(true) }
    var error by remember(scanId) { mutableStateOf("") }
    var scanData by remember(scanId) { mutableStateOf<JSONObject?>(null) }

    LaunchedEffect(scanId) {

        isLoading = true
        error = ""

        thread {
            var connection: HttpURLConnection? = null

            try {

                connection = URL("$HISTORY_API_URL/$scanId")
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.setRequestProperty("Accept", "application/json")

                val statusCode = connection.responseCode

                val stream = if (statusCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val response = stream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""

                if (statusCode !in 200..299) {
                    throw Exception("Server returned HTTP $statusCode")
                }

                val json = JSONObject(response)

                android.os.Handler(
                    android.os.Looper.getMainLooper()
                ).post {
                    scanData = json
                    isLoading = false
                }

            } catch (e: Exception) {

                android.os.Handler(
                    android.os.Looper.getMainLooper()
                ).post {
                    error = "Could not load scan details. ${e.message ?: ""}"
                    isLoading = false
                }

            } finally {
                connection?.disconnect()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HistoryBackground)
            .padding(20.dp)
    ) {

        TextButton(onClick = onBack) {
            Text("← Back to History", color = HistoryPink)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            "Scan Details",
            color = Color.White,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Scan ID: #$scanId",
            color = Color.LightGray,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        when {

            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = HistoryPink)
                }
            }

            error.isNotEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {

                    Text(error, color = Color(0xFFFF7777))

                    TextButton(onClick = onBack) {
                        Text("Back to History", color = HistoryPink)
                    }
                }
            }

            scanData != null -> {

                val data = scanData!!

                // Backend response ke nested sections
                val riskData = data.optJSONObject("risk_analysis")
                    ?: JSONObject()

                val internshipData = data.optJSONObject("internship_details")
                    ?: JSONObject()

                val scanDetails = data.optJSONObject("scan_details")
                    ?: JSONObject()

                val verificationData = data.optJSONObject("company_verification")
                    ?: JSONObject()

                val risk = riskData.optString(
                    "risk_level", "UNKNOWN"
                ).uppercase()

                val score = riskData.optInt("risk_score", 0)

                val riskColor = when (risk) {
                    "HIGH" -> Color(0xFFFF5B70)
                    "MEDIUM" -> Color(0xFFFFB74D)
                    "LOW" -> Color(0xFF55D6A0)
                    else -> Color.LightGray
                }

                val warnings = jsonValue(riskData, "warnings")

                val recommendation = riskData.optString(
                    "recommendation",
                    "Recommendation not available."
                )

                val company = internshipData.optString(
                    "company_name", "Unknown Company"
                )

                val role = internshipData.optString(
                    "internship_role", "Not provided"
                )

                val url = internshipData.optString(
                    "internship_url", "Not available"
                )

                val scannedAt = scanDetails.optString(
                    "scanned_at", "Not available"
                )

                val offerDescription = internshipData.optString(
                    "offer_description", ""
                )

                val recruiterDetails = internshipData.optString(
                    "recruiter_details", ""
                )

                val verification = if (verificationData.length() > 0) {
                    verificationData.toString(2)
                } else {
                    "Verification information not available."
                }

                val nextSteps = data.optJSONObject(
                    "actionable_next_steps"
                )?.toString(2) ?: "No additional safety steps available."

                val disclaimer = data.optString(
                    "important_disclaimer", ""
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    item {
                        DetailCard("Internship Information") {
                            DetailText("Company", company)
                            DetailText("Role", role)
                            DetailText("URL", url)
                            DetailText("Date Scanned", scannedAt)

                            if (offerDescription.isNotBlank()) {
                                DetailText("Offer Description", offerDescription)
                            }

                            if (recruiterDetails.isNotBlank()) {
                                DetailText("Recruiter Details", recruiterDetails)
                            }
                        }
                    }

                    item {
                        DetailCard("Risk Assessment") {
                            Text(
                                risk,
                                color = riskColor,
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                "Risk Score: $score / 100",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    item {
                        DetailCard("Warnings") {
                            Text(
                                warnings,
                                color = Color.White,
                                fontSize = 13.sp,
                                lineHeight = 21.sp
                            )
                        }
                    }

                    item {
                        DetailCard("Company & Recruiter Verification") {
                            Text(
                                verification,
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }

                    item {
                        DetailCard("Recommendation") {
                            Text(
                                recommendation,
                                color = Color.White,
                                fontSize = 13.sp,
                                lineHeight = 21.sp
                            )
                        }
                    }

                    item {
                        DetailCard("Safety Actions") {
                            Text(
                                nextSteps,
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }

                    if (disclaimer.isNotBlank()) {
                        item {
                            DetailCard("Important Disclaimer") {
                                Text(
                                    disclaimer,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    lineHeight = 21.sp
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            "A LOW risk score does not guarantee that an opportunity is safe.",
                            color = Color.LightGray,
                            fontSize = 12.sp
                        )

                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

private fun jsonValue(
    data: JSONObject,
    vararg keys: String
): String {

    for (key in keys) {

        if (!data.has(key) || data.isNull(key)) continue

        return when (val value = data.opt(key)) {

            is JSONObject -> value.toString(2)

            is JSONArray -> {
                if (value.length() == 0) {
                    "No information available."
                } else {
                    (0 until value.length()).joinToString("\n\n") {
                        "• ${value.optString(it)}"
                    }
                }
            }

            else -> value.toString().ifBlank {
                "No information available."
            }
        }
    }

    return "No information available."
}

@Composable
fun DetailCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = HistoryCard
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                title,
                color = HistoryPink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            content()
        }
    }
}

@Composable
fun DetailText(
    label: String,
    value: String
) {

    Column(
        modifier = Modifier.padding(bottom = 12.dp)
    ) {

        Text(
            label,
            color = HistoryPurple,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            value,
            color = Color.White,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}
