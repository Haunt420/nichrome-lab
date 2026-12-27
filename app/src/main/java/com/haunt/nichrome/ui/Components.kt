package com.haunt.nichrome.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun Panel(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Glass)
            .border(BorderStroke(1.dp, Edge), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (title != null) {
            Text(title.uppercase(), color = Dim, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) Crimson else Color.Transparent)
            .border(1.dp, if (selected) Crimson else Edge, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = if (selected) Bright else Dim, fontSize = 13.sp)
    }
}

@Composable
fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { Chip(label(it), it == selected) { onSelect(it) } }
    }
}

/**
 * Labelled slider with -/+ nudges and tap-to-type.
 * [log] gives fine control at the low end of wide ranges.
 */
@Composable
fun Scrubber(
    label: String,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    display: String,
    onChange: (Double) -> Unit,
    log: Boolean = false,
    step: Double? = null,
    typed: ((Double) -> Double)? = null,
    typedUnit: String = ""
) {
    var editing by remember { mutableStateOf(false) }
    val lo = range.start
    val hi = range.endInclusive

    fun toFraction(v: Double): Float {
        val c = v.coerceIn(lo, hi)
        return (if (log) ln(c / lo) / ln(hi / lo) else (c - lo) / (hi - lo)).toFloat()
    }

    fun fromFraction(f: Float): Double =
        if (log) lo * (hi / lo).pow(f.toDouble()) else lo + (hi - lo) * f

    fun nudge(direction: Int) {
        val next = if (step != null) value + direction * step else value * (1 + direction * 0.02)
        onChange(next.coerceIn(lo, hi))
    }

    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Dim, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Nudge("−") { nudge(-1) }
            Text(
                display,
                color = Bright,
                fontFamily = FontFamily.Monospace,
                fontSize = 15.sp,
                modifier = Modifier.clickable { editing = true }.padding(horizontal = 6.dp, vertical = 6.dp)
            )
            Nudge("+") { nudge(1) }
        }
        Slider(
            value = toFraction(value),
            onValueChange = { f ->
                val raw = fromFraction(f)
                onChange(if (step != null) (Math.round(raw / step) * step).coerceIn(lo, hi) else raw)
            },
            colors = SliderDefaults.colors(
                thumbColor = Bright,
                activeTrackColor = Crimson,
                inactiveTrackColor = Maroon
            )
        )
    }

    if (editing) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    suffix = { Text(typedUnit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    text.replace(',', '.').toDoubleOrNull()?.let { entered ->
                        val v = typed?.invoke(entered) ?: entered
                        if (v.isFinite()) onChange(v.coerceIn(lo, hi))
                    }
                    editing = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Nudge(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Edge, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(symbol, color = Bright, fontSize = 16.sp)
    }
}

@Composable
fun Readout(label: String, value: String, modifier: Modifier = Modifier, color: Color = Bright) {
    Column(modifier) {
        Text(label, color = Dim, fontSize = 10.sp, letterSpacing = 1.sp)
        Text(value, color = color, fontFamily = FontFamily.Monospace, fontSize = 16.sp, maxLines = 1)
    }
}

@Composable
fun Note(text: String, color: Color = Dim) {
    Text(text, color = color, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun Gap() {
    Spacer(Modifier.width(8.dp))
}
