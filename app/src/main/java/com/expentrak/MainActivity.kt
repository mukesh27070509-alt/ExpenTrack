package com.expentrak

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val store = Store(applicationContext)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Gold)) { App(store) } }
    }
}

@Composable
fun App(store: Store) {
    var tab by rememberSaveable { mutableStateOf(1) }
    Box(Modifier.fillMaxSize().background(Ink).drawAura(), contentAlignment = Alignment.TopCenter) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.safeDrawingPadding().widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                AnimatedContent(
                    targetState = tab, modifier = Modifier.weight(1f).fillMaxWidth(), label = "tab",
                    transitionSpec = {
                        (fadeIn() + scaleIn(spring(dampingRatio = .6f, stiffness = 300f), initialScale = .92f)) togetherWith fadeOut()
                    }
                ) { t -> when (t) { 0 -> History(store); 1 -> Home(store); else -> Analysis(store) } }
                BoxWithConstraints(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(64.dp).glass(32)) {
                    val w = maxWidth / 3
                    val x by animateDpAsState(w * tab, spring(dampingRatio = .55f, stiffness = 350f), label = "pill")
                    Box(Modifier.offset(x = x).width(w).fillMaxHeight().padding(6.dp).glass(28))
                    Row(Modifier.fillMaxSize()) {
                        listOf("History", "Home", "Analysis").forEachIndexed { i, name ->
                            Box(Modifier.weight(1f).fillMaxHeight().bounce { tab = i }, contentAlignment = Alignment.Center) {
                                Text(name, color = if (tab == i) Gold else Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun Modifier.drawAura() = drawBehind {
    fun orb(c: Color, x: Float, y: Float) {
        val center = Offset(size.width * x, size.height * y)
        drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), center, size.width), size.width, center)
    }
    orb(Color(0x886C4BD8), 0f, .1f); orb(Color(0x66147C82), 1f, .55f); orb(Color(0x55B0527A), .1f, 1f)
}

@Composable
fun Title(text: String) = Text(text, fontSize = 34.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(vertical = 16.dp))

@Composable
fun AmountField(value: String, label: String, onChange: (String) -> Unit) = OutlinedTextField(
    value, { if (it.matches(Regex("\\d{0,8}(\\.\\d{0,2})?"))) onChange(it) },
    label = { Text(label) }, prefix = { Text("₹ ") }, singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
)

@Composable
fun Field(value: String, label: String, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())

fun paise(s: String): Long = s.toBigDecimalOrNull()?.movePointRight(2)?.toLong() ?: 0L

@Composable
fun Home(store: Store) {
    val context = LocalContext.current
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var upi by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val guess = SmartCategory.guess(note, store.items)
    val category = picked ?: guess ?: "Other"
    fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_SHORT).show()
    fun save() {
        store.add(paise(amount), category, note)
        amount = ""; note = ""; picked = null; upi = ""; confirm = false
        toast("Saved to $category")
    }
    val pay = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val response = result.data?.getStringExtra("response").orEmpty()
        if (result.resultCode == Activity.RESULT_OK && response.contains("status=success", true)) save()
        else confirm = true
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title("Expentrak")
        AmountField(amount, "Amount") { amount = it }
        Field(note, "What was it for?") { note = it; picked = null }
        if (picked == null && guess != null) Text("Smart pick: $guess. Tap another to change.", color = Gold)
        categories.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c -> GlassButton(c, Modifier.weight(1f), c == category) { picked = c } }
            }
        }
        GlassButton("Save expense", Modifier.fillMaxWidth(), true) {
            if (paise(amount) > 0) save() else toast("Enter an amount first")
        }
        Field(upi, "Payee UPI ID (optional)") { upi = it.trim() }
        GlassButton("Pay with UPI app", Modifier.fillMaxWidth()) {
            if (paise(amount) <= 0 || !upi.contains("@")) toast("Enter an amount and a valid UPI ID")
            else {
                val uri = Uri.Builder().scheme("upi").authority("pay")
                    .appendQueryParameter("pa", upi).appendQueryParameter("pn", upi.substringBefore("@"))
                    .appendQueryParameter("am", "%.2f".format(java.util.Locale.US, paise(amount) / 100.0))
                    .appendQueryParameter("cu", "INR").appendQueryParameter("tn", note.ifBlank { category }).build()
                try { pay.launch(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Pay with")) }
                catch (e: Exception) { toast("No UPI app found") }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Did the payment go through?") },
        text = { Text("Check your UPI app before saving.") },
        confirmButton = { TextButton({ save() }) { Text("Yes, save it") } },
        dismissButton = { TextButton({ confirm = false }) { Text("No") } }
    )
}

fun date(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun History(store: Store) {
    var range by rememberSaveable { mutableStateOf(0) }
    val today = LocalDate.now()
    val shown = store.items.filter {
        val d = date(it.time)
        when (range) {
            0 -> d == today
            1 -> !d.isBefore(today.with(DayOfWeek.MONDAY))
            2 -> YearMonth.from(d) == YearMonth.from(today)
            else -> true
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Title("History") }
        items(listOf("Today", "This week", "This month", "Overall").withIndex().chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (i, n) -> GlassButton(n, Modifier.weight(1f), range == i) { range = i } }
            }
        }
        item { Stat("Total spent", rupees(shown.sumOf { it.paise })) }
        if (shown.isEmpty()) item { Text("No expenses here yet. Add one from Home.") }
        items(shown) { e ->
            Row(Modifier.fillMaxWidth().glass(20).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.note.ifBlank { e.category }, fontWeight = FontWeight.SemiBold)
                    Text("${e.category}, ${date(e.time).format(DateTimeFormatter.ofPattern("d MMM yyyy"))}", fontSize = 12.sp)
                }
                Text(rupees(e.paise), color = Gold)
                Text("✕", Modifier.bounce { store.delete(e) }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String) = Column(Modifier.fillMaxWidth().glass().padding(22.dp)) {
    Text(label)
    Text(value, fontSize = 32.sp, color = Gold, fontFamily = FontFamily.Serif)
}

@Composable
fun Analysis(store: Store) {
    var input by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val month = store.items.filter { YearMonth.from(date(it.time)) == YearMonth.from(today) }
    val spent = month.sumOf { it.paise }
    val left = store.budget - spent
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title("Analysis")
        Stat("Total spent this month", rupees(spent))
        Stat("Budget Left", if (store.budget > 0) rupees(left) else "Set a budget")
        if (store.budget > 0) {
            LinearProgressIndicator(progress = { (spent.toFloat() / store.budget).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            val days = today.lengthOfMonth() - today.dayOfMonth + 1
            Text(if (left >= 0) "You can spend ${rupees(left / days)} a day for the rest of the month." else "You are over budget by ${rupees(-left)}.")
        }
        if (spent > 0) {
            Text("At this pace, the month ends near ${rupees(spent / today.dayOfMonth * today.lengthOfMonth())}.")
            month.groupBy { it.category }.mapValues { g -> g.value.sumOf { it.paise } }
                .entries.sortedByDescending { it.value }.forEach { (c, v) ->
                    Row(Modifier.fillMaxWidth().glass(18).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$c (${v * 100 / spent}%)"); Text(rupees(v))
                    }
                }
        }
        AmountField(input, "Monthly budget") { input = it }
        GlassButton("Set budget", Modifier.fillMaxWidth(), true) {
            if (paise(input) > 0) { store.updateBudget(paise(input)); input = "" }
        }
    }
}
