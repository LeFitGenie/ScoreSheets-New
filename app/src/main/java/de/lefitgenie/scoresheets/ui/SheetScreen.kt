package de.lefitgenie.scoresheets.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import de.lefitgenie.scoresheets.R
import de.lefitgenie.scoresheets.ScoreSheetsApp
import de.lefitgenie.scoresheets.game.Entries
import de.lefitgenie.scoresheets.game.GameRules
import de.lefitgenie.scoresheets.game.BaseGameRules
import de.lefitgenie.scoresheets.game.GameOption
import de.lefitgenie.scoresheets.game.PaschCategory
import de.lefitgenie.scoresheets.game.GameType
import de.lefitgenie.scoresheets.game.FieldType
import de.lefitgenie.scoresheets.game.FieldKind
import de.lefitgenie.scoresheets.game.leaders
import de.lefitgenie.scoresheets.game.rulesFor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp

enum class BorderStyle {
    NONE,
    NORMAL,
    BOLD,
    DOUBLE,
    DOUBLE_BOLD
}

data class SheetUiState(
    val rules: BaseGameRules,
    val players: List<String>,
    val dealerIndex: Int,
    val bidsLocked: Boolean = false,
    val entries: Entries,
)

class SheetViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val repository = getApplication<ScoreSheetsApp>().repository
    private val sessionId: Long = checkNotNull(savedStateHandle["sessionId"])
    private val _bidsLocked = MutableStateFlow(false)

    val state: StateFlow<SheetUiState?> =
        combine(
            repository.game(sessionId),
            repository.entries(sessionId),
            _bidsLocked
        ) { game, entries, bidsLocked ->
            game?.let {
                SheetUiState(                    
                    rules = it.rules,
                    players = it.session.playerNames,
                    bidsLocked = bidsLocked,
                    dealerIndex = it.session.dealerIndex,
                    entries = entries
                )
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            null
        )

    fun saveCell(row: Int, player: Int, values: Map<Int, Int?>) {
        viewModelScope.launch { repository.setCell(sessionId, row, player, values) }
    }

    fun nextDealer() {
        val current = state.value ?: return
        
        viewModelScope.launch {
            repository.setDealer(sessionId, (current.dealerIndex + 1) % current.players.size)
        }
    }
    
    fun clearFields() {
        val current = state.value ?: return        
        
        viewModelScope.launch {
            repository.deleteEntries(sessionId)
        }        
    }
    
    fun deleteSession() {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }
    
    fun lockBids() {
        _bidsLocked.update { !it }
    }
}

private val LabelWidth = 112.dp
private val MinCellWidth = 88.dp
//private val RowHeight = 52.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetScreen(
    onBack: () -> Unit,
    viewModel: SheetViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    
    // System-Zurück abfangen
    BackHandler {
        showSaveDialog = true
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        current?.let { game ->
                            game.rules.optionString("customName")
                                .takeIf { it.isNotBlank() }
                                ?: stringResource(game.rules.type.titleRes)
                        }.orEmpty()
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { showSaveDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    current?.let { game ->
                        when (game.rules.type) {
                            GameType.RUMMY -> {
                                // Rummy-Buttons
                            }

                            GameType.SIXTY_SIX -> {
                                // SixtySix-Buttons
                            }
                            
                            GameType.PIRATES,                                                     
                            GameType.TRICK_BIDDING -> {
                                 // Wizard-Buttons
                                IconButton(
                                    onClick = viewModel::lockBids                                    
                                ) {
                                    Icon(
                                        imageVector = if (current.bidsLocked) {
                                            Icons.Default.Lock
                                        } else {
                                            Icons.Default.LockOpen
                                        },
                                        contentDescription = stringResource(
                                            if (current.bidsLocked) R.string.unlock_bids
                                            else R.string.lock_bids
                                        ),
                                    )
                                }
                            }
                            
                            GameType.PASCH -> {
                                // Pasch-Buttons
                            }

                            GameType.PHASE_TEN -> {
                                // Pasch-Buttons
                            }
                            
                            GameType.FREE -> {
                                // Free Game-Buttons
                            }
                        }

                        // Spielübergreifende Aktion(en)
                        if (game.players.size > 1 && game.rules.optionBoolean("hasDealer")) {
                            IconButton(onClick = viewModel::nextDealer) {
                                Icon(
                                    Icons.Default.SkipNext,
                                    contentDescription = stringResource(R.string.next_dealer)
                                )
                            }
                        }
                        
                        IconButton(onClick = { showResetDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.clear)
                            )
                        }
                    }
                }
            )
        },
    ) { padding ->
        if (current != null) {
            SheetTable(
                state = current,
                onCellClick = { row, player -> editing = row to player },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        }
    }
    
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text(stringResource(R.string.reset_game_title))
            },
            text = {
                Text(stringResource(R.string.reset_game_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearFields()
                        showResetDialog = false
                    }
                ) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }    
    
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.exit_game)) },
            text = { Text(stringResource(R.string.save_session)) },
            confirmButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    // Session speichern
                    onBack()
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deleteSession()
                        showSaveDialog = false
                        onBack()
                    }) {
                        Text(stringResource(R.string.clear))
                    }
                    TextButton(onClick = {
                        showSaveDialog = false
                    }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }    

    val target = editing
    if (current != null && target != null) {
        val rules = current.rules
        EditDialog(
            rules = rules,
            row = target.first,
            title = "${current.players[target.second]} – ${rowLabel(rules, target.first)}",
            entries = current.entries,
            player = target.second,
            bidsLocked = current.bidsLocked,
            onDismiss = { editing = null },
            onSave = { values ->
                viewModel.saveCell(target.first, target.second, values)
                editing = null
            },
        )
    }
}

@Composable
private fun infoBubble(prefix: String, index: Int): String {
    val context = LocalContext.current
    val resourceName = "info_${prefix}${index.toString().padStart(2, '0')}"

    val resourceId = remember(index) {
        context.resources.getIdentifier(
            resourceName,
            "string",
            context.packageName
        )
    }

    return if (resourceId != 0) {
        stringResource(resourceId)
    } else {
        ""
    }
}

@Composable
private fun rowLabel(rules: GameRules, row: Int): String {
    val category = rules.paschCategory(row)
    return if (category != null) {
        stringResource(category.labelRes())
    } else {
        stringResource(R.string.round_n, row + 1)
    }
}

@Composable
private fun SheetTable(
    state: SheetUiState,
    onCellClick: (row: Int, player: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rules = state.rules
    val playerCount = state.players.size
    val rowCount = rules.rowCount(playerCount, state.entries)
    
    val rows = (0 until rowCount).filter { row ->
        when (rules.paschCategory(row)) {
            PaschCategory.EXTRA_BONUS ->
                rules.optionBoolean("showExtraBonus")

            PaschCategory.ONE_PAIR,
            PaschCategory.TWO_PAIR ->
                rules.optionBoolean("yatzyRules")

            else -> true
        }
    }
    
    val startValue = rules.optionInt("startValue").coerceAtLeast(0)
    
    val totals = List(playerCount) { rules.total(it, playerCount, state.entries, startValue) }
    val winners = leaders(totals, rules.optionBoolean("lowestWins"), hasEntries = !state.entries.isEmpty)
    
    val subtotalRows = if (rules.type == GameType.PASCH) {
        (PaschCategory.ONES.ordinal..PaschCategory.SIXES.ordinal).toList()
    } else {
        emptyList()
    }

    BoxWithConstraints(modifier) {
        val contentWidth = maxOf(maxWidth, LabelWidth + MinCellWidth * playerCount)
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            Column(Modifier.width(contentWidth).fillMaxHeight()) {
                HeaderRow(state)
                LazyColumn(Modifier.weight(1f)) {
                   items(rows.size) { index ->
                        val row = rows[index]

                        // Zusätzliche Zwischensumme vor UPPER_BONUS
                        if (
                            subtotalRows.isNotEmpty() &&
                            rules.paschCategory(row) == PaschCategory.UPPER_BONUS
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(rules.type.rowHeight)
                            ) {
                                LabelCell(stringResource(R.string.subtotal),true)

                                for (player in 0 until playerCount) {
                                    SumCell(
                                        value = rules.subtotal(
                                            player = player,
                                            playerCount = playerCount,
                                            entries = state.entries,
                                            rows = subtotalRows,
                                        ) ?: 0
                                    )
                                }
                            }
                        }

                        // Normale Spielzeile
                        Row(Modifier.fillMaxWidth().height(rules.type.rowHeight)) {
                            LabelCell(rowLabel(rules, row))

                            for (player in 0 until playerCount) {
                                ScoreCell(
                                    rules = rules,
                                    row = row,
                                    player = player,
                                    playerCount = playerCount,
                                    entries = state.entries,
                                    onClick = { onCellClick(row, player) },
                                )
                            }
                        }
                    }
                }
                TotalsRow(rules, totals, winners)
            }
        }
    }
}

@Composable
private fun Modifier.cellBorder(
    top: BorderStyle = BorderStyle.NORMAL,
    bottom: BorderStyle = BorderStyle.NORMAL,
    start: BorderStyle = BorderStyle.NORMAL,
    end: BorderStyle = BorderStyle.NORMAL,
    boldStrokeWidth: Dp = 2.dp,
    regularStrokeWidth: Dp = 0.5.dp,
    doubleLineGap: Dp = 2.dp,
    boldColor: Color = MaterialTheme.colorScheme.outline,
    regularColor: Color = MaterialTheme.colorScheme.outlineVariant
): Modifier = this.drawWithContent {
    drawContent()

    val boldPx = boldStrokeWidth.toPx()
    val regularPx = regularStrokeWidth.toPx()
    val gapPx = doubleLineGap.toPx()

    fun drawSide(
        style: BorderStyle,
        horizontal: Boolean,
        atEnd: Boolean
    ) {
        if (style == BorderStyle.NONE) return

        val isBold = style == BorderStyle.BOLD ||
                style == BorderStyle.DOUBLE_BOLD

        val isDouble = style == BorderStyle.DOUBLE ||
                style == BorderStyle.DOUBLE_BOLD

        val stroke = if (isBold) boldPx else regularPx
        val color = if (isBold) boldColor else regularColor
        val lineCount = if (isDouble) 2 else 1

        val totalThickness = lineCount * stroke + (lineCount - 1) * gapPx

        val offset = when {
            horizontal && atEnd -> size.height - totalThickness / 2f
            !horizontal && atEnd -> size.width - totalThickness / 2f
            else -> totalThickness / 2f
        }

        repeat(lineCount) { index ->
            val position = offset +
                    index * (stroke + gapPx) -
                    (lineCount - 1) * (stroke + gapPx) / 2f

            if (horizontal) {
                drawLine(
                    color = color,
                    start = Offset(0f, position),
                    end = Offset(size.width, position),
                    strokeWidth = stroke
                )
            } else {
                drawLine(
                    color = color,
                    start = Offset(position, 0f),
                    end = Offset(position, size.height),
                    strokeWidth = stroke
                )
            }
        }
    }

    drawSide(top, horizontal = true, atEnd = false)
    drawSide(bottom, horizontal = true, atEnd = true)
    drawSide(start, horizontal = false, atEnd = false)
    drawSide(end, horizontal = false, atEnd = true)
}

@Composable
private fun HeaderRow(state: SheetUiState) {
    val dealerDescription = stringResource(R.string.dealer)
    var showInfoBubblePlayer by remember { mutableStateOf(-1) }

    val headerHeight = if (state.rules.type == GameType.PHASE_TEN) {
        56.dp
    } else {
        state.rules.type.rowHeight
    }

    val successField = state.rules.fields.indexOf(FieldKind.SUCCESS)
    val rowCount = state.rules.rowCount(state.players.size, state.entries)

    val successCounts = state.players.indices.map { player ->
        if (successField < 0) {
            0
        } else {
            (0 until rowCount).count { row ->
                (state.entries[row, successField, player] ?: 0) > 0
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight)
    ) {
        Box(
            modifier = Modifier
                .width(LabelWidth)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .cellBorder(bottom = BorderStyle.BOLD)
        )

        state.players.forEachIndexed { index, name ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .cellBorder(bottom = BorderStyle.BOLD)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Column(                    
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxHeight()
                        .then(
                            if (state.rules.type == GameType.PHASE_TEN) {
                                Modifier.clickable {
                                    showInfoBubblePlayer =
                                        if (showInfoBubblePlayer == index) -1 else index
                                }
                            } else {
                                Modifier
                            }
                        )   
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (state.rules.type == GameType.PHASE_TEN) {
                        Text(
                            text = "${stringResource(R.string.phase_counter)}: ${successCounts[index] + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )                    
                    }
                }
                
                if (showInfoBubblePlayer == index) {
                    Popup(
                        onDismissRequest = { showInfoBubblePlayer = -1 }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            tonalElevation = 6.dp,
                            shadowElevation = 6.dp,
                            modifier = Modifier.padding(8.dp)
                                .clickable {
                                showInfoBubblePlayer = -1
                            }
                        ) {
                            Text(
                                text = infoBubble("p", successCounts[index] + if (state.rules.optionBoolean("masterRules")) 11 else 1),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (
                    index == state.dealerIndex &&
                    state.players.size > 1 &&
                    state.rules.optionBoolean("hasDealer")
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(18.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                CircleShape
                            )
                            .semantics {
                                contentDescription = dealerDescription
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "D",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.LabelCell(text: String, bold: Boolean = false) {
    Box(
        modifier = Modifier
            .width(LabelWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .cellBorder(end = BorderStyle.BOLD)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RowScope.ScoreCell(
    rules: GameRules,
    row: Int,
    player: Int,
    playerCount: Int,
    entries: Entries,
    onClick: () -> Unit,
) {
    val score = rules.rowScore(row, player, playerCount, entries)
    val detail = cellDetail(rules, row, player, entries)
    val success = rules.fields.indexOf(FieldKind.SUCCESS).takeIf { it >= 0 }?.let { entries[row, it, player] == 1 } == true
    val fieldType = rules.fieldType(row)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(
                    if (success) Color(0xFFE2F2E5)
                    else if (fieldType == FieldType.READONLY)
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    else Color.Transparent
                )
                .cellBorder()
                .then(
                    if (fieldType != FieldType.READONLY)
                        Modifier.clickable(onClick = onClick)
                    else
                        Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }

            if (rules.type == GameType.PASCH && score == 0) {
                Image(
                    painter = painterResource(R.drawable.ic_strike_out),
                    contentDescription = stringResource(R.string.strike_out),
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Text(
                    text = score?.toString().orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RowScope.SumCell(value: Int) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .cellBorder(BorderStyle.BOLD)
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

/** Kleine Zusatzzeile bei Spielen mit mehreren Feldern, z. B. "2/1" für Ansage und Stiche. */
private fun cellDetail(rules: GameRules, row: Int, player: Int, entries: Entries): String? {
    if (rules.fields.count {it != FieldKind.SUCCESS} < 2) return null
    
    fun valueOf(kind: FieldKind): Int? {
        val index = rules.fields.indexOf(kind)
        return index.takeIf { it >= 0 }
            ?.let { entries[row, it, player] }
    }
    
    val first = entries[row, 0, player]
    val second = entries[row, 1, player]
    
    val bonus = valueOf(FieldKind.BONUS)
    
    if (first == null && second == null && bonus == null) return null
    
    val main = "${first ?: "–"}/${second ?: "–"}"
    
    return if (bonus != null && bonus != 0) "$main +$bonus" else main
}

@Composable
private fun TotalsRow(rules: GameRules, totals: List<Int>, winners: Set<Int>) {
    val reachedDescription = stringResource(R.string.target_reached)
    Row(Modifier.fillMaxWidth().height(rules.type.rowHeight)) {
                                
        Box(
            modifier = Modifier
                .width(LabelWidth)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .cellBorder(BorderStyle.DOUBLE_BOLD)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(R.string.total),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
                    
        totals.forEachIndexed { index, total ->
            val isLeader = index in winners
            
            val targetScore = rules.optionInt("targetScore") ?: -1
            val startValue = rules.optionInt("startValue") ?: -1

            val reached = if (targetScore >= 0) {
                if (startValue > targetScore) {
                    total <= targetScore
                } else {
                    total >= targetScore
                }
            } else {
                false
            }            
                        
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (isLeader) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    )
                    .cellBorder(BorderStyle.DOUBLE_BOLD),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (reached) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = reachedDescription,
                            modifier = Modifier.padding(start = 4.dp).size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun sanitize(input: String, allowNegative: Boolean): String {
    val negative = allowNegative && input.startsWith("-")
    val digits = input.filter { it.isDigit() }.take(6)
    return if (negative) "-$digits" else digits
}

@Composable
private fun EditDialog(
    rules: GameRules,
    row: Int,
    title: String,
    entries: Entries,
    player: Int,
    bidsLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<Int, Int?>) -> Unit,
) {
    val texts = remember {
        mutableStateListOf<String>().apply {
            rules.fields.indices.forEach { add(entries[row, it, player]?.toString().orEmpty()) }
        }
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    
    // Pro Feld: gültig, wenn leer oder eine Zahl im erlaubten Bereich.
    val valid = rules.fields.indices.map { field ->
        val text = texts[field]
        if (text.isEmpty()) {
            true
        } else {
            val value = text.toIntOrNull()            
            val min = if (rules.optionBoolean("allowNegative")) Int.MIN_VALUE else 0
            val max = rules.maxValue(row, field) ?: Int.MAX_VALUE
            value != null && value in min..max && rules.isValid(row, value)
        }
    }

    if(rules.fieldType(row) == FieldType.SPECIAL && rules.type == GameType.PASCH && texts[0].isNullOrEmpty()) {
        texts[0] = rules.maxValue(row, 0)?.toString().orEmpty()
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rules.fields.forEachIndexed { field, kind ->
                    val allowNegative = rules.optionBoolean("allowNegative")
                    val max = rules.maxValue(row, field)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        
                        when (kind) {
                            FieldKind.SUCCESS -> {
                                Text(
                                    text = stringResource(kind.labelRes()),
                                    modifier = Modifier.weight(1f),
                                    fontSize = 14.sp,
                                )
                                
                                Checkbox(
                                    checked = (texts[field].toIntOrNull() ?: 0) > 0,                                                                                
                                    onCheckedChange = {
                                        texts[field] = if (it) "1" else "0"
                                    },
                                )
                            }
                            else -> {
                                OutlinedTextField(
                                    value = texts[field],
                                    onValueChange = { texts[field] = sanitize(it, allowNegative) },
                                    label = { Text(stringResource(kind.labelRes())) },
                                    singleLine = true,
                                    readOnly = rules.fieldType(row) == FieldType.SPECIAL || (kind == FieldKind.BID && bidsLocked),
                                    isError = !valid[field],                                
                                    supportingText = if (!valid[field] && max != null) {
                                        { Text(stringResource(R.string.out_of_range, if (allowNegative) Int.MIN_VALUE else 0, max)) }
                                    } else {
                                        null
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (field == 0) Modifier.focusRequester(focusRequester) else Modifier),
                                )
                                if (allowNegative) {
                                    TextButton(onClick = {
                                        val text = texts[field]
                                        texts[field] = if (text.startsWith("-")) text.drop(1) else "-$text"
                                    }) { Text("±") }
                                }
                            }
                        }                                                
                    }
                }
                if (rules.type == GameType.RUMMY) {
                    TextButton(onClick = {
                        val value = texts[0].toIntOrNull() ?: 0
                        texts[0] = (value * 2).toString()
                    }) { Text("×2  " + stringResource(R.string.double_score)) }
                }
                if (rules.type == GameType.PASCH) {
                    if (rules.fieldType(row) == FieldType.SPECIAL) {
                        if (texts[0] == "0" || texts[0].isEmpty()) {
                            TextButton(
                                onClick = {
                                    texts[0] = rules.maxValue(row, 0)?.toString().orEmpty()
                                }
                            ) {
                                Text(stringResource(R.string.default_value, rules.maxValue(row, 0) ?: 0))
                            }
                        } else {
                            TextButton(
                                onClick = { texts[0] = "0" }
                            ) {
                                Text(stringResource(R.string.strike_out))
                            }
                        }
                    } else {
                        TextButton(
                            onClick = { texts[0] = "0" }
                        ) {
                            Text(stringResource(R.string.strike_out))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid.all { it },
                onClick = {
                    onSave(texts.mapIndexed { field, text -> field to text.toIntOrNull() }.toMap())
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(rules.fields.indices.associateWith { null }) }) {
                    Text(stringResource(R.string.clear))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}
