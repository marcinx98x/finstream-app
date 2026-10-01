package com.finstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors

@Composable
fun FinStreamProfileAvatar(
    size: Dp,
    imageUrl: String?,
    name: String,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    showFocusBorder: Boolean = false,
    focusBorderWidth: Dp = 2.dp,
    focusBorderPadding: Dp = 2.dp,
    initialFontSize: TextUnit = 14.sp,
    contentDescription: String? = name,
) {
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showFocusBorder) {
                    Modifier
                        .border(focusBorderWidth, FinStreamColors.TextPrimary, shape)
                        .padding(focusBorderPadding)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(if (imageUrl != null) FinStreamColors.SurfaceElevated else FinStreamColors.Accent),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = initialFontSize,
            )
        }
    }
}
