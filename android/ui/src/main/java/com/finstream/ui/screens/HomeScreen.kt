package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finstream.ui.components.FinStreamTopBar
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.android.core.viewmodel.HomeViewModel
import com.finstream.designsystem.components.ContentRow
import com.finstream.designsystem.components.HeroBanner
import com.finstream.designsystem.components.HeroVariant
import com.finstream.designsystem.components.HomeSkeleton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.resolveDetailNavigationTarget
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.shouldShowResume
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeScreen(
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onMyListClick: () -> Unit = {},
    showTopBar: Boolean = true,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val appLanguage by Strings.languageFlow.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        when {
            state.isLoading -> HomeSkeleton()
            state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = state.error ?: S(Strings.StringKey.ERROR_GENERIC), color = FinStreamColors.Accent)
            }
            else -> {
                val data = state.data!!
                val newEpisodeSeriesIds = data.newEpisodeSeriesIds
                val newEpisodeLabel = S(Strings.StringKey.NEW_EPISODE)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Box {
                        data.heroItem?.let { hero ->
                            HeroBanner(
                                title = hero.name,
                                overview = hero.overview,
                                backdropUrl = viewModel.backdropUrl(hero),
                                logoUrl = viewModel.logoUrl(hero),
                                variant = HeroVariant.Mobile,
                                metadataParts = viewModel.metadataParts(hero),
                                onPlayClick = {
                                    onPlayClick(hero.id, hero.resumePlaybackTicks())
                                },
                                onInfoClick = { onItemClick(hero.resolveDetailNavigationTarget()) },
                                playLabel = if (hero.shouldShowResume()) {
                                    S(Strings.StringKey.RESUME)
                                } else {
                                    S(Strings.StringKey.PLAY)
                                },
                                infoLabel = S(Strings.StringKey.MORE_INFO),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (showTopBar) {
                            FinStreamTopBar(
                                onSearchClick = onSearchClick,
                                onMyListClick = onMyListClick,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                    data.rows.forEach { row ->
                        val showNewEpisodeBadge = row.titleKey != "row_my_list" && row.titleKey != "row_recently_watched"
                        val catalogType = CatalogType.fromRowId(row.id)
                        ContentRow(
                            title = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                                viewModel.rowTitle(row)
                            },
                            items = row.items.map { item ->
                                viewModel.toPosterItem(
                                    item = item,
                                    newEpisodeSeriesIds = newEpisodeSeriesIds,
                                    enableNewEpisodeBadge = showNewEpisodeBadge,
                                )
                            },
                            wideAspect = false,
                            contentPaddingStart = FinStreamDimens.ScreenPadding,
                            onViewAllClick = catalogType?.let { type -> { onViewAllCatalog(type) } },
                            viewAllLabel = if (catalogType != null) S(Strings.StringKey.VIEW_ALL) else null,
                            onItemClick = { item ->
                                val media = row.items.firstOrNull { it.id == item.id }
                                onItemClick(
                                    media?.resolveDetailNavigationTarget()
                                        ?: DetailNavigationTarget(item.id),
                                )
                            },
                            recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                            newEpisodeLabel = newEpisodeLabel,
                            modifier = Modifier.padding(top = FinStreamDimens.RowSpacing),
                        )
                    }
                }
            }
        }
    }
}
