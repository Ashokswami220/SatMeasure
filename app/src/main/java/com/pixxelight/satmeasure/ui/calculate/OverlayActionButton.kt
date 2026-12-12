package com.pixxelight.satmeasure.ui.calculate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import com.pixxelight.satmeasure.R

@Composable
internal fun OverlayOutlinedActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = dimensionResource(id = R.dimen.dimen_45),
    enabled: Boolean = true,
    iconTint: Color = Color.Unspecified
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(dimensionResource(id = R.dimen.spacing_huge))
            .width(width),
        shape = RoundedCornerShape(dimensionResource(id = R.dimen.corner_md)),
        contentPadding = PaddingValues(dimensionResource(id = R.dimen.dimen_0))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (iconTint != Color.Unspecified) iconTint else LocalContentColor.current,
                modifier = Modifier.size(dimensionResource(id = R.dimen.icon_md))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
