package de.lefitgenie.scoresheets.game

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

fun getOptionString(optionsname: String): String {
    val resId = when (optionsname) {
        "lowestWins" -> R.string.option_lowestWins
        "allowNegative" -> R.string.option_allowNegative        
        else -> null
    }
    return if (resId != null) stringResource(id = resId) else optionsname
}