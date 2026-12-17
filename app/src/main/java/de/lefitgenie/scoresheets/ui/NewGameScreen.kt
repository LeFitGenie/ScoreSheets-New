package de.lefitgenie.scoresheets.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import de.lefitgenie.scoresheets.R
import de.lefitgenie.scoresheets.ScoreSheetsApp
import de.lefitgenie.scoresheets.data.PLAYER_SEPARATOR
import de.lefitgenie.scoresheets.game.GameType
import de.lefitgenie.scoresheets.game.BaseGameRules
import de.lefitgenie.scoresheets.game.OptionType
import de.lefitgenie.scoresheets.game.rulesFor
import de.lefitgenie.scoresheets.game.dynamicOptionString
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NewGameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = getApplication<ScoreSheetsApp>().repository

    /** Ausgewählte Spieler in Spielreihenfolge; überlebt Drehungen des Geräts. */
    val selected = mutableStateListOf<String>()

    val savedPlayers: StateFlow<List<String>> = repository.savedPlayers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Fügt einen Namen hinzu, sofern er gültig und noch nicht vergeben ist. */
    fun add(rawName: String, maxPlayers: Int): Boolean {
        val name = rawName.replace(PLAYER_SEPARATOR, " ").trim()
        val duplicate = selected.any { it.equals(name, ignoreCase = true) }
        if (name.isEmpty() || duplicate || selected.size >= maxPlayers) return false
        selected.add(name)
        return true
    }

    fun remove(name: String) {
        selected.remove(name)
    }

    fun forget(name: String) {
        viewModelScope.launch { repository.forgetPlayer(name) }
    }

    fun start(rules: BaseGameRules, onStarted: (Long) -> Unit) {
        val players = selected.toList()
        viewModelScope.launch {
            onStarted(repository.createSession(rules, players))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewGameScreen(
    type: GameType,
    onBack: () -> Unit,
    onStarted: (Long) -> Unit,
    viewModel: NewGameViewModel = viewModel(),
) {
    val saved by viewModel.savedPlayers.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val selected = viewModel.selected
    val canAdd = selected.size < type.maxPlayers

    fun submit() {
        if (viewModel.add(input, type.maxPlayers)) input = ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(type.titleRes)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            
            val rules = remember(type) { rulesFor(type) }

            val optionValues = remember(rules) {
                mutableStateMapOf<String, Any>().apply {
                    rules.options
                        .filter { !it.hidden }
                        .forEach { option ->
                            put(option.name, option.value)
                        }
                }
            }    
            
            val invalidOptions = rules.options
                .filter { !it.hidden && it.type == OptionType.NUMBER }
                .filter { option ->
                    optionValues[option.name]
                        ?.toString()
                        ?.toIntOrNull() == null
                }
                .map { it.name }

            val optionsValid = invalidOptions.isEmpty()
            
            // Description (if applicable)
            if (rules.options.any { it.name == "customName" }) {
                Text(
                    stringResource(R.string.game_name),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = optionValues["customName"]?.toString()
                            ?: stringResource(rules.type.titleRes),
                        onValueChange = { optionValues["customName"] = it },                        
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.weight(1f),
                    )                
                }
                Spacer(modifier = Modifier.height(4.dp))    
            }
            
            if (rules.options.filter { !it.hidden }.size > 0) {
                Text(
                    text = stringResource(R.string.available_options),
                    style = MaterialTheme.typography.titleSmall,
                )
            }                        
            
            // Game Options (if visible)
            rules.options
                .filter { !it.hidden }
                .forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = dynamicOptionString(option.name),
                            modifier = Modifier.weight(1f),
                            fontSize = 14.sp,
                        )

                        when (option.type) {
                            OptionType.BOOL -> {
                                Checkbox(
                                    checked = optionValues[option.name] as? Boolean
                                        ?: option.value as Boolean,
                                    onCheckedChange = {
                                        optionValues[option.name] = it
                                    }
                                )
                            }

                            OptionType.NUMBER,
                            OptionType.STRING -> {
                                val value = optionValues[option.name]?.toString()
                                    ?: option.value.toString()

                                val invalid = option.type == OptionType.NUMBER &&
                                    value.toIntOrNull() == null

                                OutlinedTextField(
                                    value = value,
                                    onValueChange = {
                                        optionValues[option.name] = it

                                        val targetScore = (
                                            if (option.name == "targetScore") it
                                            else optionValues["targetScore"]?.toString()
                                        )?.toIntOrNull()

                                        val startValue = (
                                            if (option.name == "startValue") it
                                            else optionValues["startValue"]?.toString()
                                        )?.toIntOrNull()

                                        if (targetScore != null && startValue != null &&
                                            targetScore < startValue
                                        ) {
                                            optionValues["allowNegative"] = true
                                        }
                                    },
                                    singleLine = true,
                                    isError = invalid,
                                    supportingText = {
                                        if (invalid) {
                                            Text(
                                                text = stringResource(R.string.invalid),
                                                fontSize = 11.sp,
                                            )
                                        }
                                    },
                                    modifier = Modifier.width(120.dp),
                                    textStyle = LocalTextStyle.current.copy(
                                        fontSize = 14.sp,
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (option.type == OptionType.NUMBER)
                                            KeyboardType.Number
                                        else
                                            KeyboardType.Text,
                                        imeAction = ImeAction.Done,
                                    ),
                                )
                            }
                        }
                    }                    
                }

            Spacer(modifier = Modifier.height(4.dp))            
            
            // Player Name(s)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.replace("\n", "") },
                    label = { Text(stringResource(R.string.player_name)) },
                    singleLine = true,
                    enabled = canAdd,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { submit() }, enabled = canAdd && input.isNotBlank()) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_player))
                }
            }

            val availableSaved = saved.filter { name ->
                selected.none { it.equals(name, ignoreCase = true) }
            }

            if (availableSaved.isNotEmpty()) {
                Text(
                    stringResource(R.string.saved_names),
                    style = MaterialTheme.typography.titleSmall
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    availableSaved.forEach { name ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            InputChip(
                                selected = false,
                                enabled = canAdd,
                                onClick = { viewModel.add(name, type.maxPlayers) },
                                label = { Text(name) },
                            )

                            IconButton(
                                onClick = { viewModel.forget(name) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.forget_name),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.selected_players, selected.size, type.maxPlayers),
                style = MaterialTheme.typography.titleSmall,
            )
            selected.forEachIndexed { index, name ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${index + 1}. $name", modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.remove(name) }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.remove_player))
                    }
                }
            }
            if (selected.size < type.minPlayers) {
                Text(
                    text = stringResource(R.string.min_players_hint, type.minPlayers),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            
            

                        
Spacer(modifier = Modifier.height(4.dp))                                    

            
            Button(                                
                onClick = { 
                    val rules = rulesFor(type)
                    rules.updateOptions(optionValues.toMap())
                    viewModel.start(rules, onStarted) 
                    },
                enabled = selected.size >= type.minPlayers && optionsValid,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.start_game))
            }
        }
    }
}


