package com.reader.recallcheck

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Fictional test data only.
private data class Medicine(val name: String, val maker: String, val batch: String, val alert: Boolean)

private val medicines = mutableStateListOf<Medicine>()

private val starterMedicines = listOf(
    Medicine("Demo Paracetamol", "Sample Pharma A", "RC-DEMO-001", true),
    Medicine("Demo Cetirizine", "Sample Pharma B", "RC-DEMO-002", false),
    Medicine("Demo Amoxicillin", "Sample Pharma C", "RC-DEMO-003", true)
)

private fun clean(s: String) = s.uppercase().filter { it.isLetterOrDigit() }

private fun expiry(text: String) =
    Regex("(?i)(?:EXP|EXPIRY|EXPIRES|USE BEFORE|USE BY)\\s*[:.-]?\\s*((?:\\d{1,2}[/-])?\\d{1,2}[/-]\\d{2,4}|[A-Z]{3,9}\\s*[-/]?\\s*\\d{4})")
        .find(text)?.groupValues?.get(1) ?: "Not detected"

/** Builds the report text used on screen, in history and in the PDF. */
private fun check(text: String, source: String): String {
    val found = medicines.filter {
        val chars = clean(it.batch).toList()
        chars.isNotEmpty() && Regex(
            "(?<![A-Z0-9])" + chars.joinToString("[\\s-]*") + "(?![A-Z0-9]|-[A-Z0-9])"
        ).containsMatchIn(text.uppercase())
    }
    val m = found.firstOrNull { it.alert } ?: found.firstOrNull()
    val status = when {
        m == null -> "No matching demo batch"
        m.alert -> "DEMO RECALL ALERT"
        else -> "No alert in demo data"
    }
    val date = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
    return listOf(
        status,
        "Medicine: ${m?.name ?: "Not identified"}",
        "Manufacturer: ${m?.maker ?: "Not identified"}",
        "Batch: ${m?.batch ?: "Not identified"}",
        "Expiry: ${expiry(text)}",
        "Source: $source, $date",
        "Text: $text"
    ).joinToString("\n")
}

private fun loadMedicines(c: Context) {
    val saved = c.getSharedPreferences("offline_db", 0).getString("records", null)
    medicines.clear()
    if (saved == null) { medicines.addAll(starterMedicines); return }
    val a = JSONArray(saved)
    for (i in 0 until a.length()) a.getJSONObject(i).let {
        medicines.add(Medicine(it.getString("name"), it.getString("maker"), it.getString("batch"), it.getBoolean("alert")))
    }
}

private fun saveMedicines(c: Context) {
    val a = JSONArray()
    medicines.forEach {
        a.put(JSONObject().put("name", it.name).put("maker", it.maker).put("batch", it.batch).put("alert", it.alert))
    }
    c.getSharedPreferences("offline_db", 0).edit().putString("records", a.toString()).apply()
}

private fun loadHistory(c: Context): List<String> {
    val saved = c.getSharedPreferences("recallcheck_reports", 0).getString("entries", "[]")
    val array = JSONArray(saved)
    return List(array.length()) { array.getString(it) }
}

private fun saveHistory(c: Context, list: List<String>) {
    c.getSharedPreferences("recallcheck_reports", 0).edit()
        .putString("entries", JSONArray(list).toString()).apply()
}

private fun writePdf(c: Context, uri: android.net.Uri, report: String) {
    try {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val canvas = page.canvas
        fun write(text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
            paint.textSize = size
            paint.color = color
            paint.isFakeBoldText = bold
            canvas.drawText(text, x, y, paint)
        }
        val navy = android.graphics.Color.rgb(7, 59, 134)
        val grey = android.graphics.Color.GRAY
        paint.color = navy
        canvas.drawRect(0f, 0f, 595f, 110f, paint)
        write("RecallCheck", 40f, 55f, 28f, android.graphics.Color.WHITE, true)
        write("Medicine Verification Report", 40f, 82f, 14f, android.graphics.Color.WHITE)
        write(report.lines().first().uppercase(), 40f, 155f, 18f, navy, true)
        var y = 195f
        report.lines().drop(1).forEach { line ->
            if (y < 750f) {
                write(line.substringBefore(": ").uppercase(), 40f, y, 10f, grey, true)
                line.substringAfter(": ").chunked(70).take(8).forEach {
                    y += 18f
                    write(it, 40f, y, 13f, android.graphics.Color.BLACK)
                }
                y += 28f
            }
        }
        write("DEMO ONLY. This cannot confirm that a medicine is safe.", 40f, 810f, 10f, android.graphics.Color.RED)
        doc.finishPage(page)
        c.contentResolver.openOutputStream(uri)!!.use { doc.writeTo(it) }
        doc.close()
        Toast.makeText(c, "PDF saved", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(c, "Unable to save PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        loadTheme(this)
        loadMedicines(this)
        setContent { RecallCheckApp() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecallCheckApp() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf("Home") }
    var chooseScan by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val history = remember { mutableStateListOf<String>().apply { addAll(loadHistory(context)) } }

    var pending by rememberSaveable { mutableStateOf("") }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) writePdf(context, uri, pending)
    }
    fun download(report: String) { pending = report; saver.launch("RecallCheck_${System.currentTimeMillis()}.pdf") }

    fun verify(text: String, source: String): String {
        val report = check(text, source)
        history.add(0, report)
        while (history.size > 100) history.removeAt(history.lastIndex)
        saveHistory(context, history)
        result = report
        return report.lines().first()
    }

    val scanning = screen == "Scan" || screen == "Barcode"
    BackHandler(enabled = screen != "Home") { screen = "Home" }

    val colors = if (darkTheme) darkColorScheme(primary = Color(0xFF9CC3FF))
    else lightColorScheme(primary = Color(0xFF246BCE), background = Color(0xFFF5F8FD),
        surface = Color(0xFFF5F8FD), surfaceContainerHighest = Color.White,
        surfaceContainer = Color.White, secondaryContainer = Color(0xFFEAF2FF))

    MaterialTheme(colorScheme = colors) {
        Scaffold(
            containerColor = if (scanning) Color.Black else MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!scanning) NavigationBar(containerColor = Navy) {
                    listOf("Home" to Icons.Filled.Home, "Scan" to Icons.Filled.QrCodeScanner,
                        "History" to Icons.Filled.History, "Account" to Icons.Filled.Person).forEach { (tab, icon) ->
                        NavigationBarItem(
                            selected = screen == tab,
                            onClick = { if (tab == "Scan") chooseScan = true else screen = tab },
                            icon = {
                                if (tab == "Scan") Box(Modifier.size(46.dp).background(Color.White, RoundedCornerShape(16.dp)), Alignment.Center) {
                                    Icon(Icons.Filled.CenterFocusStrong, tab, Modifier.size(30.dp), tint = Navy)
                                } else Icon(icon, tab)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Navy, indicatorColor = if (tab == "Scan") Color.Transparent else Color.White,
                                selectedTextColor = Color.White, unselectedIconColor = Color(0xFFBCD3F5),
                                unselectedTextColor = Color(0xFFBCD3F5)),
                            label = { Text(tab) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                when (screen) {
                    "Scan" -> TextScanner({ screen = "Home" }) { verify(it, "Camera image text selection") }
                    "Barcode" -> CodeScanner({ screen = "Home" }) { verify(it, "Barcode / QR") }
                    "History" -> Page("Verification History") {
                        Text("Past manual searches and camera scans")
                        if (history.isEmpty()) Text("No history yet. Scan or search a batch.")
                        history.forEach { HistoryCard(it) { download(it) } }
                        Text("History is saved on this device. The results use fictional demo records and are not official medicine recall verification.", fontSize = 13.sp)
                    }
                    "Account" -> Page("Account") {
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(Navy, Color.White)) {
                            Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AccountCircle, null, Modifier.size(64.dp))
                                Column(Modifier.padding(start = 16.dp)) {
                                    Text("Guest user", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text("Sign-in is not connected yet", fontSize = 13.sp)
                                }
                            }
                        }
                        Tile(Icons.Filled.History, "My verifications", "${history.size} saved on this phone") { screen = "History" }
                        Tile(Icons.Filled.Storage, "Offline Database", "${medicines.size} records") { screen = "Database" }
                        Tile(Icons.Filled.Notifications, "Notifications", "Alert preferences") { screen = "Notifications" }
                    }
                    "Database" -> OfflineDatabase()
                    "Notifications" -> Page("Notifications") {
                        var on by remember { mutableStateOf(true) }
                        Text("Medicine safety alerts (demo, nothing is sent)")
                        Switch(checked = on, onCheckedChange = { on = it })
                    }
                    "Report" -> ReportForm()
                    "Search" -> Page("Batch verification") {
                        var batch by remember { mutableStateOf("") }
                        Field(batch, "Batch number, e.g. RC-DEMO-001") { batch = it }
                        Wide("Verify medicine", batch.isNotBlank()) { verify(batch.trim(), "Manual search") }
                    }
                    else -> Home({ chooseScan = true }, { screen = it })
                }
            }
        }

        if (chooseScan) ScanChooser(
            onText = { chooseScan = false; screen = "Scan" },
            onCode = { chooseScan = false; screen = "Barcode" },
            onDismiss = { chooseScan = false }
        )

        result?.let { report ->
            AlertDialog(
                onDismissRequest = { result = null },
                title = { Text("Verification report") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(report)
                        Text("\nA demo result cannot confirm that a medicine is genuine or safe.", fontSize = 12.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { result = null }) { Text("Done") } },
                dismissButton = { TextButton(onClick = { download(report) }) { Text("Download PDF") } }
            )
        }
    }
}

@Composable
private fun Page(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun Field(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, shape = RoundedCornerShape(14.dp))
}

@Composable
private fun Wide(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().height(54.dp), enabled = enabled, shape = RoundedCornerShape(14.dp)) { Text(label) }
}

@Composable
private fun ReportForm() {
    var medicine by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    Page("Report suspicious medicine") {
        Field(medicine, "Medicine name and batch") { medicine = it; sent = false }
        Field(reason, "Describe the concern") { reason = it; sent = false }
        Wide("Submit demo report", medicine.isNotBlank() && reason.isNotBlank()) { sent = true }
        if (sent) Text("Demo only. Nothing was sent or saved.")
    }
}


private val Navy = Color(0xFF073B86)

@Composable
private fun Home(onScan: () -> Unit, go: (String) -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(Color(0xFF075FCC), RoundedCornerShape(14.dp)), Alignment.Center) {
            Text("✚", color = Color.White, fontSize = 28.sp)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("RecallCheck", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Medicine Safety Verification", fontSize = 11.sp)
        }
        HomeMenu(go)
    }
    Text("Welcome to RecallCheck", fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text("Verify medicine batches and stay informed about quality alerts.", fontSize = 14.sp)
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(Navy, Color.White)) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("MEDICINE VERIFICATION", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Check before\nyou consume.", fontSize = 29.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Text("Scan medicine packaging to check its batch against stored quality alerts.", fontSize = 13.sp)
            Button(onScan, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(Color.White, Navy)) { Text("▣   Scan Medicine") }
        }
    }
    Heading("Quick Access")
    Tile(Icons.Filled.Search, "Search by Batch Number", "Manually verify a medicine batch") { go("Search") }
    Tile(Icons.Filled.Storage, "Offline Database", "Records checked without internet") { go("Database") }
    Heading("Database Status")
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("● Local sample records loaded", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Text("Currently using fictional development data.", fontSize = 12.sp)
        }
    }
    Tile(Icons.Filled.ReportProblem, "Report Suspicious Medicine", "Submit a demo report about a suspected issue") { go("Report") }
}

@Composable
private fun Heading(text: String) = Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 12.sp)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun HomeMenu(go: (String) -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            @Composable
            fun entry(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) =
                DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, null) },
                    onClick = { open = false; action() })
            entry("Account", Icons.Filled.Person) { go("Account") }
            entry("Feedback", Icons.Filled.Feedback) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "RecallCheck feedback")
                context.startActivity(Intent.createChooser(send, "Send feedback"))
            }
            entry(if (darkTheme) "Light theme" else "Dark theme", Icons.Filled.DarkMode) {
                darkTheme = !darkTheme
                context.getSharedPreferences("settings", 0).edit().putBoolean("dark", darkTheme).apply()
            }
            entry("Notifications", Icons.Filled.Notifications) { go("Notifications") }
            entry("About This App", Icons.Filled.Info) { about = true }
            HorizontalDivider()
            Text("Version 1.0.0", Modifier.padding(16.dp))
        }
    }
    if (about) AlertDialog(
        onDismissRequest = { about = false },
        title = { Text("About This App") },
        text = { Text("RecallCheck is a demo. Its fictional records cannot confirm that a medicine is safe.") },
        confirmButton = { TextButton(onClick = { about = false }) { Text("Close") } }
    )
}

@Composable
private fun HistoryCard(report: String, onDownload: () -> Unit) {
    fun part(key: String) = report.lines().firstOrNull { it.startsWith("$key: ") }?.substringAfter(": ") ?: ""
    val status = report.lines().first()
    val color = when {
        status.startsWith("No matching") -> Color(0xFF9A5700)
        status.startsWith("DEMO RECALL") -> Color(0xFFB3261E)
        else -> MaterialTheme.colorScheme.primary
    }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(part("Source").substringBefore(",").uppercase(), fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(part("Medicine"), fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Batch: ${part("Batch")}")
            val none = status.startsWith("No matching")
            val alert = status.startsWith("DEMO RECALL")
            Text(if (none) "NOT FOUND" else if (alert) "RECALL ALERT" else "MATCH FOUND",
                color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Recall status: " + if (none) "UNKNOWN — batch not matched" else if (alert) "ALERT (demo)" else "No alert in demo data",
                color = color)
            Text(part("Source").substringAfter(", "), fontSize = 12.sp)
            OutlinedButton(onDownload) {
                Icon(Icons.Filled.Download, null)
                Text("  Download PDF")
            }
            Text("EXTRACTED TEXT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(report.substringAfter("Text: "))
        }
    }
}

@Composable
private fun OfflineDatabase() {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var maker by remember { mutableStateOf("") }
    var batch by remember { mutableStateOf("") }
    var alert by remember { mutableStateOf(false) }
    Page("Offline Database") {
        Text("Saved on this phone. Scans and searches check these records.")
        Field(name, "Medicine name") { name = it }
        Field(maker, "Manufacturer") { maker = it }
        Field(batch, "Batch number") { batch = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recall alert", Modifier.weight(1f))
            Switch(alert, { alert = it })
        }
        Wide("Save record", name.isNotBlank() && clean(batch).isNotEmpty()) {
            medicines.removeAll {
                clean(it.batch) == clean(batch) && clean(it.name) == clean(name) && clean(it.maker) == clean(maker)
            }
            medicines.add(0, Medicine(name.trim(), maker.trim(), batch.trim(), alert))
            saveMedicines(context)
            name = ""; maker = ""; batch = ""; alert = false
        }
        medicines.forEach { m ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(m.name, fontWeight = FontWeight.Bold)
                    Text("${m.batch} · ${m.maker}")
                    Text(if (m.alert) "Recall alert" else "No alert")
                    TextButton(onClick = { medicines.remove(m); saveMedicines(context) }) { Text("Delete") }
                }
            }
        }
    }
}