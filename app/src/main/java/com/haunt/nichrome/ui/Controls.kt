package com.haunt.nichrome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.min

// ---------------------------------------------------------------- text

/**
 * Gives one line of text exactly [height] and centres it there. Compose won't shrink a line below
 * the font's own metrics, which would cut the bottom off large numbers.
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
    val Mount = listOf(IconLayer("M3 5v14M21 5v14M3 12h18", stroke = 2f))
    val Chart = listOf(IconLayer("M3 3v18h18M6 17c5 0 8-3 13-12", stroke = 2f))
    val Battery = listOf(
        IconLayer("M9 2h6v3H9zM6 6h12v16H6z"),
        IconLayer("m13 9-4 6h3l-1 5 4-7h-3z", color = Needle)
    )
    val Warning = listOf(
        IconLayer("M12 3 2 21h20z"),
        IconLayer("M11 10h2v5h-2zM11 17h2v2h-2z", color = Needle)
    )
    val Stop = listOf(
        IconLayer("M8 2h8l6 6v8l-6 6H8l-6-6V8z"),
        IconLayer("M11 6h2v8h-2zM11 16h2v2h-2z", color = Needle)
    )
    val Check = listOf(
        IconLayer(circlePath(12f, 12f, 10f)),
        IconLayer("m7 12 3.5 3.5L17 9", stroke = 2.4f, color = Needle)
    )
    val Pencil = listOf(IconLayer("m4 20 1-5L16 4l4 4L9 19z", stroke = 2f))
    val Chevron = listOf(IconLayer("m9 5 7 7-7 7", stroke = 2.4f))
    val Minus = listOf(IconLayer("M5 12h14", stroke = 2.6f))
    val Plus = listOf(IconLayer("M5 12h14M12 5v14", stroke = 2.6f))
    val Close = listOf(IconLayer("M6 6l12 12M18 6 6 18", stroke = 2.4f))

    // Mount tiles, drawn on a 32 x 20 grid.
    val Straight = listOf(IconLayer("M2 10h28M2 4v12M30 4v12", stroke = 2f))
    val Coil = listOf(8f, 13f, 18f, 23f).map {
        IconLayer("M${it - 3} 10a3 7 0 1 0 6 0a3 7 0 1 0 -6 0z", stroke = 2f)
    }
    val Foam = listOf(IconLayer("M4 2v16M28 2v16M4 6h24m-18 4h12v8H10z", stroke = 2f))
    val Insulated = listOf(
        IconLayer("M3 3h26v14H3zM3 10h26", stroke = 2f),
        IconLayer(circlePath(16f, 10f, 3f))
    )
}

// ---------------------------------------------------------------- buttons and choices

/** Flat outlined box that acts as a button. */
@Composable
fun PineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Color.Transparent,
    line: Color = Bough,
    lineWidth: Dp = 1.dp,
    description: String? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .clip(Corner)
            .background(fill)
            .border(lineWidth, line, Corner)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** A labelled button in one line. [filled] makes it the main action. */
@Composable
fun TextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    color: Color = Copper
) {
    PineButton(
        onClick,
        modifier.heightIn(min = 44.dp),
        fill = if (filled) Copper else Color.Transparent,
        line = if (filled) Copper else Bough
    ) {
        Text(text, style = Type.action, color = if (filled) Pine else color, maxLines = 1, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

/** A tile among a few choices. The picked one gets a copper outline. */
@Composable
fun Choice(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val picked = selected
    PineButton(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = picked },
        fill = if (selected) Needle else Color.Transparent,
        line = if (selected) Copper else Bough,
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
            .height(44.dp)
            .clip(Corner)
            .border(1.dp, Bough, Corner)
            .padding(4.dp)
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(SmallCorner)
                    .background(if (on) Copper else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center
            ) {
                Text(label(option), style = Type.action, color = if (on) Pine else Sage, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------- slider

private const val HOLD_MS = 450L
private const val REPEAT_MS = 90L

/** A − or + that keeps stepping while it is held down. */
@Composable
private fun StepButton(icon: List<IconLayer>, description: String, size: Dp, onStep: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val step by rememberUpdatedState(onStep)
    // Set while a hold has been stepping, so letting go doesn't add one more.
    val repeated = remember { BooleanArray(1) }
    LaunchedEffect(interactions) {
        interactions.interactions.collectLatest {
            if (it is PressInteraction.Press) {
                repeated[0] = false
                delay(HOLD_MS)
                while (true) {
                    repeated[0] = true
                    step()
                    delay(REPEAT_MS)
                }
            } else if (it is PressInteraction.Cancel) {
                repeated[0] = false
            }
        }
    }
    Box(
        Modifier
            .size(48.dp, size)
            .clip(Corner)
            .background(Needle)
            .clickable(interactions, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button) {
                if (!repeated[0]) step()
                repeated[0] = false
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { Glyph(icon, Cream, Modifier.size(22.dp)) }
}

/**
 * Titled slider with -/+ steps and a value that can be tapped and typed.
 * [typed] converts the number typed in the shown unit back to the stored unit.
 */
@Composable
fun SliderBlock(
    title: String,
    display: String,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    log: Boolean = false,
    step: Double? = null,
    nudge: ((Double, Int) -> Double)? = null,
    snap: ((Double) -> Double)? = null,
    detail: String? = null,
    compact: Boolean = false,
    typedUnit: String = "",
    typed: (Double) -> Double = { it }
) {
    var editing by remember { mutableStateOf(false) }
    val trackHeight = if (compact) 44.dp else 48.dp

    fun move(direction: Int) {
        val next = nudge?.invoke(value, direction)
            ?: if (step != null) value + direction * step else value * (1 + direction * 0.02)
        onChange(next.coerceIn(range))
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Type.label, color = Cream, maxLines = 1, modifier = Modifier.weight(1f))
            Row(
                Modifier
                    .height(if (compact) 30.dp else 36.dp)
                    .clip(Corner)
                    .border(1.dp, Bough, Corner)
                    .clickable(onClickLabel = "Type a value for $title") { editing = true }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(display, style = Type.value, color = Cream, maxLines = 1)
                if (detail != null) {
                    Text(detail, style = Type.small, color = Sage, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
                Spacer(Modifier.width(8.dp))
                Glyph(Icons.Pencil, Sage, Modifier.size(14.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepButton(Icons.Minus, "Less $title", trackHeight) { move(-1) }
            Track(
                fractionOf(value, range, log),
                title,
                { fraction ->
                    val raw = valueAt(fraction, range, log)
                    val next = snap?.invoke(raw) ?: if (step != null) Math.round(raw / step) * step else raw
                    onChange(next.coerceIn(range))
                },
                Modifier.weight(1f).height(trackHeight)
            )
            StepButton(Icons.Plus, "More $title", trackHeight) { move(1) }
        }
    }

    if (editing) {
        NumberDialog(title, "", typedUnit, onDismiss = { editing = false }) { entered ->
            val v = typed(entered)
            if (v.isFinite()) onChange(v.coerceIn(range))
        }
    }
}

private val ThumbSize = 28.dp

@Composable
private fun Track(
    fraction: Float,
    description: String,
    onFraction: (Float) -> Unit,
    modifier: Modifier
) {
    val set by rememberUpdatedState(onFraction)
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val thumb = ThumbSize.toPx()
                    set(((pos.x - thumb / 2) / (size.width - thumb)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val thumb = ThumbSize.toPx()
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
        val radius = ThumbSize.toPx() / 2
        val x = radius + (size.width - radius * 2) * fraction
        val bar = 8.dp.toPx()
        val top = (size.height - bar) / 2
        val round = CornerRadius(bar / 2)
        drawRoundRect(Bough, Offset(0f, top), Size(size.width, bar), round)
        drawRoundRect(Copper, Offset(0f, top), Size(x, bar), round)
        drawCircle(Copper, radius, Offset(x, size.height / 2))
    }
}

// ---------------------------------------------------------------- dialogs

@Composable
fun PineDialog(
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
                .clip(Corner)
                .background(Needle)
                .border(1.dp, Bough, Corner)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = Type.title, color = Cream)
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
            extra?.invoke()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton("Cancel", onDismiss, Modifier.weight(1f), color = Sage)
                TextButton(confirm, onConfirm, Modifier.weight(1f), filled = true)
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
        textStyle = Type.value.copy(color = Cream),
        cursorBrush = SolidColor(Copper),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        decorationBox = { field ->
            Row(
                Modifier
                    .border(1.dp, Copper, Corner)
                    .background(Pine, Corner)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { field() }
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    Text(unit, style = Type.body, color = Sage)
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
    PineDialog(title, onDismiss, "Set", ::done) {
        NumberField(field, { field = it }, unit, ::done)
    }
}
