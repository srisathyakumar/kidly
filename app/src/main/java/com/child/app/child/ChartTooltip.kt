package com.child.app.child

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
fun ChartTooltip(
    durationText: String,
    xOffset: Int,
    yOffset: Int,
    pointerOffset: androidx.compose.ui.unit.Dp = 0.dp,
    alpha: Float = 1f
) {
    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(xOffset, yOffset),
        properties = PopupProperties(
            clippingEnabled = false,
            focusable = false
        )
    ) {
        ChartTooltipContent(durationText, pointerOffset, alpha)
    }
}

@Composable
fun ChartTooltipContent(
    durationText: String,
    pointerOffset: androidx.compose.ui.unit.Dp = 0.dp,
    alpha: Float = 1f
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(105.dp)
            .graphicsLayer {
                this.alpha = alpha
                this.scaleX = 0.8f + (0.2f * alpha)
                this.scaleY = 0.8f + (0.2f * alpha)

                val pivotFractionX = 0.5f + (pointerOffset.toPx() / size.width)
                this.transformOrigin = TransformOrigin(pivotFractionX, 1f)
            }
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(start = 13.dp, end = 12.dp, top = 13.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "Screen time",
                    fontSize = 12.sp,
                    color = Color(0xFF8E8E93),
                    fontWeight = FontWeight.Normal
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = durationText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
        }
        Canvas(
            modifier = Modifier
                .size(20.dp, 9.dp)
                .offset(x = pointerOffset, y = (-1).dp)
        ) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path, Color.White)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewChartTooltip() {
    Box(modifier = Modifier.padding(20.dp)) {
        ChartTooltipContent(durationText = "2h 30m")
    }
}
