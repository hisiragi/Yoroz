package com.yoroz.agent.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yoroz.agent.presentation.theme.LocalReducedMotion

/**
 * Dedicated stability boundary isolating experimental Compose Material 3 1.5.0 APIs
 * (LoadingIndicator and MaterialShapes) per Section 3.1 of the design specification.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YorozLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        CircularProgressIndicator(
            modifier = modifier.size(size),
            color = color,
            strokeWidth = 3.dp
        )
    } else {
        LoadingIndicator(
            modifier = modifier.size(size),
            color = color
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YorozExpressiveBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    content: @Composable () -> Unit
) {
    val shape = MaterialShapes.Cookie7Sided.toShape()
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
