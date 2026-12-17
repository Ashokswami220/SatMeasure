package com.pixxelight.satmeasure.ui.map.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixxelight.satmeasure.R
import kotlin.math.abs

@Composable
fun TargetCrosshair(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = stringResource(id = R.string.cd_target),
            tint = Color.Red,
            modifier = Modifier
                .size(dimensionResource(id = R.dimen.icon_xl))
                .offset(y = (-24).dp)
        )
    }
}

@Composable
fun CompassButton(
    bearingProvider: () -> Float,
    onResetNorth: () -> Unit
) {
    val isVisible by remember { derivedStateOf { abs(bearingProvider()) > 1f } }
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        FloatingActionButton(
            onClick = onResetNorth,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = CircleShape,
            modifier = Modifier.size(dimensionResource(id = R.dimen.button_height))
        ) {
            Icon(
                painter = painterResource(id = R.drawable.compass_logo),
                contentDescription = stringResource(id = R.string.cd_reset_north),
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(dimensionResource(id = R.dimen.spacing_xl))
                    .graphicsLayer { rotationZ = -bearingProvider() }
            )
        }
    }
}

@Composable
fun Toggle3DButton(
    is3DMode: Boolean,
    onToggle: () -> Unit
) {
    FloatingActionButton(
        onClick = onToggle,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = if (is3DMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        modifier = Modifier.size(dimensionResource(id = R.dimen.button_height))
    ) {
        Text(
            text = if (is3DMode) "3D" else "2D",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
    }
}

@Composable
fun MyLocationButton(
    onClick: () -> Unit
) {
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        modifier = Modifier.size(dimensionResource(id = R.dimen.button_height))
    ) {
        Icon(
            imageVector = Icons.Outlined.MyLocation,
            contentDescription = stringResource(id = R.string.cd_my_location)
        )
    }
}
