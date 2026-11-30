package de.lefitgenie.scoresheets.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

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

@Composable
fun dynamicOptionString(optionsname: String): String {
    val context = LocalContext.current
    val resourceName = "option_$optionsname"

    val resId = remember(resourceName) {
        context.resources.getIdentifier(resourceName, "string", context.packageName)
    }

    return if (resId != 0) {
        stringResource(id = resId)
    } else {
        optionsname
    }
}