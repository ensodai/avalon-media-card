package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

import androidx.compose.runtime.Composable
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_episodes_count_few_fmt
import avalonmediacard.client.generated.resources.details_episodes_count_many_fmt
import avalonmediacard.client.generated.resources.details_episodes_count_single_fmt
import avalonmediacard.client.generated.resources.details_seasons_count_few_fmt
import avalonmediacard.client.generated.resources.details_seasons_count_many_fmt
import avalonmediacard.client.generated.resources.details_seasons_count_single_fmt
import avalonmediacard.client.generated.resources.details_seasons_specials
import avalonmediacard.client.generated.resources.player_season_fmt
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val PLURAL_MOD_10 = 10
private const val PLURAL_MOD_100 = 100
private const val PLURAL_TEEN_START = 11
private const val PLURAL_TEEN_END = 19
private const val PLURAL_FEW_START = 2
private const val PLURAL_FEW_END = 4

internal fun getPluralSeasonRes(count: Int): StringResource {
    val mod10 = count % PLURAL_MOD_10
    val mod100 = count % PLURAL_MOD_100
    return when {
        mod100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> Res.string.details_seasons_count_many_fmt
        mod10 == 1 -> Res.string.details_seasons_count_single_fmt
        mod10 in PLURAL_FEW_START..PLURAL_FEW_END -> Res.string.details_seasons_count_few_fmt
        else -> Res.string.details_seasons_count_many_fmt
    }
}

internal fun getPluralEpisodeRes(count: Int): StringResource {
    val mod10 = count % PLURAL_MOD_10
    val mod100 = count % PLURAL_MOD_100
    return when {
        mod100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> Res.string.details_episodes_count_many_fmt
        mod10 == 1 -> Res.string.details_episodes_count_single_fmt
        mod10 in PLURAL_FEW_START..PLURAL_FEW_END -> Res.string.details_episodes_count_few_fmt
        else -> Res.string.details_episodes_count_many_fmt
    }
}

@Composable
internal fun getSeasonDisplayName(season: SeasonItem): String = if (season.seasonNumber == 0) {
    stringResource(Res.string.details_seasons_specials)
} else {
    stringResource(Res.string.player_season_fmt, season.seasonNumber)
}
