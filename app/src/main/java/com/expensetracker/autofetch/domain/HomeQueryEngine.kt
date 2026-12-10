package com.expensetracker.autofetch.domain

import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.NoteChecklistHelper
import com.expensetracker.autofetch.model.NoteEntity
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.model.TaskEntity
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionType
import com.expensetracker.autofetch.ui.screens.appCategories
import com.expensetracker.autofetch.ui.screens.splitwise.formatInr
import com.expensetracker.autofetch.ui.viewmodel.KhatabookUiState
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class QueryResultItem(
    val badge: String,
    val title: String,
    val subtitle: String,
    val trailingValue: String,
    val targetTab: Int
)

data class HomeQueryResult(
    val headline: String,
    val subtext: String,
    val primaryTab: Int?,
    val primaryActionLabel: String?,
    val items: List<QueryResultItem>
)

object HomeQueryEngine {

    private val stopWords = setOf(
        "what", "whats", "what's", "which", "who", "whom", "whose", "where", "when", "why",
        "how", "much", "many", "did", "do", "does", "done", "i", "me", "my", "we", "our", "us",
        "you", "your", "is", "are", "was", "were", "am", "be", "been", "can", "could", "will",
        "would", "should", "have", "has", "had", "the", "a", "an", "in", "on", "at", "for",
        "to", "of", "from", "with", "by", "about", "all", "any", "some", "every", "each",
        "other", "others", "there", "here", "right", "now", "currently", "current", "please",
        "show", "tell", "find", "get", "getting", "got", "give", "gave", "giving", "list",
        "fetch", "display", "details", "summary", "breakdown", "report", "total", "sum",
        "average", "avg", "count", "number", "spend", "spent", "spending", "expense", "expenses",
        "paid", "pay", "paying", "payment", "payments", "cost", "costs", "costing", "price",
        "prices", "bought", "buy", "purchase", "purchased", "used", "using", "via", "through",
        "made", "make", "only", "just", "during", "within", "into", "onto", "then", "also",
        "even", "still", "category", "categories", "cat", "transaction", "transactions", "tx",
        "order", "orders", "item", "items", "record", "records", "entry", "entries", "amount",
        "amounts", "money", "rupee", "rupees", "rs", "inr", "task", "tasks",
        "reminder", "reminders", "health", "medical", "illness", "splitwise", "split", "splits",
        "this", "that", "these", "those", "last", "past", "previous", "today", "yesterday",
        "day", "days", "daily", "month", "months", "monthly", "week", "weeks", "weekly",
        "year", "years", "yearly", "time", "overall", "ever", "highest",
        "largest", "biggest", "max", "top", "recent", "latest", "pending", "overdue",
        "completed", "due", "owe", "owes", "owed", "balance", "balances", "active", "ongoing",
        "medicine", "medicines", "med", "meds", "hospital", "doctor", "profile", "profiles",
        "income", "credit", "credited", "earned", "refund", "debit", "debited", "above", "over",
        "more", "greater", "exceeding", "beyond", "below", "under", "less", "between", "than",
        "and", "vs", "versus", "compare", "comparison", "diff", "difference", "unsettled",
        "settled", "settle", "trip", "group", "groups", "friend", "friends"
    )

    private val categoryAliases: Map<String, List<String>> = mapOf(
        "Travel" to listOf("travel", "travels", "travelling", "traveling"),
        "Veg" to listOf("veg", "veggie", "veggies", "vegetable", "vegetables"),
        "Dairy" to listOf("dairy"),
        "Home Needs" to listOf("home needs", "home need"),
        "Food" to listOf("food", "foods"),
        "Personal Care" to listOf("personal care"),
        "Fruits" to listOf("fruits", "fruit"),
        "Snacks" to listOf("snacks", "snack"),
        "Pooja" to listOf("pooja", "puja"),
        "Monthly Commitment" to listOf("monthly commitment", "monthly commitments", "commitment", "commitments"),
        "Yearly Commitment" to listOf("yearly commitment", "yearly commitments"),
        "Stationary" to listOf("stationary", "stationery"),
        "Groceries" to listOf("groceries", "grocery"),
        "Toys" to listOf("toys", "toy"),
        "Entertainment" to listOf("entertainment"),
        "Vehicle" to listOf("vehicle", "vehicles"),
        "Bill Payment" to listOf("bill payment", "bill payments", "bills", "bill"),
        "Medical" to listOf("medical"),
        "Dry Fruits" to listOf("dry fruits", "dry fruit"),
        "Recharge" to listOf("recharge", "recharges"),
        "Gift" to listOf("gift", "gifts"),
        "Office Party" to listOf("office party")
    )

    private val querySynonyms: Map<String, List<String>> = mapOf(
        "fuel" to listOf("fuel", "petrol", "diesel", "cng", "hpcl", "bpcl", "indian oil", "iocl", "shell", "bharat petroleum", "hp pay", "nayara"),
        "petrol" to listOf("petrol", "fuel", "diesel", "hpcl", "bpcl", "indian oil", "iocl", "shell", "bharat petroleum", "hp pay", "nayara"),
        "diesel" to listOf("diesel", "fuel", "petrol", "hpcl", "bpcl", "indian oil", "iocl", "shell", "bharat petroleum", "hp pay", "nayara"),
        "cab" to listOf("cab", "taxi", "uber", "ola", "rapido", "auto", "namma yatri"),
        "taxi" to listOf("taxi", "cab", "uber", "ola", "rapido", "auto", "namma yatri"),
        "coffee" to listOf("coffee", "chai", "tea", "starbucks", "cafe", "espresso", "cappuccino"),
        "tea" to listOf("tea", "chai", "coffee", "cafe"),
        "grocery" to listOf("grocery", "groceries", "blinkit", "zepto", "bigbasket", "instamart", "dmart", "kirana"),
        "groceries" to listOf("groceries", "grocery", "blinkit", "zepto", "bigbasket", "instamart", "dmart", "kirana"),
        "fruit" to listOf("fruit", "fruits", "apple", "banana", "mango", "orange", "juice"),
        "snack" to listOf("snack", "snacks", "chai", "tea", "coffee", "bakery", "sweets"),
        "medicine" to listOf("medicine", "medicines", "pharmacy", "apollo", "medplus", "1mg", "pharmeasy", "netmeds"),
        "doctor" to listOf("doctor", "clinic", "hospital", "consultation", "practo")
    )

    private data class AmountBounds(
        val minAmount: Double? = null,
        val maxAmount: Double? = null,
        val cleanedQuery: String
    )

    fun answerQuery(
        rawQuery: String,
        allTransactions: List<TransactionEntity>,
        allTasks: List<TaskEntity>,
        splitwiseState: SplitwiseUiState,
        patients: List<PatientProfile>,
        episodes: List<EpisodeWithDetails>,
        khatabookState: KhatabookUiState = KhatabookUiState(),
        notes: List<NoteEntity> = emptyList()
    ): HomeQueryResult {
        val cleanedRaw = rawQuery
            .replace("\"", " ")
            .replace("'", " ")
            .trim()
        val lower = cleanedRaw.lowercase(Locale.getDefault())
        val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
        val shortDate = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

        val matchedCategoriesInQuery = extractMatchedCategories(lower)

        val asksExpense = containsAny(
            lower,
            "spend", "spent", "spending", "expense", "expenses", "transaction", "transactions", "tx",
            "order", "orders", "paid", "payment", "payments", "debit", "debited",
            "income", "credit", "credited", "refund", "category", "categories", "upi", "bank",
            "highest", "largest", "biggest", "compare", "vs", "versus", "above", "over", "below", "under"
        ) || matchedCategoriesInQuery.isNotEmpty() ||
            querySynonyms.keys.any { containsWholeWord(lower, it) }

        val hasExplicitSplitwiseIntent = containsAny(
            lower,
            "splitwise", "split", "owe", "owes", "owed", "unsettled", "settled", "settle",
            "group expense", "group expenses", "groups"
        ) || splitwiseState.members.any {
            !it.name.equals("You", ignoreCase = true) && containsWholeWord(lower, it.name.lowercase())
        }

        // Splitwise priority detection (even if "expenses" word is present, e.g. "unsettled group expenses")
        // Avoid hijacking expense category queries like "Travel category this month" if a group happens to contain "Travel".
        val isExplicitSplitwise = hasExplicitSplitwiseIntent || (
            !(asksExpense && (matchedCategoriesInQuery.isNotEmpty() || containsAny(lower, "category", "categories"))) &&
                splitwiseState.groups.any { groupMatchesQuery(it.name, lower) }
            )

        val isExplicitKhatabook = containsAny(
            lower,
            "cashflow", "cash flow", "khatabook", "khata", "udhar", "ledger", "you gave", "you got",
            "youll get", "you'll get", "youll give", "you'll give",
            "receivable", "payable", "supplier", "suppliers"
        ) || khatabookState.customers.any {
            containsWholeWord(lower, it.customer.name.lowercase())
        }

        val asksTasks = containsAny(
            lower,
            "task", "tasks", "todo", "to-do", "reminder", "reminders", "pending", "overdue",
            "completed", "due today"
        )

        val asksHealth = containsAny(
            lower,
            "health", "illness", "fever", "sick", "medicine", "medicines", "med", "meds",
            "syrup", "drops", "respule", "tablet", "doctor", "hospital", "clinic",
            "symptom", "symptoms", "height", "weight", "stage", "recovered", "patient"
        ) || patients.any { containsWholeWord(lower, it.name.lowercase()) } ||
            episodes.any { ep ->
                containsWholeWord(lower, ep.episode.title.lowercase()) ||
                    ep.medications.any { containsWholeWord(lower, it.medicineName.lowercase()) }
            }

        val asksNotes = containsAny(
            lower,
            "note", "notes", "keep", "checklist", "checklists", "pinned note", "pinned notes"
        )

        // Route accurately even when multiple domain words appear (e.g. "unsettled group expenses")
        if (asksNotes && !asksExpense && !asksTasks) {
            return queryNotes(lower, notes, shortDate)
        }
        if (isExplicitKhatabook && !containsAny(lower, "splitwise", "group")) {
            return queryKhatabook(lower, khatabookState, currencyFormat, shortDate)
        }
        if (isExplicitSplitwise && !containsAny(lower, "compare", "vs", "versus")) {
            return querySplitwise(lower, splitwiseState, shortDate)
        }
        if (asksHealth && containsAny(lower, "med", "meds", "medicine", "medicines", "doctor", "hospital", "fever", "illness", "health") &&
            !containsAny(lower, "spend", "spent", "expense", "expenses", "above", "below", "compare")
        ) {
            return queryHealth(lower, patients, episodes, shortDate)
        }
        if (asksTasks && !asksExpense) {
            return queryTasks(lower, allTasks, shortDate)
        }
        if (asksExpense) {
            return queryExpenses(lower, allTransactions, currencyFormat, shortDate)
        }
        if (asksHealth) {
            return queryHealth(lower, patients, episodes, shortDate)
        }

        // Cross-domain free-text search
        return queryAcrossAll(
            rawQuery = cleanedRaw,
            lower = lower,
            allTransactions = allTransactions,
            allTasks = allTasks,
            splitwiseState = splitwiseState,
            patients = patients,
            episodes = episodes,
            khatabookState = khatabookState,
            notes = notes,
            currencyFormat = currencyFormat,
            shortDate = shortDate
        )
    }

    private fun queryExpenses(
        lower: String,
        allTransactions: List<TransactionEntity>,
        currencyFormat: NumberFormat,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val amountBounds = extractAmountBounds(lower)
        val queryWithoutAmounts = amountBounds.cleanedQuery

        val matchedCategories = extractMatchedCategories(queryWithoutAmounts)
        val queryWithoutRelativeNums = queryWithoutAmounts.replace(
            Regex("""\b(?:last|past)\s+\d+\s+(?:days?|weeks?|months?)\b""", RegexOption.IGNORE_CASE),
            " "
        )
        val orClauses = extractOrClauses(queryWithoutRelativeNums, matchedCategories)

        // Check comparison queries ("Compare this month vs last month spend")
        if (containsAny(queryWithoutAmounts, "compare", " vs ", " versus ", "difference")) {
            return buildExpenseComparisonResult(
                lower = queryWithoutAmounts,
                allTransactions = allTransactions,
                matchedCategories = matchedCategories,
                orClauses = orClauses,
                amountBounds = amountBounds,
                currencyFormat = currencyFormat
            )
        }

        val hasExplicitTimePhrase = hasTimePhrase(queryWithoutAmounts)
        val hasFilteringCriteria = matchedCategories.isNotEmpty() ||
            orClauses.isNotEmpty() ||
            amountBounds.minAmount != null ||
            amountBounds.maxAmount != null

        // If user says "Show all Swiggy or Zomato orders" without specifying a month/week, search All Time
        val (timeLabel, timeStart, timeEnd) = if (!hasExplicitTimePhrase &&
            (containsWholeWord(queryWithoutAmounts, "all") || hasFilteringCriteria)
        ) {
            Triple("All Time", 0L, Long.MAX_VALUE)
        } else {
            extractTimeRange(queryWithoutAmounts)
        }

        val filtered = filterTransactions(
            transactions = allTransactions,
            timeStart = timeStart,
            timeEnd = timeEnd,
            matchedCategories = matchedCategories,
            orClauses = orClauses,
            minAmount = amountBounds.minAmount,
            maxAmount = amountBounds.maxAmount
        )

        val wantsIncome = containsAny(queryWithoutAmounts, "income", "credit", "credited", "earned")
        val wantsHighest = containsAny(queryWithoutAmounts, "highest", "largest", "biggest", "max", "top")

        if (wantsIncome) {
            val credits = filtered.filter { it.type == TransactionType.CREDIT }
            val totalIncome = credits.sumOf { it.amount }
            return HomeQueryResult(
                headline = "${currencyFormat.format(totalIncome)} income ($timeLabel)",
                subtext = "${credits.size} credit transaction(s) matching your query",
                primaryTab = 1,
                primaryActionLabel = "Open Expenses",
                items = credits.take(8).map { tx ->
                    QueryResultItem(
                        badge = "Income",
                        title = tx.description.ifBlank { tx.merchant },
                        subtitle = "${tx.category} • ${shortDate.format(Date(tx.timestamp))}",
                        trailingValue = "+${currencyFormat.format(tx.amount)}",
                        targetTab = 1
                    )
                }
            )
        }

        val debits = filtered.filter { it.type == TransactionType.DEBIT }
        val refunds = filtered.filter { it.type == TransactionType.REFUND }
        val netSpend = (debits.sumOf { it.amount } - refunds.sumOf { it.amount }).coerceAtLeast(0.0)

        val displayList = if (wantsHighest) {
            debits.sortedByDescending { it.amount }
        } else {
            filtered
        }

        val scopeDesc = buildList {
            add(timeLabel)
            if (matchedCategories.isNotEmpty()) add(matchedCategories.joinToString(", "))
            if (orClauses.isNotEmpty()) {
                add(orClauses.joinToString(" OR ") { it.joinToString(" ") })
            }
            if (amountBounds.minAmount != null && amountBounds.maxAmount != null) {
                add("${currencyFormat.format(amountBounds.minAmount)}–${currencyFormat.format(amountBounds.maxAmount)}")
            } else if (amountBounds.minAmount != null) {
                add("> ${currencyFormat.format(amountBounds.minAmount)}")
            } else if (amountBounds.maxAmount != null) {
                add("< ${currencyFormat.format(amountBounds.maxAmount)}")
            }
        }.joinToString(" • ")

        val headline = when {
            wantsHighest && displayList.isNotEmpty() -> {
                val top = displayList.first()
                "Highest: ${currencyFormat.format(top.amount)} at ${top.merchant}"
            }
            else -> "${currencyFormat.format(netSpend)} spent ($timeLabel)"
        }

        return HomeQueryResult(
            headline = headline,
            subtext = "$scopeDesc • ${filtered.size} transaction(s)",
            primaryTab = 1,
            primaryActionLabel = "Open Expenses",
            items = displayList.take(8).map { tx ->
                val sign = if (tx.type == TransactionType.CREDIT || tx.type == TransactionType.REFUND) "+" else "-"
                QueryResultItem(
                    badge = tx.category.ifBlank { tx.type.name },
                    title = tx.description.ifBlank { tx.merchant },
                    subtitle = "${tx.merchant} • ${shortDate.format(Date(tx.timestamp))}",
                    trailingValue = "$sign${currencyFormat.format(tx.amount)}",
                    targetTab = 1
                )
            }
        )
    }

    private fun buildExpenseComparisonResult(
        lower: String,
        allTransactions: List<TransactionEntity>,
        matchedCategories: List<String>,
        orClauses: List<List<String>>,
        amountBounds: AmountBounds,
        currencyFormat: NumberFormat
    ): HomeQueryResult {
        val compareWeeks = lower.contains("week") && !lower.contains("month")
        val (labelA, startA, endA) = if (compareWeeks) {
            extractTimeRange("this week")
        } else {
            extractTimeRange("this month")
        }
        val (labelB, startB, endB) = if (compareWeeks) {
            extractTimeRange("last week")
        } else {
            extractTimeRange("last month")
        }

        val listA = filterTransactions(
            allTransactions, startA, endA, matchedCategories, orClauses,
            amountBounds.minAmount, amountBounds.maxAmount
        )
        val listB = filterTransactions(
            allTransactions, startB, endB, matchedCategories, orClauses,
            amountBounds.minAmount, amountBounds.maxAmount
        )

        val spendA = netDebitSpend(listA)
        val spendB = netDebitSpend(listB)
        val diff = spendA - spendB
        val pctText = if (spendB > 0.0) {
            val pct = ((diff / spendB) * 100.0).roundToInt()
            if (pct >= 0) "+$pct%" else "$pct%"
        } else {
            if (spendA > 0.0) "+100%" else "0%"
        }

        val diffHeadline = when {
            diff > 0.5 -> "${currencyFormat.format(diff)} more $labelA ($pctText)"
            diff < -0.5 -> "${currencyFormat.format(abs(diff))} less $labelA ($pctText)"
            else -> "Same spend in both periods"
        }

        val topCatA = listA.filter { it.type == TransactionType.DEBIT }
            .groupBy { it.category }
            .maxByOrNull { (_, list) -> list.sumOf { it.amount } }
        val topCatB = listB.filter { it.type == TransactionType.DEBIT }
            .groupBy { it.category }
            .maxByOrNull { (_, list) -> list.sumOf { it.amount } }

        val items = mutableListOf(
            QueryResultItem(
                badge = labelA,
                title = "${listA.size} transaction(s)" +
                    (topCatA?.let { " • Top: ${it.key}" } ?: ""),
                subtitle = "Current period spend",
                trailingValue = currencyFormat.format(spendA),
                targetTab = 1
            ),
            QueryResultItem(
                badge = labelB,
                title = "${listB.size} transaction(s)" +
                    (topCatB?.let { " • Top: ${it.key}" } ?: ""),
                subtitle = "Previous period spend",
                trailingValue = currencyFormat.format(spendB),
                targetTab = 1
            ),
            QueryResultItem(
                badge = "Change",
                title = if (diff >= 0) "Increase vs $labelB" else "Savings vs $labelB",
                subtitle = "Net difference ($pctText)",
                trailingValue = (if (diff >= 0) "+" else "-") + currencyFormat.format(abs(diff)),
                targetTab = 1
            )
        )

        return HomeQueryResult(
            headline = diffHeadline,
            subtext = "$labelA (${currencyFormat.format(spendA)}) vs $labelB (${currencyFormat.format(spendB)})",
            primaryTab = 1,
            primaryActionLabel = "Open Expenses",
            items = items
        )
    }

    private fun filterTransactions(
        transactions: List<TransactionEntity>,
        timeStart: Long,
        timeEnd: Long,
        matchedCategories: List<String>,
        orClauses: List<List<String>>,
        minAmount: Double?,
        maxAmount: Double?
    ): List<TransactionEntity> {
        return transactions.filter { tx ->
            if (tx.timestamp !in timeStart..timeEnd) return@filter false
            if (minAmount != null && tx.amount < minAmount) return@filter false
            if (maxAmount != null && tx.amount > maxAmount) return@filter false

            val catOk = matchedCategories.isEmpty() || matchedCategories.any { cat ->
                tx.category.equals(cat, ignoreCase = true) ||
                    containsWholeWord(tx.merchant, cat) ||
                    containsWholeWord(tx.description, cat)
            }
            val clauseOk = orClauses.isEmpty() || orClauses.any { tokens ->
                tokens.all { kw -> transactionMatchesKeyword(tx, kw) }
            }
            catOk && clauseOk
        }
    }

    private fun transactionMatchesKeyword(tx: TransactionEntity, kw: String): Boolean {
        val candidates = querySynonyms[kw] ?: listOf(kw)
        return candidates.any { term ->
            tx.merchant.contains(term, ignoreCase = true) ||
                tx.description.contains(term, ignoreCase = true) ||
                tx.category.contains(term, ignoreCase = true) ||
                (tx.accountOrCard?.contains(term, ignoreCase = true) == true) ||
                tx.rawText.contains(term, ignoreCase = true) ||
                tx.amount.toLong().toString() == term
        }
    }

    private fun netDebitSpend(list: List<TransactionEntity>): Double {
        val debits = list.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
        val refunds = list.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
        return (debits - refunds).coerceAtLeast(0.0)
    }

    private fun queryTasks(
        lower: String,
        allTasks: List<TaskEntity>,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val now = System.currentTimeMillis()
        val keywords = extractKeywords(lower)

        val statusFiltered = when {
            containsAny(lower, "overdue", "missed", "late") ->
                allTasks.filter { !it.isCompleted && it.dueDateTime < now }
            containsAny(lower, "completed", "done", "finished") ->
                allTasks.filter { it.isCompleted }
            containsAny(lower, "today") -> {
                val startCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val end = startCal.timeInMillis + 86_400_000L
                allTasks.filter { !it.isCompleted && it.dueDateTime in startCal.timeInMillis until end }
            }
            containsAny(lower, "pending", "upcoming", "todo", "to-do") ->
                allTasks.filter { !it.isCompleted }
            else -> allTasks.filter { !it.isCompleted }.ifEmpty { allTasks }
        }

        val matches = if (keywords.isEmpty()) {
            statusFiltered
        } else {
            statusFiltered.filter { t ->
                keywords.any { kw ->
                    t.title.contains(kw, ignoreCase = true) || t.description.contains(kw, ignoreCase = true)
                }
            }
        }

        val overdueCount = allTasks.count { !it.isCompleted && it.dueDateTime < now }
        val pendingCount = allTasks.count { !it.isCompleted }

        return HomeQueryResult(
            headline = "${matches.size} matching task(s)",
            subtext = "$pendingCount pending total • $overdueCount overdue",
            primaryTab = 2,
            primaryActionLabel = "Open Tasks",
            items = matches.sortedBy { it.dueDateTime }.take(8).map { task ->
                val stateLabel = when {
                    task.isCompleted -> "Done"
                    task.dueDateTime < now -> "Overdue"
                    else -> task.priority
                }
                QueryResultItem(
                    badge = stateLabel,
                    title = task.title,
                    subtitle = shortDate.format(Date(task.dueDateTime)) +
                        if (task.description.isNotBlank()) " • ${task.description}" else "",
                    trailingValue = if (task.recurrence != "NONE") task.recurrence else task.priority,
                    targetTab = 2
                )
            }
        )
    }

    private fun querySplitwise(
        lower: String,
        splitwiseState: SplitwiseUiState,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val currentUserId = splitwiseState.members.firstOrNull()?.id ?: 1L
        val memberById = splitwiseState.members.associateBy { it.id }
        val groupById = splitwiseState.groups.associateBy { it.id }

        // 1. "Show all unsettled group expenses"
        if (containsAny(lower, "unsettled") || containsAny(lower, "group expense", "group expenses")) {
            val unsettledGroupIds = splitwiseState.groups.filter { grp ->
                DebtCalculator.getSimplifiedDebts(
                    splitwiseState.members,
                    splitwiseState.expenses,
                    splitwiseState.splitsMap,
                    splitwiseState.settlements,
                    grp.id
                ).isNotEmpty()
            }.map { it.id }.toSet()

            val targetExpenses = if (containsAny(lower, "unsettled")) {
                splitwiseState.expenses.filter { it.groupId != null && it.groupId in unsettledGroupIds }
            } else {
                splitwiseState.expenses.filter { it.groupId != null }
            }
            val totalAmt = targetExpenses.sumOf { it.amount }
            return HomeQueryResult(
                headline = if (targetExpenses.isNotEmpty()) {
                    "${targetExpenses.size} unsettled group expense(s) (${formatInr(totalAmt)})"
                } else {
                    "No unsettled group expenses"
                },
                subtext = "${unsettledGroupIds.size} unsettled group(s) out of ${splitwiseState.groups.size}",
                primaryTab = 3,
                primaryActionLabel = "Open Splitwise",
                items = targetExpenses.take(8).map { exp ->
                    val gName = exp.groupId?.let { groupById[it]?.name } ?: "Group"
                    val payer = memberById[exp.paidByMemberId]?.name ?: "Member"
                    QueryResultItem(
                        badge = gName,
                        title = exp.title,
                        subtitle = "Paid by $payer • ${shortDate.format(Date(exp.date))}",
                        trailingValue = formatInr(exp.amount),
                        targetTab = 3
                    )
                }
            )
        }

        // 2. "Who owes me money right now?"
        if (containsAny(lower, "who owes me", "owes me", "owed to me")) {
            val owesMe = splitwiseState.simplifiedDebts.filter { it.toMemberId == currentUserId }
            val totalOwedToMe = owesMe.sumOf { it.amount }
            return HomeQueryResult(
                headline = if (owesMe.isNotEmpty()) {
                    "Owed to you: ${formatInr(totalOwedToMe)}"
                } else {
                    "No one owes you money right now"
                },
                subtext = "${owesMe.size} person(s) owe you • ${splitwiseState.groups.size} group(s)",
                primaryTab = 3,
                primaryActionLabel = "Open Splitwise",
                items = owesMe.take(8).map { debt ->
                    QueryResultItem(
                        badge = "Owes you",
                        title = debt.fromMemberName,
                        subtitle = "To ${debt.toMemberName}",
                        trailingValue = formatInr(debt.amount),
                        targetTab = 3
                    )
                }
            )
        }

        // 3. "Who do I owe?" / "How much do I owe?"
        if (containsAny(lower, "do i owe", "i owe")) {
            val iOwe = splitwiseState.simplifiedDebts.filter { it.fromMemberId == currentUserId }
            val totalIOwe = iOwe.sumOf { it.amount }
            return HomeQueryResult(
                headline = if (iOwe.isNotEmpty()) {
                    "You owe ${formatInr(totalIOwe)} total"
                } else {
                    "You don't owe anyone right now"
                },
                subtext = "${iOwe.size} pending payment(s)",
                primaryTab = 3,
                primaryActionLabel = "Open Splitwise",
                items = iOwe.take(8).map { debt ->
                    QueryResultItem(
                        badge = "You owe",
                        title = "Pay ${debt.toMemberName}",
                        subtitle = "From ${debt.fromMemberName}",
                        trailingValue = formatInr(debt.amount),
                        targetTab = 3
                    )
                }
            )
        }

        // 4. Match specific Friend
        val matchedMember = splitwiseState.members.firstOrNull {
            !it.name.equals("You", ignoreCase = true) && containsWholeWord(lower, it.name.lowercase())
        }
        if (matchedMember != null) {
            val balances = DebtCalculator.computeNetBalances(
                splitwiseState.members,
                splitwiseState.expenses,
                splitwiseState.splitsMap,
                splitwiseState.settlements
            )
            val bal = balances[matchedMember.id] ?: 0.0
            val relatedExpenses = splitwiseState.expenses.filter { exp ->
                exp.paidByMemberId == matchedMember.id ||
                    (splitwiseState.splitsMap[exp.id]?.any { it.memberId == matchedMember.id } == true)
            }
            val balText = when {
                bal > 0.01 -> "${matchedMember.name} is owed ${formatInr(bal)} overall"
                bal < -0.01 -> "${matchedMember.name} owes ${formatInr(-bal)} overall"
                else -> "${matchedMember.name} is all settled"
            }
            return HomeQueryResult(
                headline = balText,
                subtext = "${relatedExpenses.size} split expense(s) involving ${matchedMember.name}",
                primaryTab = 3,
                primaryActionLabel = "Open Splitwise",
                items = relatedExpenses.take(8).map { exp ->
                    QueryResultItem(
                        badge = exp.groupId?.let { groupById[it]?.name } ?: "Split",
                        title = exp.title,
                        subtitle = "Paid by ${memberById[exp.paidByMemberId]?.name ?: "Member"} • ${shortDate.format(Date(exp.date))}",
                        trailingValue = formatInr(exp.amount),
                        targetTab = 3
                    )
                }
            )
        }

        // 5. Match specific Group (e.g. "Total split amount for the Goa trip")
        val matchedGroup = splitwiseState.groups.firstOrNull { groupMatchesQuery(it.name, lower) }
        if (matchedGroup != null) {
            val groupExps = splitwiseState.expenses.filter { it.groupId == matchedGroup.id }
            val groupTotal = groupExps.sumOf { it.amount }
            val groupDebts = DebtCalculator.getSimplifiedDebts(
                splitwiseState.members,
                splitwiseState.expenses,
                splitwiseState.splitsMap,
                splitwiseState.settlements,
                matchedGroup.id
            )
            val statusSub = if (groupDebts.isEmpty()) {
                "${groupExps.size} expense(s) • All settled"
            } else {
                "${groupExps.size} expense(s) • ${formatInr(groupDebts.sumOf { it.amount })} unsettled"
            }
            return HomeQueryResult(
                headline = "${matchedGroup.name}: ${formatInr(groupTotal)} total split",
                subtext = statusSub,
                primaryTab = 3,
                primaryActionLabel = "Open Splitwise",
                items = groupExps.take(8).map { exp ->
                    QueryResultItem(
                        badge = matchedGroup.name,
                        title = exp.title,
                        subtitle = "Paid by ${memberById[exp.paidByMemberId]?.name ?: "Member"} • ${shortDate.format(Date(exp.date))}",
                        trailingValue = formatInr(exp.amount),
                        targetTab = 3
                    )
                }
            )
        }

        // 6. Match Splitwise expenses by title keywords (e.g. "Goa trip" when logged as expense titles)
        val keywords = extractKeywords(lower)
        if (keywords.isNotEmpty()) {
            val matchingSplitExps = splitwiseState.expenses.filter { exp ->
                keywords.any { kw -> exp.title.contains(kw, ignoreCase = true) }
            }
            if (matchingSplitExps.isNotEmpty()) {
                val sum = matchingSplitExps.sumOf { it.amount }
                return HomeQueryResult(
                    headline = "Total split: ${formatInr(sum)} (${matchingSplitExps.size} expense(s))",
                    subtext = "Matched \"${keywords.joinToString(" ")}\" in Splitwise",
                    primaryTab = 3,
                    primaryActionLabel = "Open Splitwise",
                    items = matchingSplitExps.take(8).map { exp ->
                        QueryResultItem(
                            badge = exp.groupId?.let { groupById[it]?.name } ?: "Split",
                            title = exp.title,
                            subtitle = "Paid by ${memberById[exp.paidByMemberId]?.name ?: "Member"} • ${shortDate.format(Date(exp.date))}",
                            trailingValue = formatInr(exp.amount),
                            targetTab = 3
                        )
                    }
                )
            }
        }

        // 7. Default Splitwise summary
        val summary = when {
            splitwiseState.totalOwed > 0 && splitwiseState.totalOwing == 0.0 ->
                "You are owed ${formatInr(splitwiseState.totalOwed)}"
            splitwiseState.totalOwing > 0 && splitwiseState.totalOwed == 0.0 ->
                "You owe ${formatInr(splitwiseState.totalOwing)}"
            splitwiseState.totalOwed > 0 || splitwiseState.totalOwing > 0 ->
                "Owed ${formatInr(splitwiseState.totalOwed)} • Owe ${formatInr(splitwiseState.totalOwing)}"
            else -> "All settled up!"
        }

        val debtItems = splitwiseState.simplifiedDebts.map { debt ->
            QueryResultItem(
                badge = "Balance",
                title = "${debt.fromMemberName} → ${debt.toMemberName}",
                subtitle = "Suggested settlement",
                trailingValue = formatInr(debt.amount),
                targetTab = 3
            )
        }
        val fallbackItems = debtItems.ifEmpty {
            splitwiseState.expenses.take(6).map { exp ->
                QueryResultItem(
                    badge = exp.groupId?.let { groupById[it]?.name } ?: "Split",
                    title = exp.title,
                    subtitle = "Paid by ${memberById[exp.paidByMemberId]?.name ?: "Member"} • ${shortDate.format(Date(exp.date))}",
                    trailingValue = formatInr(exp.amount),
                    targetTab = 3
                )
            }
        }

        return HomeQueryResult(
            headline = summary,
            subtext = "${splitwiseState.groups.size} group(s) • ${splitwiseState.members.size} friend(s) • ${splitwiseState.expenses.size} split(s)",
            primaryTab = 3,
            primaryActionLabel = "Open Splitwise",
            items = fallbackItems.take(8)
        )
    }

    private fun queryHealth(
        lower: String,
        patients: List<PatientProfile>,
        episodes: List<EpisodeWithDetails>,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val patientById = patients.associateBy { it.patientId }
        val matchedPatient = patients.firstOrNull { containsWholeWord(lower, it.name.lowercase()) }
        val keywords = extractKeywords(lower).filter { kw ->
            matchedPatient == null || !matchedPatient.name.contains(kw, ignoreCase = true)
        }

        val patientScoped = if (matchedPatient != null) {
            episodes.filter { it.episode.patientId == matchedPatient.patientId }
        } else {
            episodes
        }

        val activeOnly = containsAny(lower, "active", "ongoing", "current")
        val scoped = if (activeOnly) {
            patientScoped.filter { it.episode.endDate == null }
        } else {
            patientScoped
        }

        val matchedEpisodes = if (keywords.isEmpty()) {
            scoped
        } else {
            scoped.filter { epWrap ->
                val ep = epWrap.episode
                keywords.any { kw ->
                    ep.title.contains(kw, ignoreCase = true) ||
                        ep.symptoms.contains(kw, ignoreCase = true) ||
                        (ep.hospitalName?.contains(kw, ignoreCase = true) == true) ||
                        (ep.doctorName?.contains(kw, ignoreCase = true) == true) ||
                        epWrap.medications.any { it.medicineName.contains(kw, ignoreCase = true) } ||
                        epWrap.stages.any { it.stage.label.contains(kw, ignoreCase = true) || (it.remarks?.contains(kw, ignoreCase = true) == true) }
                }
            }
        }

        val wantsMeds = containsAny(lower, "med", "meds", "medicine", "medicines", "syrup", "drops", "respule", "tablet")
        if (wantsMeds) {
            val medPairs = matchedEpisodes.flatMap { epWrap ->
                val pName = patientById[epWrap.episode.patientId]?.name ?: "Profile"
                val medsFiltered = if (keywords.isEmpty()) {
                    epWrap.medications
                } else {
                    val matchingMeds = epWrap.medications.filter { m ->
                        keywords.any { kw -> m.medicineName.contains(kw, ignoreCase = true) }
                    }
                    matchingMeds.ifEmpty { epWrap.medications }
                }
                medsFiltered.map { m -> Triple(pName, epWrap.episode.title, m) }
            }
            return HomeQueryResult(
                headline = "${medPairs.size} medication record(s) found",
                subtext = matchedPatient?.let { "Profile: ${it.name}" } ?: "${patients.size} profile(s) searched",
                primaryTab = 4,
                primaryActionLabel = "Open Health",
                items = medPairs.take(8).map { (pName, epTitle, med) ->
                    QueryResultItem(
                        badge = med.form.label,
                        title = med.medicineName,
                        subtitle = "$pName ($epTitle) • ${med.dosageAmount} • ${med.frequency}",
                        trailingValue = "${med.durationDays}d",
                        targetTab = 4
                    )
                }
            )
        }

        val activeCount = matchedEpisodes.count { it.episode.endDate == null }
        return HomeQueryResult(
            headline = if (matchedEpisodes.isNotEmpty()) {
                "${matchedEpisodes.size} health record(s) found"
            } else {
                "No matching health records"
            },
            subtext = "$activeCount active • ${patients.size} profile(s)",
            primaryTab = 4,
            primaryActionLabel = "Open Health",
            items = matchedEpisodes.take(8).map { epWrap ->
                val ep = epWrap.episode
                val pName = patientById[ep.patientId]?.name ?: "Profile"
                val latestStage = epWrap.stages.maxByOrNull { it.fromTimestamp }?.stage?.label ?: ""
                val hospitalPart = ep.hospitalName?.let { " • $it" } ?: ""
                QueryResultItem(
                    badge = if (ep.endDate == null) "Active" else "Recovered",
                    title = "$pName: ${ep.title}",
                    subtitle = "${shortDate.format(Date(ep.startDate))}$hospitalPart • ${epWrap.medications.size} med(s)",
                    trailingValue = latestStage,
                    targetTab = 4
                )
            }
        )
    }

    private fun queryKhatabook(
        lower: String,
        khatabookState: KhatabookUiState,
        currencyFormat: NumberFormat,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val matchedCustomer = khatabookState.customers.firstOrNull {
            containsWholeWord(lower, it.customer.name.lowercase())
        }
        if (matchedCustomer != null) {
            val entries = khatabookState.entriesByCustomer[matchedCustomer.customer.id].orEmpty()
            val balHeadline = when {
                matchedCustomer.netBalance > 0.01 ->
                    "${matchedCustomer.customer.name}: You'll get ${currencyFormat.format(matchedCustomer.netBalance)}"
                matchedCustomer.netBalance < -0.01 ->
                    "${matchedCustomer.customer.name}: You'll give ${currencyFormat.format(-matchedCustomer.netBalance)}"
                else -> "${matchedCustomer.customer.name}: Settled (₹0)"
            }
            return HomeQueryResult(
                headline = balHeadline,
                subtext = "${matchedCustomer.customer.partyType.label} • ${entries.size} entry(s)",
                primaryTab = 5,
                primaryActionLabel = "Open Cashflow",
                items = entries.take(8).map { entry ->
                    QueryResultItem(
                        badge = entry.type.label,
                        title = entry.note.ifBlank { entry.type.label },
                        subtitle = shortDate.format(Date(entry.timestamp)),
                        trailingValue = currencyFormat.format(entry.amount),
                        targetTab = 5
                    )
                }
            )
        }

        val wantsGet = containsAny(lower, "will get", "youll get", "you'll get", "receivable", "to get", "got")
        val wantsGive = containsAny(lower, "will give", "youll give", "you'll give", "payable", "to give", "gave")

        val scopedCustomers = when {
            wantsGet && !wantsGive -> khatabookState.customers.filter { it.netBalance > 0.01 }
            wantsGive && !wantsGet -> khatabookState.customers.filter { it.netBalance < -0.01 }
            else -> khatabookState.customers
        }

        val net = khatabookState.totalYouWillGet - khatabookState.totalYouWillGive
        val headline = when {
            wantsGet && !wantsGive -> "You will get ${currencyFormat.format(khatabookState.totalYouWillGet)}"
            wantsGive && !wantsGet -> "You will give ${currencyFormat.format(khatabookState.totalYouWillGive)}"
            khatabookState.customers.isEmpty() -> "No Cashflow parties yet"
            else -> "Get ${currencyFormat.format(khatabookState.totalYouWillGet)} • Give ${currencyFormat.format(khatabookState.totalYouWillGive)}"
        }

        val netLabel = when {
            net > 0.01 -> "Net +${currencyFormat.format(net)}"
            net < -0.01 -> "Net -${currencyFormat.format(-net)}"
            else -> "Net ₹0"
        }

        return HomeQueryResult(
            headline = headline,
            subtext = "${khatabookState.customers.size} party(s) • $netLabel",
            primaryTab = 5,
            primaryActionLabel = "Open Cashflow",
            items = scopedCustomers.take(8).map { summary ->
                val statusBadge = when {
                    summary.netBalance > 0.01 -> "You'll get"
                    summary.netBalance < -0.01 -> "You'll give"
                    else -> "Settled"
                }
                QueryResultItem(
                    badge = statusBadge,
                    title = summary.customer.name,
                    subtitle = summary.customer.partyType.label +
                        (summary.lastEntry?.let { " • Last: ${shortDate.format(Date(it.timestamp))}" } ?: ""),
                    trailingValue = currencyFormat.format(abs(summary.netBalance)),
                    targetTab = 5
                )
            }
        )
    }

    private fun queryNotes(
        lower: String,
        notes: List<NoteEntity>,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val noteStop = setOf("note", "notes", "keep", "checklist", "checklists", "pinned", "show", "find", "my", "all")
        val kws = extractKeywords(lower).filter { it !in noteStop }
        val wantsPinned = containsAny(lower, "pinned")
        val wantsChecklist = containsAny(lower, "checklist", "checklists")

        val filtered = notes.filter { note ->
            val matchesPin = !wantsPinned || note.isPinned
            val matchesChecklist = !wantsChecklist || note.isChecklist
            val matchesKw = kws.isEmpty() || kws.any { kw ->
                note.title.contains(kw, ignoreCase = true) ||
                    note.content.contains(kw, ignoreCase = true) ||
                    note.labels.contains(kw, ignoreCase = true)
            }
            matchesPin && matchesChecklist && matchesKw
        }

        return HomeQueryResult(
            headline = "${filtered.size} note(s) found",
            subtext = "${notes.count { it.isPinned }} pinned • ${notes.count { it.isChecklist }} checklist(s)",
            primaryTab = 6,
            primaryActionLabel = "Open Notes",
            items = filtered.take(8).map { note ->
                val preview = if (note.isChecklist) {
                    val items = NoteChecklistHelper.parseItems(note.content)
                    "${items.count { it.isChecked }}/${items.size} checked"
                } else {
                    note.content.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: ""
                }
                QueryResultItem(
                    badge = if (note.isPinned) "Pinned" else if (note.isChecklist) "Checklist" else "Note",
                    title = note.title.ifBlank { if (note.isChecklist) "Checklist" else "Note" },
                    subtitle = preview.ifBlank { shortDate.format(Date(note.updatedAt)) },
                    trailingValue = NoteChecklistHelper.parseLabels(note.labels).firstOrNull() ?: shortDate.format(Date(note.updatedAt)),
                    targetTab = 6
                )
            }
        )
    }

    private fun queryAcrossAll(
        rawQuery: String,
        lower: String,
        allTransactions: List<TransactionEntity>,
        allTasks: List<TaskEntity>,
        splitwiseState: SplitwiseUiState,
        patients: List<PatientProfile>,
        episodes: List<EpisodeWithDetails>,
        khatabookState: KhatabookUiState,
        notes: List<NoteEntity>,
        currencyFormat: NumberFormat,
        shortDate: SimpleDateFormat
    ): HomeQueryResult {
        val items = mutableListOf<QueryResultItem>()
        val orClauses = extractOrClauses(lower, emptyList())
        val fallbackKeywords = extractKeywords(lower).ifEmpty { listOf(lower) }

        val matchingTx = allTransactions.filter { tx ->
            if (orClauses.isNotEmpty()) {
                orClauses.any { tokens -> tokens.all { kw -> transactionMatchesKeyword(tx, kw) } }
            } else {
                fallbackKeywords.any { kw -> transactionMatchesKeyword(tx, kw) }
            }
        }
        matchingTx.take(5).forEach { tx ->
            val sign = if (tx.type == TransactionType.CREDIT || tx.type == TransactionType.REFUND) "+" else "-"
            items += QueryResultItem(
                badge = "Expense",
                title = tx.description.ifBlank { tx.merchant },
                subtitle = "${tx.category} • ${shortDate.format(Date(tx.timestamp))}",
                trailingValue = "$sign${currencyFormat.format(tx.amount)}",
                targetTab = 1
            )
        }

        val matchingTasks = allTasks.filter { t ->
            fallbackKeywords.any { kw ->
                t.title.contains(kw, ignoreCase = true) || t.description.contains(kw, ignoreCase = true)
            }
        }
        matchingTasks.take(3).forEach { t ->
            items += QueryResultItem(
                badge = "Task",
                title = t.title,
                subtitle = shortDate.format(Date(t.dueDateTime)),
                trailingValue = if (t.isCompleted) "Done" else t.priority,
                targetTab = 2
            )
        }

        val matchingSplits = splitwiseState.expenses.filter { exp ->
            fallbackKeywords.any { kw -> exp.title.contains(kw, ignoreCase = true) }
        }
        matchingSplits.take(3).forEach { exp ->
            items += QueryResultItem(
                badge = "Splitwise",
                title = exp.title,
                subtitle = shortDate.format(Date(exp.date)),
                trailingValue = formatInr(exp.amount),
                targetTab = 3
            )
        }

        val patientById = patients.associateBy { it.patientId }
        val matchingHealth = episodes.filter { epWrap ->
            val ep = epWrap.episode
            val pName = patientById[ep.patientId]?.name ?: ""
            fallbackKeywords.any { kw ->
                pName.contains(kw, ignoreCase = true) ||
                    ep.title.contains(kw, ignoreCase = true) ||
                    ep.symptoms.contains(kw, ignoreCase = true) ||
                    (ep.hospitalName?.contains(kw, ignoreCase = true) == true) ||
                    (ep.doctorName?.contains(kw, ignoreCase = true) == true) ||
                    epWrap.medications.any { it.medicineName.contains(kw, ignoreCase = true) }
            }
        }
        matchingHealth.take(3).forEach { epWrap ->
            val ep = epWrap.episode
            val pName = patientById[ep.patientId]?.name ?: "Profile"
            items += QueryResultItem(
                badge = "Health",
                title = "$pName: ${ep.title}",
                subtitle = "${epWrap.medications.size} med(s) • ${shortDate.format(Date(ep.startDate))}",
                trailingValue = if (ep.endDate == null) "Active" else "Recovered",
                targetTab = 4
            )
        }

        val matchingKhata = khatabookState.customers.filter { summary ->
            val custEntries = khatabookState.entriesByCustomer[summary.customer.id].orEmpty()
            fallbackKeywords.any { kw ->
                summary.customer.name.contains(kw, ignoreCase = true) ||
                    summary.customer.phoneNumber.contains(kw, ignoreCase = true) ||
                    summary.customer.notes.contains(kw, ignoreCase = true) ||
                    custEntries.any { it.note.contains(kw, ignoreCase = true) }
            }
        }
        matchingKhata.take(3).forEach { summary ->
            val statusText = when {
                summary.netBalance > 0.01 -> "Get ${currencyFormat.format(summary.netBalance)}"
                summary.netBalance < -0.01 -> "Give ${currencyFormat.format(-summary.netBalance)}"
                else -> "Settled"
            }
            items += QueryResultItem(
                badge = "Cashflow",
                title = summary.customer.name,
                subtitle = summary.customer.partyType.label,
                trailingValue = statusText,
                targetTab = 5
            )
        }

        val matchingNotes = notes.filter { note ->
            fallbackKeywords.any { kw ->
                note.title.contains(kw, ignoreCase = true) ||
                    note.content.contains(kw, ignoreCase = true) ||
                    note.labels.contains(kw, ignoreCase = true)
            }
        }
        matchingNotes.take(3).forEach { note ->
            items += QueryResultItem(
                badge = if (note.isChecklist) "Checklist" else "Note",
                title = note.title.ifBlank { if (note.isChecklist) "Checklist" else "Note" },
                subtitle = note.content.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
                    ?: shortDate.format(Date(note.updatedAt)),
                trailingValue = if (note.isPinned) "Pinned" else shortDate.format(Date(note.updatedAt)),
                targetTab = 6
            )
        }

        val txSum = netDebitSpend(matchingTx)
        val headline = when {
            items.isEmpty() -> "No records matched \"$rawQuery\""
            matchingTx.isNotEmpty() && items.size == matchingTx.take(5).size ->
                "${matchingTx.size} expense(s) • Total ${currencyFormat.format(txSum)}"
            else -> "${items.size} matching result(s) across Handy Book"
        }

        return HomeQueryResult(
            headline = headline,
            subtext = "Searched Expenses, Tasks, Splitwise, Health, Cashflow & Notes",
            primaryTab = items.firstOrNull()?.targetTab,
            primaryActionLabel = when (items.firstOrNull()?.targetTab) {
                1 -> "Open Expenses"
                2 -> "Open Tasks"
                3 -> "Open Splitwise"
                4 -> "Open Health"
                5 -> "Open Cashflow"
                6 -> "Open Notes"
                else -> null
            },
            items = items.take(8)
        )
    }

    private fun extractAmountBounds(lower: String): AmountBounds {
        var minAmt: Double? = null
        var maxAmt: Double? = null
        var cleaned = lower

        val betweenRegex = Regex(
            """\bbetween\s+(?:₹|rs\.?|inr)?\s*([\d,]+(?:\.\d+)?k?)\s+and\s+(?:₹|rs\.?|inr)?\s*([\d,]+(?:\.\d+)?k?)\b""",
            RegexOption.IGNORE_CASE
        )
        betweenRegex.find(cleaned)?.let { match ->
            val a = parseNumToken(match.groupValues[1])
            val b = parseNumToken(match.groupValues[2])
            if (a != null && b != null) {
                minAmt = minOf(a, b)
                maxAmt = maxOf(a, b)
                cleaned = cleaned.replaceRange(match.range, " ")
            }
        }

        val aboveRegex = Regex(
            """(?:above|over|more\s+than|greater\s+than|exceeding|>=|>)\s*(?:₹|rs\.?|inr)?\s*([\d,]+(?:\.\d+)?k?)\b""",
            RegexOption.IGNORE_CASE
        )
        aboveRegex.find(cleaned)?.let { match ->
            val v = parseNumToken(match.groupValues[1])
            if (v != null) {
                minAmt = v
                cleaned = cleaned.replaceRange(match.range, " ")
            }
        }

        val belowRegex = Regex(
            """(?:below|under|less\s+than|<=|<)\s*(?:₹|rs\.?|inr)?\s*([\d,]+(?:\.\d+)?k?)\b""",
            RegexOption.IGNORE_CASE
        )
        belowRegex.find(cleaned)?.let { match ->
            val v = parseNumToken(match.groupValues[1])
            if (v != null) {
                maxAmt = v
                cleaned = cleaned.replaceRange(match.range, " ")
            }
        }

        return AmountBounds(minAmt, maxAmt, cleaned)
    }

    private fun parseNumToken(token: String): Double? {
        val clean = token.trim().lowercase().replace(",", "")
        return if (clean.endsWith("k")) {
            clean.dropLast(1).toDoubleOrNull()?.times(1000.0)
        } else {
            clean.toDoubleOrNull()
        }
    }

    private fun extractMatchedCategories(lower: String): List<String> {
        val matched = linkedSetOf<String>()
        for (cat in appCategories) {
            if (containsWholeWord(lower, cat.lowercase())) {
                matched += cat
            }
        }
        for ((cat, aliases) in categoryAliases) {
            if (aliases.any { containsWholeWord(lower, it) }) {
                matched += cat
            }
        }
        return matched.toList()
    }

    private fun extractOrClauses(lower: String, matchedCategories: List<String>): List<List<String>> {
        val phrasesToStrip = buildList {
            for (cat in matchedCategories) {
                add(cat.lowercase())
                categoryAliases[cat]?.let { addAll(it) }
            }
        }.distinct().sortedByDescending { it.length }

        val segments = lower.split(Regex("""\s+\bor\b\s+|,"""))
        val clauses = mutableListOf<List<String>>()
        for (seg in segments) {
            var cleanedSeg = seg
            for (phrase in phrasesToStrip) {
                val escaped = Regex.escape(phrase)
                cleanedSeg = cleanedSeg.replace(
                    Regex("""\b$escaped\b""", RegexOption.IGNORE_CASE),
                    " "
                )
            }
            val kws = extractKeywords(cleanedSeg).filter { kw ->
                matchedCategories.none { it.equals(kw, ignoreCase = true) }
            }
            if (kws.isNotEmpty()) {
                clauses += kws
            }
        }
        return clauses
    }

    private fun hasTimePhrase(lower: String): Boolean =
        containsAny(
            lower,
            "today", "yesterday", "this week", "last week", "past 7 days", "last 7 days",
            "last 30 days", "past 30 days", "30 days",
            "this month", "current month", "last month", "previous month", "past month",
            "last 3 months", "past 3 months", "this year", "all time", "overall"
        )

    private fun extractTimeRange(lower: String): Triple<String, Long, Long> {
        val cal = Calendar.getInstance()
        return when {
            lower.contains("today") -> {
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                Triple("Today", cal.timeInMillis, Long.MAX_VALUE)
            }
            lower.contains("yesterday") -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
                Triple("Yesterday", start, cal.timeInMillis)
            }
            lower.contains("last week") -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.add(Calendar.WEEK_OF_YEAR, -1)
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, 6)
                cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
                Triple("Last Week", start, cal.timeInMillis)
            }
            lower.contains("this week") || lower.contains("7 days") -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                Triple("This Week", cal.timeInMillis, Long.MAX_VALUE)
            }
            lower.contains("30 days") -> {
                cal.add(Calendar.DAY_OF_YEAR, -30)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                Triple("Last 30 Days", cal.timeInMillis, Long.MAX_VALUE)
            }
            lower.contains("last month") || lower.contains("previous month") || lower.contains("past month") -> {
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
                Triple("Last Month", start, cal.timeInMillis)
            }
            lower.contains("3 months") -> {
                cal.add(Calendar.MONTH, -3)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                Triple("Last 3 Months", cal.timeInMillis, Long.MAX_VALUE)
            }
            lower.contains("this year") -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                Triple("This Year", cal.timeInMillis, Long.MAX_VALUE)
            }
            lower.contains("all time") || lower.contains("overall") || lower.contains("ever") -> {
                Triple("All Time", 0L, Long.MAX_VALUE)
            }
            else -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                Triple("This Month", cal.timeInMillis, Long.MAX_VALUE)
            }
        }
    }

    private fun extractKeywords(lower: String): List<String> {
        return lower
            .replace("₹", " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
    }

    private fun groupMatchesQuery(groupName: String, lowerQuery: String): Boolean {
        val gLower = groupName.lowercase().trim()
        if (gLower.isBlank()) return false
        if (lowerQuery.contains(gLower)) return true
        val gWords = gLower.split(Regex("\\s+")).filter { it.length >= 3 && it !in stopWords }
        return gWords.any { containsWholeWord(lowerQuery, it) }
    }

    private fun containsWholeWord(text: String, word: String): Boolean {
        if (word.isBlank()) return false
        val escaped = Regex.escape(word)
        return Regex("""\b$escaped\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }
}
