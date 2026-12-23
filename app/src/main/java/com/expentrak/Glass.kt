package com.expentrak

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Gold = Color(0xFFE9CF98)
val Ink = Color(0xFF12102A)

fun Modifier.glass(radius: Int = 28): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return clip(shape)
        .background(Brush.linearGradient(listOf(Color.White.copy(.17f), Color.White.copy(.05f))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.55f), Color.White.copy(.04f), Color.White.copy(.25f))), shape)
}

fun Modifier.bounce(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .9f else 1f, spring(dampingRatio = .35f, stiffness = 500f), label = "bounce")
    graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

@Composable
fun GlassButton(label: String, modifier: Modifier = Modifier, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.bounce(onClick).glass(22)
            .background(if (selected) Gold else Color.Transparent)
            .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) Ink else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}
