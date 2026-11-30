package de.lefitgenie.scoresheets.game

import androidx.annotation.StringRes
import de.lefitgenie.scoresheets.R

enum class OptionType {
    BOOL, NUMBER, STRING
}

data class GameOption(
    val name: String,
    val value: Any,
    val hidden: Boolean = true
) {
    val type: OptionType
        get() = when (value) {
            is Boolean -> OptionType.BOOL
            is Int -> OptionType.NUMBER
            is String -> OptionType.STRING
            else -> throw IllegalArgumentException(
                "Unsupported option type: ${value::class.simpleName}"
            )
        }
}

@StringRes
fun getOptionResId(optionsname: String): Int? {
    return when (optionsname) {
        "lowestWins" -> R.string.option_lowestWins
        "allowNegative" -> R.string.option_allowNegative
        else -> null
    }
}