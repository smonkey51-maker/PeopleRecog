package it.nforcolin.peoplerecog.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.dp

/** Solo la luce lungo i bordi, dal più largo e scuro al più stretto e acceso. */
internal fun Modifier.bordiAccesi(colore: Color, forma: RoundedCornerShape): Modifier =
    innerShadow(forma, Shadow(radius = 64.dp, color = lerp(colore, Color.Black, 0.45f), spread = 6.dp))
        .innerShadow(forma, Shadow(radius = 26.dp, color = colore.copy(alpha = 0.75f), spread = 1.dp))
        .innerShadow(forma, Shadow(radius = 7.dp, color = lerp(colore, Color.White, 0.3f)))
