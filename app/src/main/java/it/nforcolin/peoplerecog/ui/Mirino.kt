package it.nforcolin.peoplerecog.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Dove la fotocamera ancora non c'è (permesso, primo avvio): sagome di volti dentro il mirino, appena accennate. */
@Composable
internal fun SfondoMirini() {
    Spacer(Modifier.fillMaxSize().drawBehind {
        val d = 1.dp.toPx()
        val segno = Color(0xFF8FD3FF).copy(alpha = .09f)
        val passo = 190 * d
        for (i in 0..(size.height / passo).toInt()) for (lato in 0..1) {
            val c = Offset(size.width * (if (lato == 0) .2f else .8f), (i + lato * .5f + .35f) * passo)
            drawCircle(segno, 20 * d, c - Offset(0f, 10 * d))
            drawArc(segno, 180f, 180f, true, c + Offset(-32 * d, 16 * d), Size(64 * d, 56 * d))
            val m = 52 * d
            for (x in listOf(-1f, 1f)) for (y in listOf(-1f, 1f)) drawPath(
                Path().apply { moveTo(c.x + x * m, c.y + y * m * .55f); lineTo(c.x + x * m, c.y + y * m * .8f); quadraticTo(c.x + x * m, c.y + y * m, c.x + x * m * .8f, c.y + y * m); lineTo(c.x + x * m * .55f, c.y + y * m) },
                segno, style = Stroke(3 * d, cap = StrokeCap.Round),
            )
        }
    })
}
