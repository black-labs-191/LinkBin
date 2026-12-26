package com.blacklabs.linkbin.ui.solution

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

@Composable
internal fun CalcToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "scientific_calculator" -> SciCalcTool(tool, onBack)
        "unit_converter" -> UnitTool(tool, onBack)
        "currency_converter" -> CurrencyTool(tool, onBack)
        "emi_calculator" -> EmiTool(tool, onBack)
        "percentage_calculator" -> PercentageTool(tool, onBack)
        "tip_discount" -> TipDiscountTool(tool, onBack)
        "fuel_calculator" -> FuelTool(tool, onBack)
        "age_calculator" -> AgeTool(tool, onBack)
        "date_calculator" -> DateCalcTool(tool, onBack)
        "countdown_days" -> CountdownTool(tool, onBack)
        "timezone_converter" -> TimezoneTool(tool, onBack)
        "bmi" -> BmiTool(tool, onBack)
        "bmr_calories" -> BmrTool(tool, onBack)
        "water_intake" -> WaterTool(tool, onBack)
        "sleep_calculator" -> SleepTool(tool, onBack)
        "ideal_weight" -> IdealWeightTool(tool, onBack)
        "body_fat" -> BodyFatTool(tool, onBack)
        "area_volume" -> AreaVolumeTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

// ---------------- Scientific calculator ----------------
private class ExprParser(private val s: String) {
    private var pos = 0
    fun parse(): Double {
        val v = expr()
        if (pos < s.length) throw IllegalArgumentException("trailing")
        return v
    }
    private fun peek(): Char? = s.getOrNull(pos)
    private fun expr(): Double {
        var v = term()
        while (true) when (peek()) {
            '+' -> { pos++; v += term() }
            '-' -> { pos++; v -= term() }
            else -> return v
        }
    }
    private fun term(): Double {
        var v = factor()
        while (true) when (peek()) {
            '*' -> { pos++; v *= factor() }
            '/' -> { pos++; v /= factor() }
            '%' -> { pos++; v %= factor() }
            else -> return v
        }
    }
    private fun factor(): Double {
        var v = unary()
        if (peek() == '^') { pos++; v = v.pow(factor()) }
        return v
    }
    private fun unary(): Double = when (peek()) {
        '-' -> { pos++; -unary() }
        '+' -> { pos++; unary() }
        else -> primary()
    }
    private fun primary(): Double {
        val c = peek() ?: throw IllegalArgumentException("end")
        return when {
            c == '(' -> { pos++; val v = expr(); if (peek() != ')') throw IllegalArgumentException(")"); pos++; v }
            c.isDigit() || c == '.' -> {
                val start = pos
                while (peek()?.let { it.isDigit() || it == '.' } == true) pos++
                s.substring(start, pos).toDouble()
            }
            c.isLetter() -> {
                val start = pos
                while (peek()?.isLetter() == true) pos++
                when (val name = s.substring(start, pos)) {
                    "pi" -> PI
                    "e" -> E
                    "sin", "cos", "tan", "asin", "acos", "atan", "sqrt", "log", "ln", "abs" -> {
                        if (peek() != '(') throw IllegalArgumentException("(")
                        pos++; val a = expr()
                        if (peek() != ')') throw IllegalArgumentException(")")
                        pos++
                        when (name) {
                            "sin" -> sin(Math.toRadians(a)); "cos" -> cos(Math.toRadians(a))
                            "tan" -> tan(Math.toRadians(a)); "asin" -> Math.toDegrees(asin(a))
                            "acos" -> Math.toDegrees(acos(a)); "atan" -> Math.toDegrees(atan(a))
                            "sqrt" -> sqrt(a); "log" -> log10(a); "ln" -> ln(a); else -> abs(a)
                        }
                    }
                    else -> throw IllegalArgumentException(name)
                }
            }
            else -> throw IllegalArgumentException("$c")
        }
    }
}

@Composable
private fun SciCalcTool(tool: SolutionTool, onBack: () -> Unit) {
    var expr by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    fun evaluate() {
        result = try {
            val cleaned = expr.replace("×", "*").replace("÷", "/").replace("−", "-").replace("π", "pi").replace(" ", "")
            if (cleaned.isBlank()) "" else fmtTrim(ExprParser(cleaned).parse())
        } catch (e: Exception) { "Error" }
    }
    val rows = listOf(
        listOf("C", "(", ")", "÷"), listOf("sin(", "cos(", "tan(", "×"),
        listOf("7", "8", "9", "−"), listOf("4", "5", "6", "+"),
        listOf("1", "2", "3", "^"), listOf("0", ".", "π", "%"),
        listOf("sqrt(", "log(", "ln(", "=")
    )
    ToolScaffold(tool, onBack) {
        ToolCard {
            Text(expr.ifBlank { "0" }, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(), minLines = 1)
            Text(result.ifBlank { " " }, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        }
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { key ->
                    val isEq = key == "="
                    Box(
                        Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(16.dp))
                            .background(when {
                                isEq -> MaterialTheme.colorScheme.primary
                                key in listOf("C", "÷", "×", "−", "+", "^", "%") -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            })
                            .clickable {
                                when (key) {
                                    "C" -> { expr = ""; result = "" }
                                    "=" -> evaluate()
                                    else -> {
                                        if (result.isNotEmpty() && result != "Error" && key.first().isDigit()) expr = key
                                        else expr += key
                                        result = ""
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, fontSize = if (key.length > 2) 15.sp else 20.sp, fontWeight = FontWeight.Bold,
                            color = if (isEq) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        OutlinedButton(onClick = { expr = expr.dropLast(1) }, Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Backspace, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Delete last")
        }
        NoteText("Angles are in degrees. Try: sin(30) + sqrt(144) × 2")
    }
}

// ---------------- Unit converter ----------------
@Composable
private fun UnitTool(tool: SolutionTool, onBack: () -> Unit) {
    val groups = listOf(
        "Length" to listOf("Millimetre" to 0.001, "Centimetre" to 0.01, "Metre" to 1.0, "Kilometre" to 1000.0,
            "Inch" to 0.0254, "Foot" to 0.3048, "Yard" to 0.9144, "Mile" to 1609.344),
        "Weight" to listOf("Gram" to 0.001, "Kilogram" to 1.0, "Tonne" to 1000.0,
            "Ounce" to 0.0283495, "Pound" to 0.453592, "Stone" to 6.35029),
        "Volume" to listOf("Millilitre" to 0.001, "Litre" to 1.0, "US gallon" to 3.78541,
            "UK gallon" to 4.54609, "Cup" to 0.236588, "Tablespoon" to 0.0147868),
        "Speed" to listOf("km/h" to 1.0, "mph" to 1.609344, "m/s" to 3.6, "Knots" to 1.852),
        "Area" to listOf("m²" to 1.0, "km²" to 1e6, "Hectare" to 1e4, "Acre" to 4046.86, "ft²" to 0.092903),
        "Data" to listOf("Byte" to 1.0, "KB" to 1024.0, "MB" to 1048576.0, "GB" to 1073741824.0, "TB" to 1099511627776.0),
        "Time" to listOf("Second" to 1.0, "Minute" to 60.0, "Hour" to 3600.0, "Day" to 86400.0, "Week" to 604800.0)
    )
    var group by remember { mutableIntStateOf(0) }
    var from by remember { mutableIntStateOf(2) }
    var to by remember { mutableIntStateOf(0) }
    var value by remember { mutableStateOf("1") }
    var tempMode by remember { mutableStateOf(false) }
    var tempFrom by remember { mutableIntStateOf(0) }
    ToolScaffold(tool, onBack) {
        ChipsRow(groups.map { it.first } + "Temperature", if (tempMode) groups.size else group) { i ->
            if (i == groups.size) tempMode = true else {
                tempMode = false; group = i; from = 0; to = minOf(1, groups[i].second.size - 1)
            }
        }
        NumField("Value", value, { value = it })
        if (tempMode) {
            val units = listOf("°C", "°F", "K")
            Text("From", fontWeight = FontWeight.Bold)
            ChipsRow(units, tempFrom) { tempFrom = it }
            val v = value.toDoubleOrNull()
            if (v != null) {
                val c = when (tempFrom) { 0 -> v; 1 -> (v - 32) * 5 / 9; else -> v - 273.15 }
                ToolCard {
                    InfoRow("Celsius", "${fmtTrim(c)} °C")
                    InfoRow("Fahrenheit", "${fmtTrim(c * 9 / 5 + 32)} °F")
                    InfoRow("Kelvin", "${fmtTrim(c + 273.15)} K")
                }
            }
        } else {
            val units = groups[group].second
            Text("From", fontWeight = FontWeight.Bold)
            ChipsRow(units.map { it.first }, from.coerceIn(0, units.size - 1)) { from = it }
            Text("To", fontWeight = FontWeight.Bold)
            ChipsRow(units.map { it.first }, to.coerceIn(0, units.size - 1)) { to = it }
            val v = value.toDoubleOrNull()
            if (v != null && from < units.size && to < units.size) {
                val out = v * units[from].second / units[to].second
                ResultCard("${fmtTrim(v)} ${units[from].first} =", "${fmtTrim(out)} ${units[to].first}")
                ToolCard {
                    units.forEach { (name, factor) ->
                        InfoRow(name, fmtTrim(v * units[from].second / factor))
                    }
                }
            }
        }
    }
}

// ---------------- Currency (editable offline rates) ----------------
@Composable
private fun CurrencyTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    // rates = units per 1 USD; user-editable because LinkSolution works offline
    val defaults = linkedMapOf(
        "USD" to 1.0, "PKR" to 278.0, "EUR" to 0.92, "GBP" to 0.79, "AED" to 3.67,
        "SAR" to 3.75, "INR" to 83.5, "CNY" to 7.2, "JPY" to 155.0, "CAD" to 1.36,
        "AUD" to 1.52, "TRY" to 32.5, "QAR" to 3.64, "KWD" to 0.31
    )
    var rates by remember {
        mutableStateOf(defaults.mapValues { (k, d) -> store.get("fx_$k").toDoubleOrNull() ?: d })
    }
    var amount by remember { mutableStateOf("100") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("PKR") }
    var editRate by remember { mutableStateOf("") }
    val codes = defaults.keys.toList()
    ToolScaffold(tool, onBack) {
        NumField("Amount", amount, { amount = it })
        Text("From", fontWeight = FontWeight.Bold)
        ChipsRow(codes, codes.indexOf(from)) { from = codes[it] }
        Text("To", fontWeight = FontWeight.Bold)
        ChipsRow(codes, codes.indexOf(to)) { to = codes[it] }
        val amt = amount.toDoubleOrNull()
        if (amt != null) {
            val out = amt / (rates[from] ?: 1.0) * (rates[to] ?: 1.0)
            ResultCard("${fmt(amt)} $from =", "${fmt(out)} $to",
                "1 $from = ${fmt((rates[to] ?: 1.0) / (rates[from] ?: 1.0), 4)} $to")
        }
        ToolCard {
            Text("Update a rate (per 1 USD)", fontWeight = FontWeight.Bold)
            NoteText("LinkSolution is offline, so rates don't update themselves. Type today's rate for $to and it will be remembered.")
            NumField("1 USD = ? $to", editRate, { editRate = it })
            Button(onClick = {
                editRate.toDoubleOrNull()?.let { r ->
                    if (r > 0) { rates = rates + (to to r); store.put("fx_$to", r.toString()); ctx.toast("Rate saved") }
                }
            }, Modifier.fillMaxWidth()) { Text("Save $to rate") }
        }
    }
}

// ---------------- EMI ----------------
@Composable
private fun EmiTool(tool: SolutionTool, onBack: () -> Unit) {
    var principal by remember { mutableStateOf("500000") }
    var rate by remember { mutableStateOf("12") }
    var years by remember { mutableStateOf("5") }
    val p = principal.toDoubleOrNull(); val r = rate.toDoubleOrNull(); val y = years.toDoubleOrNull()
    ToolScaffold(tool, onBack) {
        NumField("Loan amount", principal, { principal = it })
        NumField("Yearly interest rate %", rate, { rate = it })
        NumField("Tenure (years)", years, { years = it })
        if (p != null && r != null && y != null && p > 0 && y > 0) {
            val n = (y * 12).roundToInt().coerceAtLeast(1)
            val m = r / 1200.0
            val emi = if (m == 0.0) p / n else p * m * (1 + m).pow(n) / ((1 + m).pow(n) - 1)
            ResultCard("Monthly EMI", fmt(emi), "for $n months")
            ToolCard {
                InfoRow("Total payable", fmt(emi * n))
                InfoRow("Total interest", fmt(emi * n - p))
                InfoRow("Principal", fmt(p))
                val paidPct = if (emi * n > 0) p / (emi * n) * 100 else 0.0
                InfoRow("Principal share", "${fmt(paidPct, 1)}%")
            }
            // SIP quick view: same monthly amount invested instead
            ToolCard {
                Text("If you invested the EMI instead (SIP)", fontWeight = FontWeight.Bold)
                val sipRate = 0.12 / 12
                val fv = emi * (((1 + sipRate).pow(n) - 1) / sipRate) * (1 + sipRate)
                InfoRow("At 12%/yr for $n months", fmt(fv))
                InfoRow("You put in", fmt(emi * n))
            }
        }
    }
}

// ---------------- Percentage / Tip / Fuel ----------------
@Composable
private fun PercentageTool(tool: SolutionTool, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("% of a number", "Increase / decrease", "What % is it?"), mode) { mode = it }
        NumField(when (mode) { 0 -> "Percent %"; 1 -> "Original value"; else -> "Part value" }, a, { a = it })
        NumField(when (mode) { 0 -> "Of number"; 1 -> "Change % (use − for decrease)"; else -> "Whole value" }, b, { b = it })
        val x = a.toDoubleOrNull(); val y = b.toDoubleOrNull()
        if (x != null && y != null) {
            when (mode) {
                0 -> ResultCard("${fmtTrim(x)}% of ${fmtTrim(y)} =", fmtTrim(x / 100 * y))
                1 -> ResultCard("New value", fmtTrim(x * (1 + y / 100)), "change of ${fmtTrim(x * y / 100)}")
                else -> if (y != 0.0) ResultCard("${fmtTrim(x)} is", "${fmtTrim(x / y * 100)}%", "of ${fmtTrim(y)}")
            }
        }
    }
}

@Composable
private fun TipDiscountTool(tool: SolutionTool, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var pct by remember { mutableStateOf("10") }
    var people by remember { mutableStateOf("2") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Tip & split bill", "Discount / sale price"), mode) { mode = it }
        NumField(if (mode == 0) "Bill amount" else "Original price", amount, { amount = it })
        NumField(if (mode == 0) "Tip %" else "Discount %", pct, { pct = it })
        if (mode == 0) NumField("Split between (people)", people, { people = it })
        val amt = amount.toDoubleOrNull(); val p = pct.toDoubleOrNull()
        if (amt != null && p != null) {
            if (mode == 0) {
                val tip = amt * p / 100; val total = amt + tip
                val n = (people.toIntOrNull() ?: 1).coerceAtLeast(1)
                ResultCard("Each person pays", fmt(total / n), "total ${fmt(total)} · tip ${fmt(tip)}")
            } else {
                val off = amt * p / 100
                ResultCard("You pay", fmt(amt - off), "you save ${fmt(off)}")
            }
        }
    }
}

@Composable
private fun FuelTool(tool: SolutionTool, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var distance by remember { mutableStateOf("") }
    var fuelUsed by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Mileage (km/litre)", "Trip fuel cost"), mode) { mode = it }
        NumField("Distance (km)", distance, { distance = it })
        NumField(if (mode == 0) "Fuel used (litres)" else "Mileage (km/litre)", fuelUsed, { fuelUsed = it })
        if (mode == 1) NumField("Fuel price per litre", price, { price = it })
        val d = distance.toDoubleOrNull(); val f = fuelUsed.toDoubleOrNull()
        if (d != null && f != null && f > 0) {
            if (mode == 0) {
                ResultCard("Mileage", "${fmt(d / f)} km/l", "${fmt(f / d * 100)} litres per 100 km")
            } else {
                val litres = d / f; val pr = price.toDoubleOrNull()
                ResultCard("Fuel needed", "${fmt(litres)} litres",
                    if (pr != null) "cost ${fmt(litres * pr)}" else null)
            }
        }
    }
}

// ---------------- Dates ----------------
@Composable
internal fun DatePickerRow(label: String, cal: Calendar, onPick: (Calendar) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { show = true }, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
        Icon(Icons.Rounded.DateRange, contentDescription = null); Spacer(Modifier.width(8.dp))
        Text("$label: " + SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(cal.time))
    }
    if (show) {
        val state = rememberDatePickerState(initialSelectedDateMillis = cal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")); c.timeInMillis = ms
                        val out = Calendar.getInstance()
                        out.set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
                        out.set(Calendar.MILLISECOND, 0)
                        onPick(out)
                    }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

private fun startOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}

@Composable
private fun AgeTool(tool: SolutionTool, onBack: () -> Unit) {
    var dob by remember {
        mutableStateOf(Calendar.getInstance().apply { set(2000, 0, 1) })
    }
    val today = startOfDay(Calendar.getInstance())
    val birth = startOfDay(dob)
    var years = today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
    var months = today.get(Calendar.MONTH) - birth.get(Calendar.MONTH)
    var days = today.get(Calendar.DAY_OF_MONTH) - birth.get(Calendar.DAY_OF_MONTH)
    if (days < 0) { months--; val prev = (today.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        days += prev.getActualMaximum(Calendar.DAY_OF_MONTH) }
    if (months < 0) { years--; months += 12 }
    val totalDays = ((today.timeInMillis - birth.timeInMillis) / 86_400_000L)
    val nextBday = (birth.clone() as Calendar).apply {
        set(Calendar.YEAR, today.get(Calendar.YEAR))
        if (before(today)) add(Calendar.YEAR, 1)
    }
    val toBday = ((nextBday.timeInMillis - today.timeInMillis) / 86_400_000L)
    ToolScaffold(tool, onBack) {
        DatePickerRow("Date of birth", dob) { dob = it }
        if (totalDays < 0) NoteText("That date is in the future.")
        else {
            ResultCard("Your age", "$years years", "$months months and $days days")
            ToolCard {
                InfoRow("Total days lived", fmt(totalDays.toDouble(), 0))
                InfoRow("Total weeks", fmt(totalDays / 7.0, 0))
                InfoRow("Total hours", fmt(totalDays * 24.0, 0))
                InfoRow("Next birthday in", if (toBday == 0L) "Today — happy birthday!" else "$toBday days")
                InfoRow("Born on", SimpleDateFormat("EEEE", Locale.getDefault()).format(birth.time))
            }
        }
    }
}

@Composable
private fun DateCalcTool(tool: SolutionTool, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var from by remember { mutableStateOf(startOfDay(Calendar.getInstance())) }
    var to by remember { mutableStateOf(startOfDay(Calendar.getInstance()).apply { add(Calendar.DAY_OF_YEAR, 30) }) }
    var addDays by remember { mutableStateOf("30") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Days between dates", "Add / subtract days"), mode) { mode = it }
        DatePickerRow("From", from) { from = it }
        if (mode == 0) {
            DatePickerRow("To", to) { to = it }
            val diff = (startOfDay(to).timeInMillis - startOfDay(from).timeInMillis) / 86_400_000L
            ResultCard("Difference", "${abs(diff)} days",
                "${fmt(abs(diff) / 7.0, 1)} weeks · ${fmt(abs(diff) / 30.44, 1)} months · ${fmt(abs(diff) / 365.25, 2)} years")
        } else {
            NumField("Days to add (negative to subtract)", addDays, { addDays = it })
            val n = addDays.toIntOrNull()
            if (n != null) {
                val out = (startOfDay(from).clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, n) }
                ResultCard("Result date",
                    SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(out.time))
            }
        }
    }
}

@Composable
private fun CountdownTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var target by remember {
        val saved = store.get("countdown_ms").toLongOrNull()
        mutableStateOf(Calendar.getInstance().apply {
            if (saved != null) timeInMillis = saved else add(Calendar.DAY_OF_YEAR, 30)
        })
    }
    var label by remember { mutableStateOf(store.get("countdown_label", "My big day")) }
    val days = (startOfDay(target).timeInMillis - startOfDay(Calendar.getInstance()).timeInMillis) / 86_400_000L
    ToolScaffold(tool, onBack) {
        TextIn("What are you counting down to?", label, { label = it; store.put("countdown_label", it) })
        DatePickerRow("Date", target) { target = it; store.put("countdown_ms", it.timeInMillis.toString()) }
        ResultCard(label.ifBlank { "Countdown" },
            when { days > 0 -> "$days days to go"; days == 0L -> "Today!"; else -> "${-days} days ago" },
            SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(target.time))
        NoteText("Saved on this phone — open Countdown any time to see the days left.")
    }
}

@Composable
private fun TimezoneTool(tool: SolutionTool, onBack: () -> Unit) {
    val zones = listOf(
        "Karachi" to "Asia/Karachi", "Dubai" to "Asia/Dubai", "London" to "Europe/London",
        "New York" to "America/New_York", "Los Angeles" to "America/Los_Angeles",
        "Paris" to "Europe/Paris", "Istanbul" to "Europe/Istanbul", "Riyadh" to "Asia/Riyadh",
        "Delhi" to "Asia/Kolkata", "Singapore" to "Asia/Singapore", "Tokyo" to "Asia/Tokyo",
        "Sydney" to "Australia/Sydney"
    )
    var from by remember { mutableIntStateOf(0) }
    var to by remember { mutableIntStateOf(3) }
    var hour by remember { mutableStateOf("12") }
    var minute by remember { mutableStateOf("0") }
    ToolScaffold(tool, onBack) {
        Text("From", fontWeight = FontWeight.Bold)
        ChipsRow(zones.map { it.first }, from) { from = it }
        Text("To", fontWeight = FontWeight.Bold)
        ChipsRow(zones.map { it.first }, to) { to = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { NumField("Hour (0–23)", hour, { hour = it }) }
            Box(Modifier.weight(1f)) { NumField("Minute", minute, { minute = it }) }
        }
        val h = hour.toIntOrNull()?.coerceIn(0, 23); val m = minute.toIntOrNull()?.coerceIn(0, 59)
        if (h != null && m != null) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone(zones[from].second)).apply {
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0)
            }
            val fmtOut = SimpleDateFormat("h:mm a · EEE d MMM", Locale.getDefault())
            fmtOut.timeZone = TimeZone.getTimeZone(zones[to].second)
            ResultCard("${zones[from].first} ${String.format(Locale.US, "%02d:%02d", h, m)} =",
                fmtOut.format(cal.time), zones[to].first)
        }
        NoteText("Uses today's date, so daylight-saving rules are applied correctly.")
    }
}

// ---------------- Health calculators ----------------
@Composable
private fun HeightWeightFields(
    height: String, setHeight: (String) -> Unit, weight: String, setWeight: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) { NumField("Height (cm)", height, setHeight) }
        Box(Modifier.weight(1f)) { NumField("Weight (kg)", weight, setWeight) }
    }
}

@Composable
private fun BmiTool(tool: SolutionTool, onBack: () -> Unit) {
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        HeightWeightFields(height, { height = it }, weight, { weight = it })
        val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull()
        if (h != null && w != null && h > 0) {
            val bmi = w / (h / 100).pow(2)
            val cat = when {
                bmi < 18.5 -> "Underweight"; bmi < 25 -> "Healthy weight"
                bmi < 30 -> "Overweight"; else -> "Obese"
            }
            ResultCard("Your BMI", fmt(bmi, 1), cat)
            ToolCard {
                InfoRow("Healthy weight for your height",
                    "${fmt(18.5 * (h / 100).pow(2), 1)} – ${fmt(24.9 * (h / 100).pow(2), 1)} kg")
                NoteText("BMI is a rough guide — it doesn't account for muscle or body shape.")
            }
        }
    }
}

@Composable
private fun BmrTool(tool: SolutionTool, onBack: () -> Unit) {
    var sex by remember { mutableIntStateOf(0) }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var activity by remember { mutableIntStateOf(1) }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Male", "Female"), sex) { sex = it }
        NumField("Age (years)", age, { age = it })
        HeightWeightFields(height, { height = it }, weight, { weight = it })
        Text("Activity level", fontWeight = FontWeight.Bold)
        ChipsRow(listOf("Sedentary", "Light", "Moderate", "Active", "Athlete"), activity) { activity = it }
        val a = age.toDoubleOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull()
        if (a != null && h != null && w != null) {
            val bmr = 10 * w + 6.25 * h - 5 * a + if (sex == 0) 5 else -161
            val factor = listOf(1.2, 1.375, 1.55, 1.725, 1.9)[activity]
            ResultCard("Daily calories to maintain weight", fmt(bmr * factor, 0) + " kcal",
                "BMR (at complete rest): ${fmt(bmr, 0)} kcal")
            ToolCard {
                InfoRow("To lose ~0.5 kg/week", fmt(bmr * factor - 500, 0) + " kcal")
                InfoRow("To gain ~0.5 kg/week", fmt(bmr * factor + 500, 0) + " kcal")
                NoteText("Mifflin–St Jeor equation. Estimates only — not medical advice.")
            }
        }
    }
}

@Composable
private fun WaterTool(tool: SolutionTool, onBack: () -> Unit) {
    var weight by remember { mutableStateOf("") }
    var activity by remember { mutableIntStateOf(0) }
    ToolScaffold(tool, onBack) {
        NumField("Your weight (kg)", weight, { weight = it })
        Text("Daily activity", fontWeight = FontWeight.Bold)
        ChipsRow(listOf("Normal", "Active", "Very active / hot weather"), activity) { activity = it }
        val w = weight.toDoubleOrNull()
        if (w != null && w > 0) {
            val litres = w * 0.035 + listOf(0.0, 0.5, 1.0)[activity]
            ResultCard("Drink about", "${fmt(litres, 1)} litres/day",
                "≈ ${fmt(litres * 1000 / 250, 0)} glasses of 250 ml")
            NoteText("Food also provides water. Drink more when ill, exercising, or in extreme heat.")
        }
    }
}

@Composable
private fun SleepTool(tool: SolutionTool, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var hour by remember { mutableStateOf("7") }
    var minute by remember { mutableStateOf("0") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("I must wake up at…", "I'm going to bed at…"), mode) { mode = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { NumField("Hour (0–23)", hour, { hour = it }) }
            Box(Modifier.weight(1f)) { NumField("Minute", minute, { minute = it }) }
        }
        val h = hour.toIntOrNull()?.coerceIn(0, 23); val m = minute.toIntOrNull()?.coerceIn(0, 59)
        if (h != null && m != null) {
            val base = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0)
            }
            val fmtT = SimpleDateFormat("h:mm a", Locale.getDefault())
            ToolCard {
                Text(if (mode == 0) "Go to bed at one of these times:" else "Wake up at one of these times:",
                    fontWeight = FontWeight.Bold)
                NoteText("Based on 90-minute sleep cycles + ~15 min to fall asleep. 5–6 cycles (7.5–9 h) suits most adults.")
                listOf(6, 5, 4, 3).forEach { cycles ->
                    val t = (base.clone() as Calendar).apply {
                        add(Calendar.MINUTE, (if (mode == 0) -1 else 1) * (cycles * 90 + 15))
                    }
                    InfoRow("$cycles cycles (${fmt(cycles * 1.5, 1)} h sleep)", fmtT.format(t.time))
                }
            }
        }
    }
}

@Composable
private fun IdealWeightTool(tool: SolutionTool, onBack: () -> Unit) {
    var sex by remember { mutableIntStateOf(0) }
    var height by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Male", "Female"), sex) { sex = it }
        NumField("Height (cm)", height, { height = it })
        val h = height.toDoubleOrNull()
        if (h != null && h > 0) {
            val over5ft = (h / 2.54 - 60).coerceAtLeast(0.0)
            val devine = (if (sex == 0) 50.0 else 45.5) + 2.3 * over5ft
            val robinson = (if (sex == 0) 52.0 else 49.0) + (if (sex == 0) 1.9 else 1.7) * over5ft
            val miller = (if (sex == 0) 56.2 else 53.1) + (if (sex == 0) 1.41 else 1.36) * over5ft
            ResultCard("Healthy range (BMI 18.5–24.9)",
                "${fmt(18.5 * (h / 100).pow(2), 1)} – ${fmt(24.9 * (h / 100).pow(2), 1)} kg")
            ToolCard {
                InfoRow("Devine formula", "${fmt(devine, 1)} kg")
                InfoRow("Robinson formula", "${fmt(robinson, 1)} kg")
                InfoRow("Miller formula", "${fmt(miller, 1)} kg")
                NoteText("Reference points only — healthy bodies vary a lot.")
            }
        }
    }
}

@Composable
private fun BodyFatTool(tool: SolutionTool, onBack: () -> Unit) {
    var sex by remember { mutableIntStateOf(0) }
    var height by remember { mutableStateOf("") }
    var neck by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var hip by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Male", "Female"), sex) { sex = it }
        NumField("Height (cm)", height, { height = it })
        NumField("Neck (cm)", neck, { neck = it })
        NumField("Waist (cm, at navel)", waist, { waist = it })
        if (sex == 1) NumField("Hip (cm, widest point)", hip, { hip = it })
        val h = height.toDoubleOrNull(); val n = neck.toDoubleOrNull()
        val w = waist.toDoubleOrNull(); val hp = hip.toDoubleOrNull()
        if (h != null && n != null && w != null && (sex == 0 || hp != null)) {
            val bf = if (sex == 0) {
                if (w - n <= 0) null else 495 / (1.0324 - 0.19077 * log10(w - n) + 0.15456 * log10(h)) - 450
            } else {
                if (w + (hp ?: 0.0) - n <= 0) null
                else 495 / (1.29579 - 0.35004 * log10(w + (hp ?: 0.0) - n) + 0.22100 * log10(h)) - 450
            }
            if (bf != null && bf in 2.0..70.0) {
                val cat = if (sex == 0) when {
                    bf < 6 -> "Essential fat"; bf < 14 -> "Athletic"; bf < 18 -> "Fitness"
                    bf < 25 -> "Average"; else -> "Above average"
                } else when {
                    bf < 14 -> "Essential fat"; bf < 21 -> "Athletic"; bf < 25 -> "Fitness"
                    bf < 32 -> "Average"; else -> "Above average"
                }
                ResultCard("Body fat", "${fmt(bf, 1)}%", cat)
            } else NoteText("Check your measurements — waist must be larger than neck.")
            NoteText("US Navy circumference method. Measure with a tape, snug but not tight. Estimate only.")
        }
    }
}

// ---------------- Area & volume ----------------
@Composable
private fun AreaVolumeTool(tool: SolutionTool, onBack: () -> Unit) {
    var shape by remember { mutableIntStateOf(0) }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    val shapes = listOf("Rectangle", "Circle", "Triangle", "Box / room", "Cylinder / tank", "Sphere")
    ToolScaffold(tool, onBack) {
        ChipsRow(shapes, shape) { shape = it }
        NoteText("Enter measurements in metres (or any unit — results use the same unit² / unit³).")
        NumField(when (shape) { 0 -> "Length"; 1 -> "Radius"; 2 -> "Base"; 3 -> "Length"; 4 -> "Radius"; else -> "Radius" }, a, { a = it })
        if (shape in listOf(0, 2, 3, 4)) NumField(when (shape) { 0 -> "Width"; 2 -> "Height"; 3 -> "Width"; else -> "Height" }, b, { b = it })
        if (shape == 3) NumField("Height", c, { c = it })
        val x = a.toDoubleOrNull(); val y = b.toDoubleOrNull(); val z = c.toDoubleOrNull()
        if (x != null) {
            when (shape) {
                0 -> if (y != null) ResultCard("Area", fmtTrim(x * y), "perimeter ${fmtTrim(2 * (x + y))}")
                1 -> ResultCard("Area", fmtTrim(PI * x * x), "circumference ${fmtTrim(2 * PI * x)}")
                2 -> if (y != null) ResultCard("Area", fmtTrim(x * y / 2))
                3 -> if (y != null && z != null) ResultCard("Volume", fmtTrim(x * y * z),
                    "floor area ${fmtTrim(x * y)} · wall area ${fmtTrim(2 * z * (x + y))}")
                4 -> if (y != null) ResultCard("Volume", fmtTrim(PI * x * x * y),
                    "≈ ${fmtTrim(PI * x * x * y * 1000)} litres if metres")
                5 -> ResultCard("Volume", fmtTrim(4.0 / 3.0 * PI * x.pow(3)),
                    "surface area ${fmtTrim(4 * PI * x * x)}")
            }
        }
    }
}
