package de.lefitgenie.scoresheets.data

import de.lefitgenie.scoresheets.game.BaseGameRules
import de.lefitgenie.scoresheets.game.GameOption
import de.lefitgenie.scoresheets.game.OptionType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
private data class StoredGameOption(
    val name: String,
    val value: String,
    val type: String,
)

private val json = Json

fun serializeOptions(rules: BaseGameRules): String {
    val stored = rules.options.map {
        StoredGameOption(
            name = it.name,
            value = it.value.toString(),
            type = it.type.name,
        )
    }

    return json.encodeToString(stored)
}

fun deserializeOptions(value: String): Map<String, Any> {
    return json.decodeFromString<List<StoredGameOption>>(value)
        .associate { option ->
            option.name to when (OptionType.valueOf(option.type)) {
                OptionType.BOOL -> option.value.toBoolean()
                OptionType.NUMBER -> option.value.toInt()
                OptionType.STRING -> option.value
            }
        }
}