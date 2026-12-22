package com.github.avbox.osc.ui.page

import com.github.avbox.osc.ui.components.glassTopBarSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.github.avbox.osc.ui.components.LocalTopBarGlassBackdrop
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.R

@Composable
internal fun HomeSearchButton(diameter: Dp, iconScale: Float, onClick: () -> Unit) {
    val surface = if (LocalTopBarGlassBackdrop.current == null) {
        Modifier.background(Color(0xB3242530))
    } else {
        Modifier.glassTopBarSurface(CircleShape, Color(0xB3242530), pressEffect = false,
            surfaceTint = Color(0x85242530))
    }
    Box(
        modifier = Modifier.size(diameter)
            .clip(CircleShape)
            .then(surface)
            .border(1.dp, Color.White.copy(alpha = .48f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_home_search),
            contentDescription = stringResource(R.string.common_search),
            tint = Color.White,
            modifier = Modifier.size((26.dp * iconScale).coerceIn(18.dp, diameter * .6f)),
        )
    }
}
