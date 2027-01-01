package io.github.wisdomkm.loafledger.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun QuantityStepper(
    quantity: Int,
    onMinus: () -> Unit,
    onAdd: () -> Unit,
    form: Boolean = false,
    onType: ((Int) -> Unit)? = null,
) {
    val visual = if (form) 38.dp else 30.dp
    val glyphWidth = if (form) 44.dp else 40.dp
    val symbolSize = if (form) 18.sp else 17.sp
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Row(
            Modifier
                .heightIn(min = 44.dp)
                .drawBehind {
                    val pill = visual.toPx()
                    val inset = if (form) 0f else 4.dp.toPx()
                    val top = (size.height - pill) / 2f
                    drawRoundRect(
                        color = LoafInk.StepperFill,
                        topLeft = Offset(inset, top),
                        size = Size((size.width - inset * 2f).coerceAtLeast(0f), pill),
                        cornerRadius = CornerRadius(pill / 2f, pill / 2f),
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepGlyph("−", onMinus, glyphWidth, symbolSize)
            if (form && onType != null) {
                StepField(quantity, onType, visual)
            } else {
                Text(
                    quantity.toString(),
                    modifier = Modifier.widthIn(min = if (form) 36.dp else 24.dp),
                    color = LoafInk.Ink,
                    fontSize = if (form) 16.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            StepGlyph("+", onAdd, glyphWidth, symbolSize)
        }
    }
}

@Composable
private fun StepGlyph(symbol: String, onClick: () -> Unit, width: Dp, symbolSize: TextUnit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.82f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "stepper-glyph-scale",
    )
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .widthIn(min = width)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            color = LoafInk.Ink.copy(alpha = if (pressed) 0.42f else 1f),
            fontSize = symbolSize,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale),
        )
    }
}

@Composable
private fun StepField(quantity: Int, onType: (Int) -> Unit, visual: Dp) {
    var text by remember(quantity) { mutableStateOf(quantity.toString()) }
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(4)
            text = digits
            val parsed = digits.toIntOrNull()
            if (parsed != null && parsed >= 1) onType(parsed)
        },
        modifier = Modifier.widthIn(min = 36.dp, max = 64.dp).heightIn(min = visual),
        singleLine = true,
        textStyle = TextStyle(
            color = LoafInk.Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum",
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        cursorBrush = SolidColor(LoafInk.CrustPrimary),
        decorationBox = { inner ->
            Box(
                Modifier.widthIn(min = 36.dp, max = 64.dp).heightIn(min = visual),
                contentAlignment = Alignment.Center,
            ) { inner() }
        },
    )
}
