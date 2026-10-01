package com.finstream.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.finstream.designsystem.resources.Res
import com.finstream.designsystem.resources.rank_1
import com.finstream.designsystem.resources.rank_10
import com.finstream.designsystem.resources.rank_2
import com.finstream.designsystem.resources.rank_3
import com.finstream.designsystem.resources.rank_4
import com.finstream.designsystem.resources.rank_5
import com.finstream.designsystem.resources.rank_6
import com.finstream.designsystem.resources.rank_7
import com.finstream.designsystem.resources.rank_8
import com.finstream.designsystem.resources.rank_9
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private fun rankDrawable(rank: Int): DrawableResource = when (rank) {
    1 -> Res.drawable.rank_1
    2 -> Res.drawable.rank_2
    3 -> Res.drawable.rank_3
    4 -> Res.drawable.rank_4
    5 -> Res.drawable.rank_5
    6 -> Res.drawable.rank_6
    7 -> Res.drawable.rank_7
    8 -> Res.drawable.rank_8
    9 -> Res.drawable.rank_9
    10 -> Res.drawable.rank_10
    else -> Res.drawable.rank_1
}

@Composable
fun Top10RankImage(
    rank: Int,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(rankDrawable(rank)),
        contentDescription = rank.toString(),
        contentScale = ContentScale.FillHeight,
        modifier = modifier.height(height),
    )
}
