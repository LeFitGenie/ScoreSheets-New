package de.lefitgenie.scoresheets.game

import de.lefitgenie.scoresheets.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * Die unterstützten Spiele. [id] wird in der Datenbank gespeichert und darf sich nie ändern.
 */
enum class GameType(
    val id: String,
    val minPlayers: Int,
    val maxPlayers: Int,
    val rowHeight: Dp,
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
) {
    RUMMY(
        "rummy", 2, 8, 52.dp,
        R.string.game_rummy,
        R.drawable.ic_playing_cards
    ),
    SIXTY_SIX(
        "sixty_six", 2, 4, 52.dp,
        R.string.game_sixty_six,
        R.drawable.ic_playing_cards
    ),
    PIRATES(
        "pirates", 2, 8, 52.dp,
        R.string.game_pirates,
        R.drawable.ic_pirate
    ),
    TRICK_BIDDING(
        "trick_bidding", 3, 6, 52.dp,
        R.string.game_trick_bidding,
        R.drawable.ic_wizard_hat
    ),
    PASCH(
        "pasch", 1, 8, 52.dp,
        R.string.game_pasch,
        R.drawable.ic_dice
    ),
    PHASE_TEN(
        "phase_ten", 2, 6, 52.dp,
        R.string.game_phase_ten,
        R.drawable.ic_color_cards
    ),    
    FREE(
        "free", 1, 8, 52.dp,
        R.string.game_free,
        R.drawable.ic_meeple
    );

    companion object {
        fun fromId(id: String): GameType =
            entries.firstOrNull { it.id == id } ?: FREE
    }
}
