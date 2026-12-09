package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.example.ui.components.PhosphorIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.ui.components.AppChrome
import com.example.ui.components.GradientTopBar
import com.example.ui.components.scrollableTitleSpace
import com.example.ui.components.titleScrollOffset
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entities.SavingsActionType
import com.example.data.local.entities.SavingsTransactionEntity
import com.example.data.local.entities.SavingsType
import com.example.data.local.entities.UserEntity
import com.example.data.local.entities.SavingsGoalEntity
import com.example.data.model.GoalsSummary
import com.example.data.model.MonthlySavingsContribution
import com.example.data.model.SavingsGoalInput
import com.example.data.model.SavingsCalculator
import com.example.data.model.SavingsTransactionInput
import com.example.ui.components.AdultMoneyCard
import com.example.ui.components.ChoicePill
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmergencyFundCard
import com.example.ui.components.GoalContributionSheet
import com.example.ui.components.GoalFundingCard
import com.example.ui.components.SavingsGoalCard
import com.example.ui.components.SavingsGoalFormSheet
import com.example.ui.components.formatMoney
import com.example.ui.theme.MintGreen
import com.example.ui.theme.EmergencyChartAmber
import com.example.ui.theme.EmergencyGold
import com.example.ui.theme.EmergencyShield
import com.example.ui.theme.EmergencyVault
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

private enum class HistoryFilter(val label: String, val savingsType: String?) {
    ALL("All", null),
    ADULT("Adult Money", SavingsType.ADULT_MONEY),
    EMERGENCY("Emergency Fund", SavingsType.EMERGENCY_FUND)
}

private data class GoalFormRequest(val existing: SavingsGoalEntity?)

private data class DialogRequest(
    val existing: SavingsTransactionEntity?,
    val savingsType: String,
    val transactionType: String
)

@Composable
fun SavingsScreen(
    currentUser: UserEntity?,
    savingsTransactions: List<SavingsTransactionEntity>,
    adultMoneyBalance: Double,
    emergencyFundBalance: Double,
    goalsSummary: GoalsSummary,
    onAddSavingsTransaction: (SavingsTransactionInput) -> Unit,
    onUpdateSavingsTransaction: (id: Long, input: SavingsTransactionInput) -> Unit,
    onDeleteSavingsTransaction: (id: Long) -> Unit,
    onAddGoal: (SavingsGoalInput, startingAmount: Double) -> Unit,
    onUpdateGoal: (id: Long, input: SavingsGoalInput) -> Unit,
    onDeleteGoal: (id: Long) -> Unit,
    onContributeToGoal: (goalId: Long, transactionType: String, amount: Double, note: String) -> String?,
    modifier: Modifier = Modifier
) {
    val currency = currentUser?.currencySymbol ?: "₹"
    var dialogRequest by remember { mutableStateOf<DialogRequest?>(null) }
    var pendingDelete by remember { mutableStateOf<SavingsTransactionEntity?>(null) }
    var historyFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var goalFormRequest by remember { mutableStateOf<GoalFormRequest?>(null) }
    var contributingTo by remember { mutableStateOf<Long?>(null) }
    var pendingGoalDelete by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val listState = rememberLazyListState()
    val itemSpacing = 12.dp

    val monthly = remember(savingsTransactions) { SavingsCalculator.monthlyContributions(savingsTransactions) }
    val filteredHistory = historyFilter.savingsType?.let { type ->
        savingsTransactions.filter { it.savingsType == type }
    } ?: savingsTransactions

    fun openNew(type: String, action: String) {
        dialogRequest = DialogRequest(existing = null, savingsType = type, transactionType = action)
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = AppChrome.scrollableTitleTopPadding - itemSpacing,
            bottom = AppChrome.BottomContentPadding
        ),
        modifier = Modifier
            .fillMaxSize()
            .testTag("savings_screen")
    ) {
        scrollableTitleSpace()
        item {
            TotalSavingsCard(
                adultMoney = adultMoneyBalance,
                emergencyFund = emergencyFundBalance,
                currency = currency
            )
        }

        item {
            AdultMoneyCard(
                balance = adultMoneyBalance,
                currency = currency,
                onAdd = { openNew(SavingsType.ADULT_MONEY, SavingsActionType.DEPOSIT) },
                onWithdraw = { openNew(SavingsType.ADULT_MONEY, SavingsActionType.WITHDRAWAL) }
            )
        }

        item {
            EmergencyFundCard(
                balance = emergencyFundBalance,
                currency = currency,
                onAdd = { openNew(SavingsType.EMERGENCY_FUND, SavingsActionType.DEPOSIT) },
                onWithdraw = { openNew(SavingsType.EMERGENCY_FUND, SavingsActionType.WITHDRAWAL) }
            )
        }

        item {
            GoalsSectionHeader(
                goalCount = goalsSummary.goals.size,
                onAdd = { goalFormRequest = GoalFormRequest(existing = null) }
            )
        }

        if (goalsSummary.hasGoals) {
            item {
                GoalFundingCard(
                    funding = goalsSummary.funding,
                    emergencyFundBalance = emergencyFundBalance,
                    currency = currency
                )
            }

            items(goalsSummary.goals, key = { goal -> "goal_" + goal.id }) { progress ->
                SavingsGoalCard(
                    progress = progress,
                    currency = currency,
                    onClick = { contributingTo = progress.id }
                )
            }
        } else {
            item {
                EmptyGoalsCard(onAdd = { goalFormRequest = GoalFormRequest(existing = null) })
            }
        }

        item {
            ContributionsChartCard(monthly = monthly, currency = currency)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SAVINGS HISTORY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HistoryFilter.entries.forEach { filter ->
                        ChoicePill(
                            label = filter.label,
                            selected = historyFilter == filter,
                            accent = Color.White,
                            onClick = { historyFilter = filter },
                            modifier = Modifier.testTag("savings_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredHistory.isEmpty()) {
            item {
                Text(
                    text = if (savingsTransactions.isEmpty())
                        "No savings activity yet. Use + Add on either card to start."
                    else
                        "No ${historyFilter.label} activity yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(filteredHistory, key = { it.id }) { tx ->
                SavingsHistoryRow(
                    transaction = tx,
                    currency = currency,
                    dateText = dateFormat.format(Date(tx.date)),
                    onEdit = {
                        dialogRequest = DialogRequest(tx, tx.savingsType, tx.transactionType)
                    },
                    onDelete = { pendingDelete = tx }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.navigationBarsPadding().height(48.dp))
        }
    }
    GradientTopBar(
        title = "Savings",
        titleScrollOffset = listState::titleScrollOffset,
        modifier = Modifier.align(Alignment.TopCenter)
    )
    }


    dialogRequest?.let { request ->
        SavingsTransactionDialog(
            request = request,
            currency = currency,
            allTransactions = savingsTransactions,
            onDismiss = { dialogRequest = null },
            onSave = { input ->
                val existing = request.existing
                if (existing != null) onUpdateSavingsTransaction(existing.id, input) else onAddSavingsTransaction(input)
                dialogRequest = null
            }
        )
    }

    goalFormRequest?.let { request ->
        SavingsGoalFormSheet(
            initialGoal = request.existing,
            funding = goalsSummary.funding,
            currency = currency,
            onDismiss = { goalFormRequest = null },
            onSave = { input, startingAmount ->
                val existing = request.existing
                if (existing != null) onUpdateGoal(existing.id, input) else onAddGoal(input, startingAmount)
                goalFormRequest = null
            },
            onDelete = request.existing?.let { goal ->
                {
                    goalFormRequest = null
                    pendingGoalDelete = goal
                }
            }
        )
    }

    contributingTo?.let { goalId ->
        val progress = goalsSummary.goals.find { it.id == goalId }
        if (progress == null) {
            contributingTo = null
        } else {
            GoalContributionSheet(
                progress = progress,
                funding = goalsSummary.funding,
                currency = currency,
                onDismiss = { contributingTo = null },
                onContribute = { type, amount, note ->
                    onContributeToGoal(goalId, type, amount, note)
                },
                onEdit = {
                    contributingTo = null
                    goalFormRequest = GoalFormRequest(existing = progress.goal)
                }
            )
        }
    }

    pendingGoalDelete?.let { goal ->
        AlertDialog(
            onDismissRequest = { pendingGoalDelete = null },
            title = { Text("Delete this goal?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "\"" + goal.title + "\" and its contribution history are removed. The money goes back " +
                        "to unallocated Adult Money; your savings balances do not change."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGoal(goal.id)
                        pendingGoalDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingGoalDelete = null }) { Text("Cancel") }
            }
        )
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete savings record?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove \"${tx.title}\" (${formatMoney(currency, tx.amount)}) from " +
                        "${savingsTypeName(tx.savingsType)} history? The balance will be recalculated."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSavingsTransaction(tx.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GoalsSectionHeader(goalCount: Int, onAdd: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "SAVINGS GOALS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (goalCount > 0) {
                Text(
                    text = "$goalCount ${if (goalCount == 1) "goal" else "goals"} funded by Adult Money",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
        Button(
            onClick = onAdd,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .height(32.dp)
                .testTag("add_goal_button")
        ) {
            Text("+ Goal", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun EmptyGoalsCard(onAdd: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("goals_empty_card")
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Nothing earmarked yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "A goal claims part of your Adult Money - a phone, a GPU, a trip - and tracks how close it is. The Emergency Fund stays out of it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAdd,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                modifier = Modifier.testTag("goals_empty_add")
            ) {
                Text("+ Create a Goal", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun savingsTypeName(type: String) =
    if (type == SavingsType.EMERGENCY_FUND) "Emergency Fund" else "Adult Money"

@Composable
private fun adultSeriesColor(): Color = MintGreen

@Composable
private fun TotalSavingsCard(adultMoney: Double, emergencyFund: Double, currency: String) {
    val adultAmount = adultMoney.coerceAtLeast(0.0)
    val emergencyAmount = emergencyFund.coerceAtLeast(0.0)
    val total = adultAmount + emergencyAmount
    val adultColor = adultSeriesColor()
    var activeSector by remember { mutableStateOf("TOTAL") }

    val adultPercent = if (total > 0) (adultAmount / total * 100) else 0.0
    val emergencyPercent = if (total > 0) (emergencyAmount / total * 100) else 0.0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("total_savings_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL SAVINGS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (activeSector != "TOTAL") {
                    TextButton(onClick = { activeSector = "TOTAL" }) {
                        Text(
                            text = "Reset View",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
            }

            // Interactive Donut Active Chart
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(total, adultAmount, emergencyAmount) {
                            detectTapGestures { offset ->
                                if (total <= 0) return@detectTapGestures
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val dx = offset.x - center.x
                                val dy = offset.y - center.y
                                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                if (angle < 0) angle += 360f
                                val adjustedAngle = (angle + 90f) % 360f
                                val adultSweep = (adultAmount / total * 360.0).toFloat()

                                activeSector = if (adjustedAngle <= adultSweep) {
                                    if (activeSector == "ADULT") "TOTAL" else "ADULT"
                                } else {
                                    if (activeSector == "EMERGENCY") "TOTAL" else "EMERGENCY"
                                }
                            }
                        }
                ) {
                    val sizePx = size.minDimension
                    val centerPx = Offset(size.width / 2f, size.height / 2f)

                    if (total <= 0) {
                        drawCircle(
                            color = Color.Gray.copy(alpha = 0.2f),
                            radius = (sizePx / 2f) - 16.dp.toPx(),
                            center = centerPx,
                            style = Stroke(width = 20.dp.toPx())
                        )
                    } else {
                        val baseRadius = (sizePx / 2f) - 22.dp.toPx()
                        val adultSweep = (adultAmount / total * 360.0).toFloat()
                        val emergencySweep = 360f - adultSweep

                        val gapDeg = if (adultAmount > 0 && emergencyAmount > 0) 4f else 0f
                        val startAngle = -90f

                        // Adult Money Arc
                        if (adultAmount > 0) {
                            val isActive = activeSector == "ADULT"
                            val strokeW = if (isActive) 28.dp.toPx() else 20.dp.toPx()
                            val radius = if (isActive) baseRadius + 4.dp.toPx() else baseRadius
                            val arcSize = Size(radius * 2, radius * 2)
                            val topLeft = Offset(centerPx.x - radius, centerPx.y - radius)

                            drawArc(
                                color = adultColor,
                                startAngle = startAngle + gapDeg / 2f,
                                sweepAngle = (adultSweep - gapDeg).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }

                        // Emergency Fund Arc
                        if (emergencyAmount > 0) {
                            val isActive = activeSector == "EMERGENCY"
                            val strokeW = if (isActive) 28.dp.toPx() else 20.dp.toPx()
                            val radius = if (isActive) baseRadius + 4.dp.toPx() else baseRadius
                            val arcSize = Size(radius * 2, radius * 2)
                            val topLeft = Offset(centerPx.x - radius, centerPx.y - radius)

                            drawArc(
                                color = EmergencyChartAmber,
                                startAngle = startAngle + adultSweep + gapDeg / 2f,
                                sweepAngle = (emergencySweep - gapDeg).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Center Hole Display
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    val labelText = when (activeSector) {
                        "ADULT" -> "Adult Money"
                        "EMERGENCY" -> "Emergency Fund"
                        else -> "Total Savings"
                    }
                    val amountValue = when (activeSector) {
                        "ADULT" -> adultAmount
                        "EMERGENCY" -> emergencyAmount
                        else -> total
                    }
                    val subText = when (activeSector) {
                        "ADULT" -> "${String.format(Locale.getDefault(), "%.1f", adultPercent)}% of total"
                        "EMERGENCY" -> "${String.format(Locale.getDefault(), "%.1f", emergencyPercent)}% of total"
                        else -> "Tap chart to inspect"
                    }

                    Text(
                        text = labelText.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = when (activeSector) {
                            "ADULT" -> adultColor
                            "EMERGENCY" -> EmergencyChartAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatMoney(currency, amountValue),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 24.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("total_savings_amount")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontSize = 11.sp
                    )
                }
            }

            // Interactive Legend Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DonutLegendChip(
                    label = "Adult Money",
                    amount = formatMoney(currency, adultAmount),
                    percent = "${String.format(Locale.getDefault(), "%.0f", adultPercent)}%",
                    color = adultColor,
                    isActive = activeSector == "ADULT",
                    onClick = {
                        activeSector = if (activeSector == "ADULT") "TOTAL" else "ADULT"
                    },
                    modifier = Modifier.weight(1f)
                )

                DonutLegendChip(
                    label = "Emergency Fund",
                    amount = formatMoney(currency, emergencyAmount),
                    percent = "${String.format(Locale.getDefault(), "%.0f", emergencyPercent)}%",
                    color = EmergencyChartAmber,
                    isActive = activeSector == "EMERGENCY",
                    onClick = {
                        activeSector = if (activeSector == "EMERGENCY") "TOTAL" else "EMERGENCY"
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DonutLegendChip(
    label: String,
    amount: String,
    percent: String,
    color: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        border = if (isActive) BorderStroke(1.5.dp, color) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = amount,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Black),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = color.copy(alpha = 0.15f),
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text(
                        text = percent,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = color,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ContributionsChartCard(monthly: List<MonthlySavingsContribution>, currency: String) {
    var selectedIndex by remember(monthly.size) { mutableIntStateOf(monthly.lastIndex) }
    val adultColor = adultSeriesColor()
    val baselineColor = MaterialTheme.colorScheme.outlineVariant
    val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    val hasData = monthly.any { it.adultMoney != 0.0 || it.emergencyFund != 0.0 }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_contributions_chart")
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(
                    text = "Contributions over time",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendSwatch(adultColor, "Adult Money")
                LegendSwatch(EmergencyChartAmber, "Emergency Fund")
            }

            if (!hasData) {
                Text(
                    text = "Your monthly contributions will appear here once you add savings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val maxPositive = monthly.maxOf { maxOf(it.adultMoney, it.emergencyFund, 0.0) }
                val maxNegative = monthly.maxOf { maxOf(-it.adultMoney, -it.emergencyFund, 0.0) }
                val range = (maxPositive + maxNegative).takeIf { it > 0 } ?: 1.0

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(monthly) {
                            detectTapGestures { offset ->
                                val slot = size.width / monthly.size.toFloat()
                                selectedIndex = (offset.x / slot).toInt().coerceIn(0, monthly.lastIndex)
                            }
                        }
                        .semantics {
                            contentDescription = monthly.joinToString("; ") {
                                "${it.label}: Adult Money ${signedMoney(currency, it.adultMoney)}, " +
                                    "Emergency Fund ${signedMoney(currency, it.emergencyFund)}"
                            }
                        }
                ) {
                    val slotWidth = size.width / monthly.size
                    val baselineY = (size.height * (maxPositive / range)).toFloat()
                    val barWidth = minOf(slotWidth * 0.26f, 14.dp.toPx())
                    val gap = 2.dp.toPx()
                    val radius = 4.dp.toPx()

                    fun drawBar(centerX: Float, value: Double, color: Color) {
                        if (value == 0.0) return
                        val length = (abs(value) / range * size.height).toFloat().coerceAtLeast(2.dp.toPx())
                        val top = if (value > 0) baselineY - length else baselineY
                        val rect = androidx.compose.ui.geometry.Rect(Offset(centerX - barWidth / 2, top), Size(barWidth, length))
                        // Rounded at the data end only; square where the bar meets the baseline.
                        val corner = CornerRadius(radius, radius)
                        val roundRect = if (value > 0) {
                            RoundRect(rect, topLeft = corner, topRight = corner, bottomRight = CornerRadius.Zero, bottomLeft = CornerRadius.Zero)
                        } else {
                            RoundRect(rect, topLeft = CornerRadius.Zero, topRight = CornerRadius.Zero, bottomRight = corner, bottomLeft = corner)
                        }
                        drawPath(Path().apply { addRoundRect(roundRect) }, color)
                    }

                    monthly.forEachIndexed { index, month ->
                        val slotLeft = index * slotWidth
                        if (index == selectedIndex) {
                            drawRoundRect(
                                color = highlightColor,
                                topLeft = Offset(slotLeft + 2.dp.toPx(), 0f),
                                size = Size(slotWidth - 4.dp.toPx(), size.height),
                                cornerRadius = CornerRadius(8.dp.toPx())
                            )
                        }
                        val center = slotLeft + slotWidth / 2
                        drawBar(center - gap / 2 - barWidth / 2, month.adultMoney, adultColor)
                        drawBar(center + gap / 2 + barWidth / 2, month.emergencyFund, EmergencyChartAmber)
                    }

                    drawLine(
                        color = baselineColor,
                        start = Offset(0f, baselineY),
                        end = Offset(size.width, baselineY),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    monthly.forEachIndexed { index, month ->
                        Text(
                            text = month.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (index == selectedIndex) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (index == selectedIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedIndex = index }
                        )
                    }
                }

                monthly.getOrNull(selectedIndex)?.let { month ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = month.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ReadoutRow(adultColor, "Adult Money", signedMoney(currency, month.adultMoney))
                        ReadoutRow(EmergencyChartAmber, "Emergency Fund", signedMoney(currency, month.emergencyFund))
                    }
                }
            }
        }
    }
}

private fun signedMoney(currency: String, amount: Double): String = when {
    amount > 0 -> "+${formatMoney(currency, amount)}"
    amount < 0 -> "−${formatMoney(currency, amount)}"
    else -> formatMoney(currency, 0.0)
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReadoutRow(color: Color, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendSwatch(color, label)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SavingsHistoryRow(
    transaction: SavingsTransactionEntity,
    currency: String,
    dateText: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isDeposit = transaction.transactionType == SavingsActionType.DEPOSIT

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 8.dp)
            .testTag("savings_tx_${transaction.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${savingsTypeName(transaction.savingsType)} • ${if (isDeposit) "Deposit" else "Withdrawal"} • $dateText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!transaction.affectsAvailableMoney) {
                Text(
                    text = if (isDeposit) "Existing savings · not from Available Money" else "Spent directly · not returned to Available Money",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (transaction.notes.isNotBlank()) {
                Text(
                    text = "“${transaction.notes}”",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${if (isDeposit) "+" else "−"}${formatMoney(currency, transaction.amount)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                color = if (isDeposit) Color(0xFF10B981) else Color(0xFFFF6B6B)
            )
            IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = PhosphorIcons.Bold.PencilSimple,
                    contentDescription = "Edit savings record",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = PhosphorIcons.Bold.Trash,
                    contentDescription = "Delete savings record",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SavingsTransactionDialog(
    request: DialogRequest,
    currency: String,
    allTransactions: List<SavingsTransactionEntity>,
    onDismiss: () -> Unit,
    onSave: (SavingsTransactionInput) -> Unit
) {
    val existing = request.existing
    var savingsType by remember { mutableStateOf(request.savingsType) }
    var transactionType by remember { mutableStateOf(request.transactionType) }
    var amountText by remember {
        mutableStateOf(existing?.amount?.toLong()?.toString() ?: "")
    }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: System.currentTimeMillis()) }
    var affectsAvailable by remember { mutableStateOf(existing?.affectsAvailableMoney ?: true) }
    var confirmEmergencyWithdrawal by remember { mutableStateOf(false) }

    val isEmergency = savingsType == SavingsType.EMERGENCY_FUND
    val isDeposit = transactionType == SavingsActionType.DEPOSIT
    val amount = amountText.toDoubleOrNull() ?: 0.0
    val typeName = savingsTypeName(savingsType)

    // Balance of the selected pot as if this record did not exist yet (so edits can reuse their own amount).
    val balanceWithoutThis = SavingsCalculator.balance(
        allTransactions.filter { it.id != existing?.id },
        savingsType
    )
    val candidate = SavingsTransactionEntity(
        id = existing?.id ?: 0,
        userId = existing?.userId ?: 0,
        savingsType = savingsType,
        transactionType = transactionType,
        amount = amount,
        title = title,
        date = date
    )
    val negativeType = if (amount > 0) {
        SavingsCalculator.typeThatWouldGoNegative(allTransactions, existing?.id, candidate)
    } else null
    val error = when {
        amountText.isNotEmpty() && amount <= 0 -> "Enter an amount greater than zero"
        negativeType != null && negativeType == savingsType && !isDeposit ->
            "Only ${formatMoney(currency, balanceWithoutThis)} available in $typeName"
        negativeType != null -> "This change would make ${savingsTypeName(negativeType)} negative"
        else -> null
    }
    val canSave = amount > 0 && error == null

    fun buildInput() = SavingsTransactionInput(
        savingsType = savingsType,
        transactionType = transactionType,
        amount = amount,
        title = title.trim().ifBlank { if (isDeposit) "Deposit" else "Withdrawal" },
        notes = notes.trim(),
        date = date,
        affectsAvailableMoney = affectsAvailable
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    existing != null -> "Edit savings record"
                    isDeposit -> "Add to $typeName"
                    else -> "Withdraw from $typeName"
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black)
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(
                        label = "💳 Adult Money",
                        selected = !isEmergency,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { savingsType = SavingsType.ADULT_MONEY },
                        modifier = Modifier.testTag("dialog_type_adult")
                    )
                    ChoicePill(
                        label = "🛡️ Emergency",
                        selected = isEmergency,
                        accent = EmergencyShield,
                        selectedContentColor = EmergencyVault,
                        onClick = { savingsType = SavingsType.EMERGENCY_FUND },
                        modifier = Modifier.testTag("dialog_type_emergency")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(
                        label = "+ Add",
                        selected = isDeposit,
                        accent = Color(0xFF10B981),
                        onClick = { transactionType = SavingsActionType.DEPOSIT }
                    )
                    ChoicePill(
                        label = "− Withdraw",
                        selected = !isDeposit,
                        accent = Color(0xFFFF6B6B),
                        onClick = { transactionType = SavingsActionType.WITHDRAWAL }
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        if (it.all { c -> c.isDigit() }) amountText = it
                    },
                    label = { Text("Amount") },
                    prefix = { Text("$currency ") },
                    supportingText = {
                        Text(error ?: "$typeName balance: ${formatMoney(currency, balanceWithoutThis)}")
                    },
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_amount")
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text(if (isDeposit) "e.g. Monthly transfer" else "e.g. New headphones") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                DatePickerField(
                    label = "Date",
                    date = date,
                    onDateChange = { picked -> picked?.let { date = it } }
                )

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDeposit) "Take from Available Money" else "Return to Available Money",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (isDeposit) {
                                if (affectsAvailable) "Your Available Money goes down by this amount"
                                else "Money you already had saved elsewhere"
                            } else {
                                if (affectsAvailable) "Your Available Money goes up by this amount"
                                else "Spent directly from savings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = affectsAvailable, onCheckedChange = { affectsAvailable = it })
                }

                if (isEmergency && !isDeposit) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmergencyVault,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🔒 The Emergency Fund is protected. Only withdraw for a genuine emergency.",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmergencyGold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isEmergency && !isDeposit) confirmEmergencyWithdrawal = true else onSave(buildInput())
                },
                enabled = canSave,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("dialog_save")
            ) { Text(if (existing != null) "Save changes" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (confirmEmergencyWithdrawal) {
        AlertDialog(
            onDismissRequest = { confirmEmergencyWithdrawal = false },
            containerColor = EmergencyVault,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("🛡️ Use your Emergency Fund?", fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "You are about to withdraw ${formatMoney(currency, amount)} from protected savings. " +
                        "This money is meant for real emergencies, not wishlist purchases."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmergencyWithdrawal = false
                        onSave(buildInput())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyShield, contentColor = EmergencyVault),
                    modifier = Modifier.testTag("confirm_emergency_withdrawal")
                ) { Text("Yes, it's an emergency", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmergencyWithdrawal = false }) {
                    Text("Keep it protected", color = EmergencyGold)
                }
            }
        )
    }
}
