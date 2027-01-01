package com.haunt.nichrome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.min

// ---------------------------------------------------------------- text

/**
 * Gives one line of text the height its style asks for. Compose won't shrink below a font's own
 * metrics, and Saira Condensed's are very tall, so the box is set here and the text centred in it.
 */
fun Modifier.lineBox(height: TextUnit): Modifier = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val box = height.roundToPx()
    layout(text.width, box) { text.place(0, (box - text.height) / 2) }
}

// ---------------------------------------------------------------- icons

/** One layer of an icon, using SVG path data. No [stroke] means filled; no [color] means the tint. */
class IconLayer(val path: String, val stroke: Float? = null, val color: Color? = null)

@Composable
fun Glyph(
    layers: List<IconLayer>,
    tint: Color,
    modifier: Modifier,
    viewWidth: Float = 24f,
    viewHeight: Float = 24f
) {
    val paths = remember(layers) { layers.map { PathParser().parsePathString(it.path).toPath() } }
    Canvas(modifier) {
        val factor = min(size.width / viewWidth, size.height / viewHeight)
        translate((size.width - viewWidth * factor) / 2, (size.height - viewHeight * factor) / 2) {
            scale(factor, factor, pivot = Offset.Zero) {
                layers.forEachIndexed { i, layer ->
                    val color = layer.color ?: tint
                    val width = layer.stroke
                    if (width == null) drawPath(paths[i], color) else drawPath(paths[i], color, style = Stroke(width))
                }
            }
        }
    }
}

/** SVG path for a filled or stroked circle. */
fun circlePath(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${r * 2} 0a$r $r 0 1 0 ${-r * 2} 0z"

object Icons {
    val Bolt = listOf(IconLayer("M14 1 3 14h7l-2 9L20 9h-7z"))
    val Wire = listOf(IconLayer("M2 14c2 0 3-8 5-8s2 12 4 12 2-12 4-12 2 12 4 12 2-4 3-4", stroke = 2f))
    val Setup = listOf(
        IconLayer("M4 6h16M4 12h16M4 18h16", stroke = 2f),
        IconLayer(circlePath(9f, 6f, 2.5f)),
        IconLayer(circlePath(16f, 12f, 2.5f)),
        IconLayer(circlePath(7f, 18f, 2.5f))
    )
    val Chart = listOf(IconLayer("M3 3v18h18M6 17c5 0 8-3 13-12", stroke = 2f))
    val Tables = listOf(IconLayer("M3 5h18v14H3zm0 5h18M3 15h18M9 5v14", stroke = 2f))
    val Battery = listOf(
        IconLayer("M8 2h3v3H8zm5 0h3v3h-3zM6 6h12v16H6z"),
        IconLayer("m13 9-4 6h3l-1 5 4-7h-3z", color = Ink)
    )
    val Warning = listOf(
        IconLayer("M12 3 2 21h20z"),
        IconLayer("M11 10h2v5h-2zM11 17h2v2h-2z", color = Ink)
    )

    // Setup tiles, drawn on a 32 x 20 grid.
    val Straight = listOf(IconLayer("M2 10h28M2 4v12M30 4v12", stroke = 2f))
    val Coil = listOf(8f, 13f, 18f, 23f).map {
        IconLayer("M${it - 3} 10a3 7 0 1 0 6 0a3 7 0 1 0 -6 0z", stroke = 2f)
    }
    val Foam = listOf(IconLayer("M4 2v16M28 2v16M4 6h24m-18 4h12v8H10z", stroke = 2f))
    val Insulated = listOf(
        IconLayer("M3 3h26v14H3zm0 7h26", stroke = 2f),
        IconLayer(circlePath(16f, 10f, 3f))
    )
}

// ---------------------------------------------------------------- buttons and choices

/** Flat outlined box that acts as a button. */
@Composable
fun DeckButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Deck,
    line: Color = Edge,
    lineWidth: Dp = 1.dp,
    description: String? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .clip(Sharp)
            .background(fill)
            .border(lineWidth, line, Sharp)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** A choice among a few. The picked one gets an arc outline. */
@Composable
fun Choice(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val picked = selected
    DeckButton(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = picked },
        fill = if (selected) Raised else Deck,
        line = if (selected) Arc else Edge,
        lineWidth = if (selected) 2.dp else 1.dp,
        content = content
    )
}

@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .height(46.dp)
            .clip(Sharp)
            .background(Deck)
            .border(1.dp, Edge, Sharp)
            .padding(5.dp)
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(Sharp)
                    .background(if (on) Surge else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center
            ) {
                Text(label(option), style = Type.body, color = if (on) Bright else Dim, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------- slider

/**
 * Titled slider with -/+ nudges and tap-the-value-to-type.
 * [typed] converts the number typed in the shown unit back to the stored unit.
 */
@Composable
fun SliderBlock(
    title: String,
    display: String,
    color: Color,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    log: Boolean = false,
    step: Double? = null,
    nudge: ((Double, Int) -> Double)? = null,
    snap: ((Double) -> Double)? = null,
    tag: String? = null,
    gap: Dp = 8.dp,
    typedUnit: String = "",
    typed: (Double) -> Double = { it }
) {
    var editing by remember { mutableStateOf(false) }

    fun move(direction: Int) {
        val next = nudge?.invoke(value, direction)
            ?: if (step != null) value + direction * step else value * (1 + direction * 0.02)
        onChange(next.coerceIn(range))
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Type.section, color = Bright, maxLines = 1, modifier = Modifier.lineBox(22.sp))
            if (tag != null) {
                Text(
                    tag,
                    style = Type.small,
                    color = Arc,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .background(Raised, Sharp)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(
                display,
                style = Type.readout,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
                    .clickable(onClickLabel = "Type a value for $title") { editing = true }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DeckButton({ move(-1) }, Modifier.size(44.dp), description = "Less $title") {
                Text("−", style = Type.readout, color = Bright)
            }
            Track(
                fractionOf(value, range, log),
                color,
                title,
                { fraction ->
                    val raw = valueAt(fraction, range, log)
                    val next = snap?.invoke(raw) ?: if (step != null) Math.round(raw / step) * step else raw
                    onChange(next.coerceIn(range))
                },
                Modifier.weight(1f)
            )
            DeckButton({ move(1) }, Modifier.size(44.dp), description = "More $title") {
                Text("+", style = Type.readout, color = Bright)
            }
        }
    }

    if (editing) {
        NumberDialog(title, "", typedUnit, onDismiss = { editing = false }) { entered ->
            val v = typed(entered)
            if (v.isFinite()) onChange(v.coerceIn(range))
        }
    }
}

@Composable
private fun Track(
    fraction: Float,
    color: Color,
    description: String,
    onFraction: (Float) -> Unit,
    modifier: Modifier
) {
    val set by rememberUpdatedState(onFraction)
    Canvas(
        modifier
            .height(44.dp)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val thumb = 12.dp.toPx()
                    set(((pos.x - thumb / 2) / (size.width - thumb)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val thumb = 12.dp.toPx()
                    set(((change.position.x - thumb / 2) / (size.width - thumb)).coerceIn(0f, 1f))
                }
            }
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { target ->
                    set(target.coerceIn(0f, 1f))
                    true
                }
            }
    ) {
        val thumb = 12.dp.toPx()
        val x = (size.width - thumb) * fraction
        val bar = 8.dp.toPx()
        val top = (size.height - bar) / 2
        drawRect(color, Offset(0f, top), Size(x, bar))
        drawRect(Raised, Offset(x + thumb, top), Size((size.width - x - thumb).coerceAtLeast(0f), bar))
        drawRect(Bright, Offset(x, (size.height - 32.dp.toPx()) / 2), Size(thumb, 32.dp.toPx()))
    }
}

// ---------------------------------------------------------------- dialogs

@Composable
fun DeckDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: String,
    onConfirm: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(Sharp)
                .background(Deck)
                .border(1.dp, Edge, Sharp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = Type.section, color = Bright, modifier = Modifier.lineBox(22.sp))
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
            extra?.invoke()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeckButton(onDismiss, Modifier.weight(1f).heightIn(min = 44.dp)) {
                    Text("Cancel", style = Type.body, color = Dim)
                }
                DeckButton(onConfirm, Modifier.weight(1f).heightIn(min = 44.dp), fill = Surge, line = Surge) {
                    Text(confirm, style = Type.body, color = Bright)
                }
            }
        }
    }
}

/** Decimal entry with a unit on the right. Opens with the keyboard up. */
@Composable
fun NumberField(value: TextFieldValue, onValue: (TextFieldValue) -> Unit, unit: String, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = Type.readout.copy(color = Bright),
        cursorBrush = SolidColor(Arc),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        decorationBox = { field ->
            Row(
                Modifier
                    .border(1.dp, Arc, Sharp)
                    .background(Ink, Sharp)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { field() }
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    Text(unit, style = Type.body, color = Dim)
                }
            }
        }
    )
}

fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

@Composable
fun NumberDialog(
    title: String,
    initial: String,
    unit: String,
    onDismiss: () -> Unit,
    onValue: (Double) -> Unit
) {
    var field by remember { mutableStateOf(TextFieldValue(initial)) }
    fun done() {
        parseNumber(field.text)?.let(onValue)
        onDismiss()
    }
    DeckDialog(title, onDismiss, "Set", ::done) {
        NumberField(field, { field = it }, unit, ::done)
    }
}
