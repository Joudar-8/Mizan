package com.mizan.finance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import com.mizan.finance.data.*
import com.mizan.finance.domain.AmountParser
import com.mizan.finance.domain.FinanceRepository
import com.mizan.finance.domain.FinanceCalculations
import com.mizan.finance.domain.FioCsvParser
import com.mizan.finance.domain.FioApiClient
import com.mizan.finance.domain.FioApiStatement
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.*
import java.time.temporal.WeekFields
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MizanApp() } }
}

class FinanceViewModel(private val repo: FinanceRepository) : ViewModel() {
    val transactions = repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bankConnections = repo.bankConnections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pendingBankReviews = repo.pendingBankReviews.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val incomeCategories = repo.categories("INCOME").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val expenseCategories = repo.categories("EXPENSE").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val archivedIncomeCategories = repo.archivedCategories("INCOME").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val archivedExpenseCategories = repo.archivedCategories("EXPENSE").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var currency by mutableStateOf("EUR"); private set
    var budget by mutableStateOf(""); private set
    var message by mutableStateOf<String?>(null); private set
    var darkMode by mutableStateOf(false); private set
    init { viewModelScope.launch { currency = repo.primaryCurrency(); budget = repo.budget(repo.monthKey(), currency)?.amount ?: ""; darkMode = repo.darkMode() } }
    fun persistDarkMode(enabled: Boolean) { darkMode = enabled; viewModelScope.launch { repo.persistDarkMode(enabled) } }
    fun addCategory(type: String, name: String) = viewModelScope.launch {
        runCatching { repo.addCategory(type, name) }.onSuccess { message = "تمت إضافة التصنيف" }.onFailure { message = it.message ?: "تعذرت إضافة التصنيف" }
    }
    fun renameCategory(id: Long, name: String) = viewModelScope.launch {
        runCatching { repo.renameCategory(id, name) }.onSuccess { message = "تم تعديل التصنيف وتحديث العمليات المرتبطة به" }.onFailure { message = it.message ?: "تعذر تعديل التصنيف" }
    }
    fun restoreCategory(id: Long) = viewModelScope.launch {
        runCatching { repo.restoreCategory(id) }.onSuccess { message = "تمت استعادة التصنيف" }.onFailure { message = it.message ?: "تعذرت استعادة التصنيف" }
    }
    fun archiveCategory(id: Long) = viewModelScope.launch {
        runCatching { repo.archiveCategory(id) }.onSuccess { message = "تم إخفاء التصنيف" }.onFailure { message = it.message ?: "تعذر إخفاء التصنيف" }
    }
    fun add(type: String, amount: String, category: String, description: String, notes: String, applyToMerchant: Boolean, dateMillis: Long) = viewModelScope.launch {
        runCatching {
            repo.add(FinanceTransaction(type = type, amount = amount.trim(), currency = currency, category = category, dateMillis = dateMillis, description = description.trim(), notes = notes))
            if (type == "INCOME" && applyToMerchant && description.isNotBlank()) repo.updateIncomeCategoryForMerchant(description, category)
        }.onSuccess { message = if (type == "INCOME" && applyToMerchant && description.isNotBlank()) "تم حفظ الدخل وتحديث تصنيف العمليات السابقة من هذا التاجر" else "تمت إضافة العملية" }
            .onFailure { message = it.message ?: "تعذر الحفظ" }
    }
    fun updateTransaction(item: FinanceTransaction) = viewModelScope.launch {
        runCatching { repo.update(item) }
            .onSuccess { message = "تم تحديث العملية" }
            .onFailure { message = it.message ?: "تعذر تحديث العملية" }
    }
    fun delete(item: FinanceTransaction) = viewModelScope.launch { repo.delete(item); message = "تم حذف العملية" }
    fun deleteTransactions(ids: Set<Long>) = viewModelScope.launch {
        runCatching { repo.deleteTransactions(ids.toList()) }
            .onSuccess { message = "تم حذف $it عملية" }
            .onFailure { message = it.message ?: "تعذر حذف العمليات" }
    }
    fun saveBudget(value: String) = viewModelScope.launch { runCatching { repo.setBudget(repo.monthKey(), value, currency); budget = value }.onFailure { message = it.message } }
    fun changeCurrency(code: String) = viewModelScope.launch { repo.setPrimaryCurrency(code); currency = code; budget = repo.budget(repo.monthKey(), code)?.amount ?: "" }
    fun reportBankImportError(error: String) { message = error }
    suspend fun stageFioApiStatement(statement: FioApiStatement): Pair<Int, Int> =
        withContext(Dispatchers.IO) { repo.stageFioApiStatement(statement) }
    suspend fun disconnectFioApiConnection() = withContext(Dispatchers.IO) { repo.disconnectFioApiConnection() }
    fun importFioCsv(csv: String) = importBankCsv(csv, "fio")
    fun importRevolutCsv(csv: String) = importBankCsv(csv, "revolut")

    private fun importBankCsv(csv: String, providerId: String) = viewModelScope.launch {
        val providerName = if (providerId == "revolut") "Revolut" else "Fio"
        runCatching {
            val parseResult = withContext(Dispatchers.Default) { FioCsvParser.parseDetailed(csv, completedOnly = providerId == "revolut") }
            val staged = withContext(Dispatchers.IO) {
                if (providerId == "revolut") repo.stageRevolutStatement(parseResult.transactions)
                else repo.stageFioStatement(parseResult.transactions)
            }
            Triple(staged.first, staged.second, parseResult.skippedRows)
        }
            .onSuccess { (count, duplicates, skippedRows) ->
                val skippedText = if (skippedRows.isEmpty()) "" else "؛ تعذّر فهم " + skippedRows.size + " صف (أرقام الصفوف: " + skippedRows.joinToString(", ") + ")"
                message = "($providerName) أُضيفت $count عملية للمراجعة، والمكرر: $duplicates$skippedText"
            }
            .onFailure { message = it.message ?: "تعذر قراءة كشف $providerName" }
    }
    fun importBankReview(id: Long) = viewModelScope.launch { runCatching { repo.importStagedBankTransaction(id) }.onSuccess { message = if (it) "تم استيراد العملية إلى سجل ميزان" else "هذه العملية لم تعد معلّقة أو سبق استيرادها" }.onFailure { message = it.message ?: "تعذر استيراد العملية" } }
    fun ignoreBankReview(id: Long) = viewModelScope.launch { runCatching { repo.ignoreStagedBankTransaction(id) }.onSuccess { message = "تم تجاهل العملية المصرفية" }.onFailure { message = it.message ?: "تعذر تجاهل العملية" } }
    fun dismissMessage() { message = null }
    fun createBackup(onReady: (String) -> Unit) = viewModelScope.launch {
        runCatching {
            val snapshot = withContext(Dispatchers.IO) { repo.backupSnapshot() }
            withContext(Dispatchers.Default) { FinanceBackupCodec.encode(snapshot) }
        }
            .onSuccess(onReady)
            .onFailure { message = it.message ?: "تعذر إنشاء النسخة الاحتياطية" }
    }
    fun inspectBackup(json: String, onValid: (FinanceBackupSnapshot) -> Unit) = viewModelScope.launch {
        runCatching { withContext(Dispatchers.Default) { FinanceBackupCodec.decode(json) } }
            .onSuccess(onValid)
            .onFailure { message = it.message ?: "ملف النسخة الاحتياطية غير صالح" }
    }
    fun restoreBackup(snapshot: FinanceBackupSnapshot) = viewModelScope.launch {
        runCatching { withContext(Dispatchers.IO) { repo.restoreBackup(snapshot) } }
            .onSuccess {
                currency = repo.primaryCurrency()
                budget = repo.budget(repo.monthKey(), currency)?.amount ?: ""
                message = "تمت استعادة النسخة الاحتياطية بنجاح"
            }
            .onFailure { message = it.message ?: "تعذرت استعادة النسخة الاحتياطية" }
    }
    fun totals(period: String, rows: List<FinanceTransaction>): Pair<BigDecimal, BigDecimal> {
        val bounds = FinanceCalculations.periodBounds(period)
        val income = FinanceCalculations.sum(rows, "INCOME", currency, bounds.first, bounds.second)
        val expense = FinanceCalculations.sum(rows, "EXPENSE", currency, bounds.first, bounds.second)
        return income to expense
    }
    fun balance(rows: List<FinanceTransaction>): BigDecimal = FinanceCalculations.balance(rows, currency)
    companion object { fun factory(repo: FinanceRepository) = object : ViewModelProvider.Factory { @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(modelClass: Class<T>): T = FinanceViewModel(repo) as T } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MizanApp() {
    val context = LocalContext.current
    val vm: FinanceViewModel = viewModel(factory = FinanceViewModel.factory(FinanceRepository(MizanDatabase.get(context).financeDao())))
    val transactions by vm.transactions.collectAsState()
    val bankConnections by vm.bankConnections.collectAsState()
    val pendingBankReviews by vm.pendingBankReviews.collectAsState()
    val incomeCategories by vm.incomeCategories.collectAsState()
    val expenseCategories by vm.expenseCategories.collectAsState()
    val archivedIncomeCategories by vm.archivedIncomeCategories.collectAsState()
    val archivedExpenseCategories by vm.archivedExpenseCategories.collectAsState()
    var language by remember {
        mutableStateOf(context.getSharedPreferences("mizan_preferences", android.content.Context.MODE_PRIVATE).getString("language", "ar") ?: "ar")
    }
    MizanLanguageState.current = language
    var tab by remember { mutableStateOf(0) }
    var period by remember { mutableStateOf("اليوم") }
    var showAdd by remember { mutableStateOf(false) }
    val dark = vm.darkMode
    MaterialTheme(colorScheme = mizanColorScheme(dark)) {
        CompositionLocalProvider(
            LocalMizanLanguage provides language,
            androidx.compose.ui.platform.LocalLayoutDirection provides if (language == "ar") androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
        ) {
            Scaffold(topBar = { TopAppBar(title = { MizanText("ميزان", fontWeight = FontWeight.Bold) }, actions = { IconButton(onClick = { tab = 5 }) { Icon(Icons.Default.Settings, localizeMizanText("الإعدادات", language)) }; IconButton(onClick = { vm.persistDarkMode(!dark) }) { Icon(Icons.Default.Brightness6, localizeMizanText("المظهر", language)) } }) },
                bottomBar = { NavigationBar { listOf("الرئيسية", "العمليات", "الميزانية", "التقارير", "البنوك").forEachIndexed { i, label -> NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(listOf(Icons.Default.Home, Icons.Default.ReceiptLong, Icons.Default.AccountBalanceWallet, Icons.Default.BarChart, Icons.Default.AccountBalance)[i], null) }, label = { MizanText(label) }) } } },
                floatingActionButton = { if (tab == 0 || tab == 1) FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, localizeMizanText("إضافة", language)) } }) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when(tab) {
                        0 -> Dashboard(vm, transactions, period, { period = it }, { showAdd = true })
                        1 -> TransactionsScreen(vm, transactions)
                        2 -> BudgetScreen(vm, transactions)
                        3 -> ReportsScreen(vm, transactions)
                        4 -> BankAccountsScreen(vm, bankConnections, pendingBankReviews)
                        else -> SettingsScreen(vm, dark, language, { vm.persistDarkMode(it) }) { selectedLanguage ->
                            language = selectedLanguage
                            MizanLanguageState.current = selectedLanguage
                            context.getSharedPreferences("mizan_preferences", android.content.Context.MODE_PRIVATE)
                                .edit().putString("language", selectedLanguage).apply()
                        }
                    }
                }
            }
            if (showAdd) AddTransactionDialog(incomeCategories = (incomeCategories.map { it.name } + transactions.filter { it.type == "INCOME" }.map { it.category }).distinct(), expenseCategories = (expenseCategories.map { it.name } + transactions.filter { it.type == "EXPENSE" }.map { it.category }).distinct(), onDismiss = { showAdd = false }, onSave = { type, amount, category, desc, notes, applyAll, dateMillis -> vm.add(type, amount, category, desc, notes, applyAll, dateMillis); showAdd = false })
            vm.message?.let { msg -> AlertDialog(onDismissRequest = vm::dismissMessage, confirmButton = { TextButton(onClick = vm::dismissMessage) { MizanText("حسناً") } }, text = { MizanText(msg) }) }
        }
    }
}

private fun mizanColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = Color(0xFF72D8B8),
        onPrimary = Color(0xFF06251D),
        primaryContainer = Color(0xFF174638),
        onPrimaryContainer = Color(0xFFC7F6E5),
        secondary = Color(0xFF9BBCEB),
        secondaryContainer = Color(0xFF263D5B),
        tertiary = Color(0xFFE7B96D),
        background = Color(0xFF101820),
        surface = Color(0xFF17232D),
        surfaceVariant = Color(0xFF253541),
        onSurface = Color(0xFFEAF1F4),
        onSurfaceVariant = Color(0xFFB7C5CC),
        error = Color(0xFFFF8B83)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF176B55),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD8F3E9),
        onPrimaryContainer = Color(0xFF123D31),
        secondary = Color(0xFF426A9A),
        secondaryContainer = Color(0xFFE2ECF8),
        tertiary = Color(0xFF9A681A),
        background = Color(0xFFF4F7F6),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE9EFED),
        onSurface = Color(0xFF182622),
        onSurfaceVariant = Color(0xFF586761),
        error = Color(0xFFB3261E)
    )
}

@Composable private fun Dashboard(vm: FinanceViewModel, transactions: List<FinanceTransaction>, period: String, onPeriod: (String) -> Unit, onAdd: () -> Unit) {
    val (income, expense) = vm.totals(period, transactions)
    val net = income - expense
    val recent = transactions.sortedByDescending { it.dateMillis }.take(5)
    val totalFlow = income + expense
    val incomeRatio = if (totalFlow > BigDecimal.ZERO) income.divide(totalFlow, 4, java.math.RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MizanText("مرحباً بك في", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MizanText("ميزان", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                }
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = localizeMizanText("ميزان", MizanLanguageState.current), tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(13.dp).size(25.dp))
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF173B35))
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MizanText("إجمالي رصيدك", color = Color(0xFFC7DED6), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Surface(color = Color(0xFF2C5B50), shape = RoundedCornerShape(50)) {
                            MizanText(vm.currency, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                        }
                    }
                    MizanText(money(vm.balance(transactions), vm.currency), color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = Color(0xFF41675F))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoGraph, contentDescription = null, tint = Color(0xFF7BE0BB), modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        MizanText("صافي الحركة خلال $period", color = Color(0xFFC7DED6), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.weight(1f))
                        MizanText(money(net, vm.currency), color = Color(0xFF8DE5C4), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                MizanText("نظرة عامة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("اليوم", "الأسبوع", "الشهر").forEach { value ->
                        FilterChip(
                            selected = period == value,
                            onClick = { onPeriod(value) },
                            label = { MizanText(value, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.height(34.dp)
                        )
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardMetricCard("الدخل", income, vm.currency, Icons.Default.TrendingUp, Color(0xFF167A5B), Modifier.weight(1f))
                DashboardMetricCard("المصروفات", expense, vm.currency, Icons.Default.TrendingDown, Color(0xFFB64B46), Modifier.weight(1f))
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MizanText("توزيع الحركة المالية", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        MizanText(period, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        if (incomeRatio > 0f) Box(Modifier.weight(incomeRatio).fillMaxHeight().background(Color(0xFF238A68)))
                        if (incomeRatio < 1f) Box(Modifier.weight(1f - incomeRatio).fillMaxHeight().background(Color(0xFFC76B62)))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFF238A68)))
                            Spacer(Modifier.width(6.dp))
                            MizanText("الدخل", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFC76B62)))
                            Spacer(Modifier.width(6.dp))
                            MizanText("المصروفات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MizanText("آخر العمليات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
        }
        if (recent.isEmpty()) {
            item { EmptyState("لا توجد عمليات بعد", "ابدأ بإضافة أول دخل أو مصروف لتظهر لك صورتك المالية هنا.") }
        } else {
            items(recent, key = { it.id }) { TransactionRow(it, vm.currency, {}, showDelete = false) }
        }
        item {
            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(8.dp))
                MizanText("إضافة دخل أو مصروف", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable private fun DashboardMetricCard(
    title: String,
    amount: BigDecimal,
    currency: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = accent.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(8.dp).size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                MizanText(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MizanText(money(amount, currency), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable private fun ScreenHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(bottom = 4.dp)) {
        MizanText(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
        MizanText(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun SummaryCard(title: String, value: String, subtitle: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = color), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MizanText(title, style = MaterialTheme.typography.titleSmall)
            MizanText(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) MizanText(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun TransactionsScreen(vm: FinanceViewModel, transactions: List<FinanceTransaction>) {
    var filter by remember { mutableStateOf("الكل") }
    var dateFilter by remember { mutableStateOf("كل الفترات") }
    var selectedCategory by remember { mutableStateOf("كل التصنيفات") }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var pendingDeleteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var editingTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    val query = searchQuery.trim().lowercase(Locale.ROOT)
    val today = LocalDate.now()
    val categories = transactions.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    val rows = transactions.filter { item ->
        val itemDate = Instant.ofEpochMilli(item.dateMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val matchesType = filter == "الكل" || (filter == "الدخل" && item.type == "INCOME") || (filter == "المصروفات" && item.type == "EXPENSE")
        val matchesDate = when (dateFilter) {
            "هذا الشهر" -> itemDate.year == today.year && itemDate.month == today.month
            "آخر 30 يوماً" -> !itemDate.isBefore(today.minusDays(29)) && !itemDate.isAfter(today)
            else -> true
        }
        val matchesCategory = selectedCategory == "كل التصنيفات" || item.category == selectedCategory
        val searchableText = listOf(item.description, item.category, item.notes, item.currency, item.amount).joinToString(" ").lowercase(Locale.ROOT)
        matchesType && matchesDate && matchesCategory && (query.isBlank() || searchableText.contains(query))
    }
    val visibleIds = rows.map { it.id }.toSet()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        ScreenHeading("العمليات", "راجع دخلك ومصروفاتك وابحث وعدّل سجلاتك.")
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            label = { MizanText("ابحث بالوصف أو التصنيف أو المبلغ") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = localizeMizanText("مسح البحث", MizanLanguageState.current))
                    }
                }
            },
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("الكل", "الدخل", "المصروفات").forEach { value ->
                FilterChip(selected = filter == value, onClick = {
                    filter = value
                    selectedIds = emptySet()
                    selectionMode = false
                }, label = { MizanText(value) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("كل الفترات", "هذا الشهر", "آخر 30 يوماً").forEach { value ->
                FilterChip(selected = dateFilter == value, onClick = { dateFilter = value; selectedIds = emptySet() }, label = { MizanText(value) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                OutlinedButton(onClick = { categoryMenuExpanded = true }) {
                    MizanText(selectedCategory)
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                    DropdownMenuItem(text = { MizanText("كل التصنيفات") }, onClick = { selectedCategory = "كل التصنيفات"; categoryMenuExpanded = false; selectedIds = emptySet() })
                    categories.forEach { category ->
                        DropdownMenuItem(text = { MizanText(category) }, onClick = { selectedCategory = category; categoryMenuExpanded = false; selectedIds = emptySet() })
                    }
                }
            }
            MizanText("النتائج: ${rows.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!selectionMode) {
                OutlinedButton(onClick = { selectionMode = true; selectedIds = emptySet() }) {
                    Icon(Icons.Default.Checklist, null)
                    Spacer(Modifier.width(6.dp))
                    MizanText("تحديد عمليات")
                }
            } else {
                MizanText("${selectedIds.size} محددة", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { selectedIds = if (selectedIds.containsAll(visibleIds)) emptySet() else visibleIds }) {
                    MizanText(if (visibleIds.isNotEmpty() && selectedIds.containsAll(visibleIds)) "إلغاء تحديد الكل" else "تحديد الكل")
                }
                Button(onClick = { pendingDeleteIds = selectedIds }, enabled = selectedIds.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Default.Delete, null)
                    Spacer(Modifier.width(4.dp))
                    MizanText("حذف")
                }
                TextButton(onClick = { selectionMode = false; selectedIds = emptySet() }) { MizanText("إلغاء") }
            }
        }
        if (rows.isEmpty()) {
            EmptyState("لا توجد نتائج", "أضف عملية أو غيّر عامل التصفية.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.id }) { row ->
                    TransactionRow(
                        item = row,
                        currency = vm.currency,
                        onDelete = { pendingDeleteIds = setOf(row.id) },
                        onEdit = { editingTransaction = row },
                        showDelete = !selectionMode,
                        selected = row.id in selectedIds,
                        selectionMode = selectionMode,
                        onSelectedChange = { checked -> selectedIds = if (checked) selectedIds + row.id else selectedIds - row.id }
                    )
                }
            }
        }
    }

    editingTransaction?.let { item ->
        EditTransactionDialog(
            item = item,
            onDismiss = { editingTransaction = null },
            onSave = { updated -> vm.updateTransaction(updated); editingTransaction = null }
        )
    }

    if (pendingDeleteIds.isNotEmpty()) {
        val count = pendingDeleteIds.size
        AlertDialog(
            onDismissRequest = { pendingDeleteIds = emptySet() },
            title = { MizanText(if (count == 1) "تأكيد حذف العملية" else "تأكيد حذف العمليات") },
            text = { MizanText((if (count == 1) "هل تريد حذف هذه العملية؟" else "هل تريد حذف $count عملية محددة؟") + " إذا كانت هناك عملية مستوردة من كشف بنك، فسيتم حذفها من السجل وإعادتها إلى قائمة المراجعة البنكية؛ ويمكن استيرادها مرة أخرى. لا يمكن التراجع عن حذف عمليات السجل.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteTransactions(pendingDeleteIds)
                    pendingDeleteIds = emptySet()
                    selectedIds = emptySet()
                    selectionMode = false
                }) { MizanText("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteIds = emptySet() }) { MizanText("إلغاء") } }
        )
    }
}

@Composable private fun TransactionRow(
    item: FinanceTransaction,
    currency: String,
    onDelete: () -> Unit,
    onEdit: () -> Unit = {},
    showDelete: Boolean = true,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onSelectedChange: (Boolean) -> Unit = {}
) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                Checkbox(checked = selected, onCheckedChange = onSelectedChange)
            } else {
                Icon(if (item.type == "INCOME") Icons.Default.TrendingUp else Icons.Default.TrendingDown, null, tint = if(item.type == "INCOME") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                MizanText(item.description.ifBlank { item.category }, fontWeight = FontWeight.SemiBold)
                MizanText("${localizeMizanText(item.category, MizanLanguageState.current)} • ${java.text.SimpleDateFormat("yyyy/MM/dd", MizanLanguageState.locale).format(Date(item.dateMillis))}", style = MaterialTheme.typography.bodySmall)
            }
            MizanText((if(item.type == "INCOME") "+" else "−") + money(AmountParser.parse(item.amount) ?: BigDecimal.ZERO, item.currency), fontWeight = FontWeight.Bold)
            if (showDelete) {
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "تعديل") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "حذف") }
            }
        }
    }
}

@Composable private fun EditTransactionDialog(
    item: FinanceTransaction,
    onDismiss: () -> Unit,
    onSave: (FinanceTransaction) -> Unit
) {
    var amount by remember(item.id) { mutableStateOf(item.amount) }
    var category by remember(item.id) { mutableStateOf(item.category) }
    var description by remember(item.id) { mutableStateOf(item.description) }
    var notes by remember(item.id) { mutableStateOf(item.notes) }
    var selectedDate by remember(item.id) { mutableLongStateOf(item.dateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    val categoryOptions = (defaultCategories(item.type) + item.category).distinct().sorted()
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { MizanText("تعديل العملية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MizanText(if (item.type == "INCOME") "دخل" else "مصروف", style = MaterialTheme.typography.labelLarge)
                MizanText("العملة: ${item.currency}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { showDatePicker = true }) {
                    MizanText("تاريخ العملية: " + java.text.SimpleDateFormat("yyyy/MM/dd", MizanLanguageState.locale).format(Date(selectedDate)))
                }
                OutlinedTextField(amount, { amount = it; error = null }, label = { MizanText("المبلغ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Box {
                    OutlinedTextField(
                        value = localizeMizanText(category, MizanLanguageState.current),
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { MizanText("التصنيف") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { categoryMenuExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = localizeMizanText("عرض التصنيفات", MizanLanguageState.current))
                            }
                        }
                    )
                    DropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                        categoryOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { MizanText(option) },
                                onClick = { category = option; categoryMenuExpanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(description, { description = it }, label = { MizanText("الوصف") }, singleLine = true)
                OutlinedTextField(notes, { notes = it }, label = { MizanText("ملاحظات") })
                error?.let { MizanText(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (AmountParser.parse(amount)?.let { it > BigDecimal.ZERO } != true) {
                    error = "أدخل مبلغاً صحيحاً أكبر من صفر"
                } else if (category.isBlank()) {
                    error = "التصنيف مطلوب"
                } else {
                    onSave(item.copy(amount = AmountParser.parse(amount)!!.toPlainString(), category = category.trim(), description = description.trim(), notes = notes.trim(), dateMillis = selectedDate))
                }
            }) { MizanText("حفظ التعديلات") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { MizanText("إلغاء") } }
    )
    if (showDatePicker) {
        MizanDatePickerDialog(
            initialDateMillis = selectedDate,
            onDismiss = { showDatePicker = false },
            onSelect = { selectedDate = it; showDatePicker = false }
        )
    }
}

@Composable private fun BudgetScreen(vm: FinanceViewModel, transactions: List<FinanceTransaction>) {
    val (_, expense) = vm.totals("الشهر", transactions)
    val budget = AmountParser.parse(vm.budget) ?: BigDecimal.ZERO
    val rawRatio = if (budget > BigDecimal.ZERO) expense.divide(budget, 6, java.math.RoundingMode.HALF_UP).toFloat().coerceAtLeast(0f) else 0f
    val ratio = rawRatio.coerceIn(0f, 1f)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenHeading("الميزانية", "تابع حدود إنفاقك والمبلغ المتبقي خلال الشهر.")
        SummaryCard("الميزانية المحددة", if (budget > BigDecimal.ZERO) money(budget, vm.currency) else "لم تحدد ميزانية", "", MaterialTheme.colorScheme.primaryContainer)
        SummaryCard("المصروف هذا الشهر", money(expense, vm.currency), "", MaterialTheme.colorScheme.errorContainer)
        SummaryCard("المتبقي", money(budget - expense, vm.currency), "", MaterialTheme.colorScheme.secondaryContainer)
        LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
        MizanText("استهلاك الميزانية: ${(rawRatio * 100).toInt()}%")
        if (ratio >= 1f && budget > BigDecimal.ZERO) MizanText("تجاوزت الميزانية الشهرية.", color = MaterialTheme.colorScheme.error)
        else if (ratio >= .8f) MizanText("تنبيه: وصلت إلى 80% من الميزانية.", color = MaterialTheme.colorScheme.error)
        var draft by remember(vm.budget) { mutableStateOf(vm.budget) }
        var budgetError by remember { mutableStateOf<String?>(null) }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it; budgetError = null },
            label = { MizanText("ميزانية الشهر (${vm.currency})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = budgetError != null,
            supportingText = { budgetError?.let { MizanText(it) } },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            val parsed = AmountParser.parse(draft)
            if (parsed == null || parsed < BigDecimal.ZERO) {
                budgetError = "أدخل مبلغاً صحيحاً، ويمكن استخدام الفاصلة أو النقطة العشرية"
            } else {
                budgetError = null
                vm.saveBudget(parsed.toPlainString())
            }
        }, modifier = Modifier.fillMaxWidth()) { MizanText("حفظ الميزانية") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ReportsScreen(vm: FinanceViewModel, transactions: List<FinanceTransaction>) {
    var reportScope by remember { mutableStateOf("كل السنوات") }
    var selectedYear by remember { mutableIntStateOf(java.time.Year.now().value) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val rows = transactions
    val zone = ZoneId.systemDefault()
    val availableYears = remember(rows) {
        (rows.map { Instant.ofEpochMilli(it.dateMillis).atZone(zone).year } + java.time.Year.now().value).distinct().sortedDescending()
    }
    val yearBounds = remember(selectedYear, zone) { FinanceCalculations.yearBounds(selectedYear, zone) }
    val previousYearBounds = remember(selectedYear, zone) { FinanceCalculations.yearBounds(selectedYear - 1, zone) }
    val yearIncome = remember(rows, vm.currency, yearBounds) { FinanceCalculations.sum(rows, "INCOME", vm.currency, yearBounds.first, yearBounds.second) }
    val yearExpense = remember(rows, vm.currency, yearBounds) { FinanceCalculations.sum(rows, "EXPENSE", vm.currency, yearBounds.first, yearBounds.second) }
    val previousYearIncome = remember(rows, vm.currency, previousYearBounds) { FinanceCalculations.sum(rows, "INCOME", vm.currency, previousYearBounds.first, previousYearBounds.second) }
    val previousYearExpense = remember(rows, vm.currency, previousYearBounds) { FinanceCalculations.sum(rows, "EXPENSE", vm.currency, previousYearBounds.first, previousYearBounds.second) }
    val reportDate = remember(selectedDateMillis, zone) { Instant.ofEpochMilli(selectedDateMillis).atZone(zone).toLocalDate() }
    val dateStart = remember(reportDate, zone) { reportDate.atStartOfDay(zone).toInstant().toEpochMilli() }
    val dateEnd = remember(reportDate, zone) { reportDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() }
    val dateIncome = remember(rows, vm.currency, dateStart, dateEnd) { FinanceCalculations.sum(rows, "INCOME", vm.currency, dateStart, dateEnd) }
    val dateExpense = remember(rows, vm.currency, dateStart, dateEnd) { FinanceCalculations.sum(rows, "EXPENSE", vm.currency, dateStart, dateEnd) }
    val balanceAtDate = remember(rows, vm.currency, dateEnd) { FinanceCalculations.balanceBefore(rows, vm.currency, dateEnd) }
    val annualSummaries = remember(rows, availableYears, vm.currency, zone) {
        availableYears.map { year ->
            val bounds = FinanceCalculations.yearBounds(year, zone)
            val income = FinanceCalculations.sum(rows, "INCOME", vm.currency, bounds.first, bounds.second)
            val expense = FinanceCalculations.sum(rows, "EXPENSE", vm.currency, bounds.first, bounds.second)
            Triple(year, income, expense)
        }
    }
    val totalBalance = remember(rows, vm.currency) { FinanceCalculations.balance(rows, vm.currency) }
    val annualBalances = remember(rows, annualSummaries, vm.currency, zone) {
        annualSummaries.associate { summary ->
            val year = summary.first
            year to FinanceCalculations.balanceBefore(rows, vm.currency, FinanceCalculations.yearBounds(year, zone).second)
        }
    }
    val selectedYearBalance = remember(rows, vm.currency, yearBounds) { FinanceCalculations.balanceBefore(rows, vm.currency, yearBounds.second) }
    val monthCurrentBounds = remember(zone) { FinanceCalculations.monthBounds(0, java.time.LocalDate.now(), zone) }
    val monthPreviousBounds = remember(zone) { FinanceCalculations.monthBounds(-1, java.time.LocalDate.now(), zone) }
    val monthIncome = remember(rows, vm.currency, monthCurrentBounds) { FinanceCalculations.sum(rows, "INCOME", vm.currency, monthCurrentBounds.first, monthCurrentBounds.second) }
    val monthExpense = remember(rows, vm.currency, monthCurrentBounds) { FinanceCalculations.sum(rows, "EXPENSE", vm.currency, monthCurrentBounds.first, monthCurrentBounds.second) }
    val previousMonthExpense = remember(rows, vm.currency, monthPreviousBounds) { FinanceCalculations.sum(rows, "EXPENSE", vm.currency, monthPreviousBounds.first, monthPreviousBounds.second) }
    val categoryGroups = remember(rows, vm.currency, monthCurrentBounds) {
        FinanceCalculations.expenseByCategory(rows, vm.currency, monthCurrentBounds.first, monthCurrentBounds.second)
            .toList().sortedByDescending { it.second }
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeading("التقارير والتحليل", "افهم اتجاهاتك المالية وقارن نتائجك بين الفترات.") }
        item {
            MizanText("نطاق التقرير", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("كل السنوات", "سنة محددة", "تاريخ محدد").forEach { scope ->
                    FilterChip(selected = reportScope == scope, onClick = { reportScope = scope }, label = { MizanText(scope) })
                }
            }
        }
        if (reportScope == "كل السنوات") {
            item { SummaryCard("الرصيد الكلي لكل السنوات", money(totalBalance, vm.currency), "مجموع الدخل ناقص المصروفات لكل العمليات المسجلة بالعملة الرئيسية", MaterialTheme.colorScheme.primaryContainer) }
            item { MizanText("المقارنة السنوية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            item { AnnualComparisonChart(annualSummaries, vm.currency) }
            if (annualSummaries.isEmpty()) {
                item { EmptyState("لا توجد بيانات سنوية", "أضف عملياتك لتظهر المقارنة بين السنوات.") }
            } else {
                items(annualSummaries) { (year, income, expense) ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            MizanText(year.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { MizanText("الدخل"); MizanText(money(income, vm.currency), fontWeight = FontWeight.SemiBold) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { MizanText("المصروفات"); MizanText(money(expense, vm.currency), fontWeight = FontWeight.SemiBold) }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { MizanText("صافي السنة", fontWeight = FontWeight.Bold); MizanText(money(income - expense, vm.currency), fontWeight = FontWeight.Bold) }
                            MizanText("الرصيد التراكمي حتى نهاية السنة: ${money(annualBalances[year] ?: BigDecimal.ZERO, vm.currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else if (reportScope == "سنة محددة") {
            item {
                Box {
                    OutlinedButton(onClick = { yearMenuExpanded = true }) { MizanText("السنة: $selectedYear"); Icon(Icons.Default.ArrowDropDown, null) }
                    DropdownMenu(expanded = yearMenuExpanded, onDismissRequest = { yearMenuExpanded = false }) {
                        availableYears.forEach { year -> DropdownMenuItem(text = { MizanText(year.toString()) }, onClick = { selectedYear = year; yearMenuExpanded = false }) }
                    }
                }
            }
            item { SummaryCard("إجمالي الدخل في $selectedYear", money(yearIncome, vm.currency), "", MaterialTheme.colorScheme.secondaryContainer) }
            item { SummaryCard("إجمالي المصروفات في $selectedYear", money(yearExpense, vm.currency), "", MaterialTheme.colorScheme.errorContainer) }
            item { SummaryCard("صافي السنة", money(yearIncome - yearExpense, vm.currency), "دخل السنة ناقص مصروفاتها", MaterialTheme.colorScheme.tertiaryContainer) }
            item { SummaryCard("الرصيد التراكمي حتى نهاية $selectedYear", money(selectedYearBalance, vm.currency), "يشمل صافي السنوات السابقة والعمليات حتى نهاية السنة المحددة", MaterialTheme.colorScheme.primaryContainer) }
            item { MizanText("مقارنة مع ${selectedYear - 1}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            item { SummaryCard("دخل السنة السابقة", money(previousYearIncome, vm.currency), "", MaterialTheme.colorScheme.secondaryContainer) }
            item { SummaryCard("مصروفات السنة السابقة", money(previousYearExpense, vm.currency), "", MaterialTheme.colorScheme.errorContainer) }
            item { SummaryCard("فرق المصروفات السنوي", money(yearExpense - previousYearExpense, vm.currency), if (yearExpense > previousYearExpense) "المصروفات أعلى من السنة السابقة" else if (yearExpense < previousYearExpense) "المصروفات أقل من السنة السابقة" else "المصروفات مساوية للسنة السابقة", MaterialTheme.colorScheme.tertiaryContainer) }
        } else {
            item { OutlinedButton(onClick = { showDatePicker = true }) { Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.width(8.dp)); MizanText("التاريخ: $reportDate") } }
            item { SummaryCard("الرصيد الكلي حتى $reportDate", money(balanceAtDate, vm.currency), "الرصيد التراكمي لجميع العمليات حتى نهاية هذا اليوم", MaterialTheme.colorScheme.primaryContainer) }
            item { SummaryCard("دخل هذا اليوم", money(dateIncome, vm.currency), "", MaterialTheme.colorScheme.secondaryContainer) }
            item { SummaryCard("مصروفات هذا اليوم", money(dateExpense, vm.currency), "", MaterialTheme.colorScheme.errorContainer) }
            item { SummaryCard("صافي هذا اليوم", money(dateIncome - dateExpense, vm.currency), "دخل اليوم ناقص مصروفاته", MaterialTheme.colorScheme.tertiaryContainer) }
        }

        item { MizanText("ملخص الشهر الحالي", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item { SummaryCard("دخل هذا الشهر", money(monthIncome, vm.currency), "", MaterialTheme.colorScheme.secondaryContainer) }
        item { SummaryCard("مصروفات هذا الشهر", money(monthExpense, vm.currency), "", MaterialTheme.colorScheme.errorContainer) }
        item { SummaryCard("مقارنة المصروفات مع الشهر السابق", money(monthExpense - previousMonthExpense, vm.currency), "مصروفات الشهر السابق: ${money(previousMonthExpense, vm.currency)}", MaterialTheme.colorScheme.tertiaryContainer) }
        item { MizanText("المصروفات حسب التصنيف هذا الشهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (categoryGroups.isNotEmpty()) item { CategoryExpenseChart(categoryGroups, vm.currency) }
        if (categoryGroups.isEmpty()) {
            item { EmptyState("لا توجد بيانات كافية", "ستظهر تفاصيل التصنيفات بعد تسجيل المصروفات.") }
        } else {
            items(categoryGroups) { (category, amount) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MizanText(category)
                    MizanText(money(amount, vm.currency), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { MizanText("الأرصدة والمقارنات محسوبة بالعملة الرئيسية الحالية فقط. لا يتم جمع العملات المختلفة دون سعر صرف موثوق.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (showDatePicker) {
        MizanDatePickerDialog(
            initialDateMillis = selectedDateMillis,
            onDismiss = { showDatePicker = false },
            onSelect = { selectedDateMillis = it; showDatePicker = false }
        )
    }
}

@Composable
private fun AnnualComparisonChart(items: List<Triple<Int, BigDecimal, BigDecimal>>, currency: String) {
    val maximum = items.flatMap { listOf(it.second, it.third) }.maxOrNull() ?: BigDecimal.ZERO
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MizanText("الدخل مقابل المصروفات سنوياً", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (items.isEmpty() || maximum <= BigDecimal.ZERO) {
                MizanText("لا توجد مبالغ كافية لعرض الرسم.", style = MaterialTheme.typography.bodySmall)
            } else {
                items.forEach { (year, income, expense) ->
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        MizanText(year.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        ReportBar("الدخل", income, maximum, MaterialTheme.colorScheme.primary, currency)
                        ReportBar("المصروفات", expense, maximum, MaterialTheme.colorScheme.error, currency)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
                    MizanText("الدخل", style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.error))
                    MizanText("المصروفات", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun CategoryExpenseChart(items: List<Pair<String, BigDecimal>>, currency: String) {
    val maximum = items.maxOfOrNull { it.second } ?: BigDecimal.ZERO
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MizanText("توزيع المصروفات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            items.forEach { (category, amount) ->
                ReportBar(category, amount, maximum, MaterialTheme.colorScheme.tertiary, currency)
            }
        }
    }
}

@Composable
private fun ReportBar(label: String, value: BigDecimal, maximum: BigDecimal, color: androidx.compose.ui.graphics.Color, currency: String) {
    val fraction = if (maximum <= BigDecimal.ZERO) 0f else
        value.divide(maximum, 6, java.math.RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = localizeMizanText(label, MizanLanguageState.current) + ": " + money(value, currency) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MizanText(label, modifier = Modifier.widthIn(min = 52.dp, max = 78.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(color))
        }
        MizanText(money(value, currency), modifier = Modifier.widthIn(min = 48.dp, max = 104.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}


private fun decodeBankCsv(bytes: ByteArray): String {
    val candidates = listOf(Charsets.UTF_8, java.nio.charset.Charset.forName("windows-1250"), java.nio.charset.Charset.forName("ISO-8859-2"))
    for (charset in candidates) {
        try {
            val decoder = charset.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            return decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        } catch (_: java.nio.charset.CharacterCodingException) {
            // Try the next supported Central European encoding.
        }
    }
    throw IllegalArgumentException("ترميز ملف CSV غير مدعوم")
}

@Composable private fun BankAccountsScreen(vm: FinanceViewModel, bankConnections: List<BankConnectionEntity>, pendingBankReviews: List<BankReviewItem>) {
    val context = LocalContext.current
    val ioScope = rememberCoroutineScope()
    val fioVault = remember(context) { FioTokenVault(context) }
    val fioApiClient = remember(context) { FioApiClient(requestThrottleStore = FioRequestThrottleStore(context)) }
    var fioTokenConfigured by remember { mutableStateOf(fioVault.hasToken()) }
    var showFioTokenDialog by remember { mutableStateOf(false) }
    var fioTokenInput by remember { mutableStateOf("") }
    var fioApiSyncing by remember { mutableStateOf(false) }
    var fioApiStatus by remember { mutableStateOf<String?>(null) }
    val fioCsvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ioScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("تعذر فتح الملف المحدد")
                    decodeBankCsv(bytes)
                }
            }.onSuccess { csv -> vm.importFioCsv(csv) }
                .onFailure { vm.reportBankImportError(it.message ?: "تعذر فتح ملف كشف Fio") }
        }
    }
    val revolutCsvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ioScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("تعذر فتح الملف المحدد")
                    decodeBankCsv(bytes)
                }
            }.onSuccess { csv -> vm.importRevolutCsv(csv) }
                .onFailure { vm.reportBankImportError(it.message ?: "تعذر فتح ملف كشف Revolut") }
        }
    }
    fun syncFioRecentTransactions() {
        if (fioApiSyncing) return
        fioApiSyncing = true
        fioApiStatus = null
        ioScope.launch {
            try {
                val token = fioVault.read() ?: throw IllegalStateException("لا يوجد Token محفوظ لـ Fio. أضفه أولاً.")
                val today = LocalDate.now()
                val statement = fioApiClient.fetchTransactions(token, today.minusDays(89), today)
                val staged = vm.stageFioApiStatement(statement)
                fioApiStatus = "Fio: تم جلب ${statement.transactions.size} عملية؛ أضيفت ${staged.first} للمراجعة؛ المكرر: ${staged.second}."
            } catch (error: Exception) {
                fioApiStatus = error.message ?: "تعذر الاتصال بـ Fio."
            } finally {
                fioApiSyncing = false
            }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeading("البنوك والحسابات", "إدارة الربط المصرفي ومراجعة العمليات قبل إضافتها إلى ميزان.")
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MizanText("حالة التكامل المصرفي", fontWeight = FontWeight.Bold)
                    MizanText("ربط Fio المباشر للقراءة فقط قيد الاختبار باستخدام Token. أما Revolut فيعتمد على استيراد CSV فقط. لم يتم التحقق من اتصال Fio الفعلي حتى الآن.")
                    MizanText("لن نطلب منك كلمة مرور البنك أو رقم PIN داخل التطبيق.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { MizanText("البنوك ذات الأولوية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            BankProviderCard("Fio banka", "ربط مباشر للقراءة فقط عبر Fio API Banking Token، مع استيراد CSV كخيار احتياطي.", if (fioTokenConfigured) "Token محفوظ على هذا الجهاز" else "لم تتم إضافة Token بعد")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { showFioTokenDialog = true }, modifier = Modifier.weight(1f)) {
                    MizanText(if (fioTokenConfigured) "تغيير Token" else "إضافة Token")
                }
                if (fioTokenConfigured) {
                    OutlinedButton(onClick = {
                        fioVault.clear()
                        fioTokenConfigured = false
                        fioApiStatus = "تم حذف Token المحفوظ من هذا الجهاز."
                        ioScope.launch { vm.disconnectFioApiConnection() }
                    }) { MizanText("حذف Token") }
                }
            }
            Button(onClick = { syncFioRecentTransactions() }, enabled = fioTokenConfigured && !fioApiSyncing, modifier = Modifier.fillMaxWidth()) {
                if (fioApiSyncing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Sync, null)
                Spacer(Modifier.width(8.dp))
                MizanText("جلب عمليات آخر 90 يوماً")
            }
            fioApiStatus?.let { MizanText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
            Button(onClick = { fioCsvPicker.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel")) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                MizanText("اختيار كشف حساب Fio بصيغة CSV")
            }
        }
        item {
            BankProviderCard("Revolut", "الخطة المعتمدة: استيراد كشوف CSV فقط. لن نطلب Token أو بيانات دخول Revolut.", "استيراد CSV متاح")
            Button(onClick = { revolutCsvPicker.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel")) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                MizanText("اختيار كشف حساب Revolut بصيغة CSV")
            }
        }
        item { BankProviderCard("البنوك الأوروبية الأخرى", "يمكن دراسة إضافتها لاحقاً عبر مزود Open Banking مرخّص بعد التحقق من التغطية والتكلفة.", "مرحلة مستقبلية") }
        item { MizanText("عمليات بانتظار المراجعة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (pendingBankReviews.isEmpty()) {
            item { EmptyState("لا توجد عمليات معلّقة", "ستظهر هنا عمليات Fio بعد المزامنة المباشرة أو استيراد CSV، وعمليات Revolut بعد استيراد CSV. راجع العمليات قبل إضافتها إلى ميزان.") }
        } else {
            items(pendingBankReviews, key = { it.transaction.id }) { review ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MizanText(review.transaction.description.ifBlank { "عملية مصرفية" }, fontWeight = FontWeight.Bold)
                        MizanText(review.institutionName + " • " + review.transaction.currency + " • " + java.text.SimpleDateFormat("yyyy/MM/dd", MizanLanguageState.locale).format(Date(review.transaction.bookingDateMillis)), style = MaterialTheme.typography.bodySmall)
                        MizanText((if (review.transaction.direction == "INCOME") "+" else "−") + money(AmountParser.parse(review.transaction.amount) ?: BigDecimal.ZERO, review.transaction.currency), fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.importBankReview(review.transaction.id) }, modifier = Modifier.weight(1f)) { MizanText("استيراد إلى ميزان") }
                            OutlinedButton(onClick = { vm.ignoreBankReview(review.transaction.id) }, modifier = Modifier.weight(1f)) { MizanText("تجاهل") }
                        }
                    }
                }
            }
        }
        item { MizanText("الحسابات المحفوظة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (bankConnections.isEmpty()) {
            item { EmptyState("لا توجد حسابات مصرفية مرتبطة", "ستظهر الحسابات هنا بعد إتمام ربط البنك بموافقتك.") }
        } else {
            items(bankConnections, key = { it.id }) { account ->
                Card {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MizanText(account.institutionName, fontWeight = FontWeight.Bold)
                        MizanText(account.accountName)
                        val connectionStatusLabel = when (account.connectionStatus) {
                            "CONNECTED" -> "متصل"
                            "DISCONNECTED" -> "غير متصل"
                            "STATEMENT_IMPORT" -> "استيراد كشف حساب"
                            else -> account.connectionStatus
                        }
                        MizanText(listOf(account.accountReference, account.currency, connectionStatusLabel).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (showFioTokenDialog) {
        AlertDialog(
            onDismissRequest = { showFioTokenDialog = false; fioTokenInput = "" },
            title = { MizanText("إضافة Fio API Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MizanText("أنشئ Token في Fio Internetbanking من الإعدادات ← API، واختر صلاحية مراقبة الحساب فقط (قراءة البيانات فقط)، وليس صلاحية إرسال المدفوعات. بعد إنشائه انتظر 5 دقائق قبل استخدامه.")
                    OutlinedTextField(
                        value = fioTokenInput,
                        onValueChange = { fioTokenInput = it.filterNot(Char::isWhitespace) },
                        label = { MizanText("Fio Token — 64 حرفاً/رقماً") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                    MizanText("يُحفظ الرمز مشفراً على هذا الجهاز ولا يدخل في النسخ الاحتياطي. لا ترسله إلى أي شخص.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { fioVault.save(fioTokenInput) }
                        .onSuccess {
                            fioTokenConfigured = true
                            fioTokenInput = ""
                            showFioTokenDialog = false
                            fioApiStatus = "تم حفظ Token بأمان. يمكنك الآن جلب عمليات آخر 90 يوماً."
                        }
                        .onFailure { fioApiStatus = it.message ?: "تعذر حفظ Token." }
                }) { MizanText("حفظ بأمان") }
            },
            dismissButton = { TextButton(onClick = { showFioTokenDialog = false; fioTokenInput = "" }) { MizanText("إلغاء") } }
        )
    }
}

@Composable private fun BankProviderCard(name: String, description: String, status: String) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccountBalance, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                MizanText(name, fontWeight = FontWeight.SemiBold)
            }
            MizanText(description, style = MaterialTheme.typography.bodySmall)
            MizanText(status, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable private fun SettingsScreen(vm: FinanceViewModel, dark: Boolean, language: String, onDark: (Boolean) -> Unit, onLanguageChange: (String) -> Unit) {
    val context = LocalContext.current
    val ioScope = rememberCoroutineScope()
    val incomeCategories by vm.incomeCategories.collectAsState()
    val expenseCategories by vm.expenseCategories.collectAsState()
    val archivedIncomeCategories by vm.archivedIncomeCategories.collectAsState()
    val archivedExpenseCategories by vm.archivedExpenseCategories.collectAsState()
    var categoryType by remember { mutableStateOf("EXPENSE") }
    var newCategoryName by remember { mutableStateOf("") }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var editingCategoryName by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<FinanceBackupSnapshot?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.createBackup { json ->
            ioScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                            ?: throw IllegalStateException("تعذر إنشاء ملف النسخة الاحتياطية")
                    }
                }.onSuccess { vm.reportBankImportError("تم حفظ النسخة الاحتياطية بنجاح") }
                    .onFailure { vm.reportBankImportError(it.message ?: "تعذر حفظ النسخة الاحتياطية") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ioScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("تعذر قراءة الملف المحدد")
                }
            }.onSuccess { json -> vm.inspectBackup(json) { pendingRestore = it } }
                .onFailure { vm.reportBankImportError(it.message ?: "تعذر قراءة ملف النسخة الاحتياطية") }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenHeading("الإعدادات", "خصص ميزان واحتفظ بنسخة آمنة من بياناتك.")
        MizanText("لغة التطبيق", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = language == "ar", onClick = { onLanguageChange("ar") }, label = { MizanText("العربية") })
            FilterChip(selected = language == "en", onClick = { onLanguageChange("en") }, label = { MizanText("English") })
        }
        HorizontalDivider()
        MizanText("العملة الرئيسية", style = MaterialTheme.typography.titleMedium)
        var expanded by remember { mutableStateOf(false) }
        Box { OutlinedButton(onClick = { expanded = true }) { MizanText("${vm.currency}  •  تغيير العملة") }; DropdownMenu(expanded, { expanded = false }) { listOf("EUR", "USD", "IQD", "GBP", "CZK", "HUF", "PLN", "SAR", "AED").forEach { DropdownMenuItem(text = { MizanText(it) }, onClick = { vm.changeCurrency(it); expanded = false }) } } }
        MizanText("ملاحظة: لا يتم تحويل العمليات المسجلة تلقائياً عند تغيير العملة. تبقى كل عملية محفوظة بعملتها الأصلية.", style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) { MizanText("الوضع الداكن", Modifier.weight(1f)); Switch(dark, onDark) }
        HorizontalDivider()
        MizanText("إدارة التصنيفات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        MizanText("افصل تصنيفات الدخل عن المصروفات. تعديل الاسم يحدّث العمليات السابقة المرتبطة به، أما التصنيف المستخدم فلا يمكن إخفاؤه حتى لا تختفي بياناته من دون قصد.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = categoryType == "EXPENSE", onClick = { categoryType = "EXPENSE"; newCategoryName = "" }, label = { MizanText("المصروفات") })
            FilterChip(selected = categoryType == "INCOME", onClick = { categoryType = "INCOME"; newCategoryName = "" }, label = { MizanText("الدخل") })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = newCategoryName, onValueChange = { newCategoryName = it }, label = { MizanText("اسم التصنيف الجديد") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { vm.addCategory(categoryType, newCategoryName); newCategoryName = "" }, enabled = newCategoryName.isNotBlank()) { MizanText("إضافة") }
        }
        val visibleCategories = if (categoryType == "INCOME") incomeCategories else expenseCategories
        if (visibleCategories.isEmpty()) MizanText("لا توجد تصنيفات بعد.", style = MaterialTheme.typography.bodySmall)
        visibleCategories.forEach { category ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MizanText(category.name, Modifier.weight(1f))
                IconButton(onClick = { editingCategory = category; editingCategoryName = category.name }) { Icon(Icons.Default.Edit, contentDescription = "تعديل ${category.name}") }
                IconButton(onClick = { vm.archiveCategory(category.id) }) { Icon(Icons.Default.VisibilityOff, contentDescription = "إخفاء ${category.name}") }
            }
        }
        val archivedCategories = if (categoryType == "INCOME") archivedIncomeCategories else archivedExpenseCategories
        if (archivedCategories.isNotEmpty()) {
            MizanText("التصنيفات المخفية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            archivedCategories.forEach { category ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MizanText(category.name, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { vm.restoreCategory(category.id) }) { MizanText("استعادة") }
                }
            }
        }
        HorizontalDivider()
        MizanText("النسخ الاحتياطي والاستعادة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        MizanText("يحفظ الملف معاملاتك وميزانياتك وإعداداتك وبيانات استيراد البنوك. لا يحتوي على كلمات مرور أو رموز دخول مصرفية.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { exportLauncher.launch("mizan-backup.json") }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Backup, null)
            Spacer(Modifier.width(8.dp))
            MizanText("إنشاء نسخة احتياطية")
        }
        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Restore, null)
            Spacer(Modifier.width(8.dp))
            MizanText("اختيار ملف للاستعادة")
        }
        MizanText("تنبيه: الاستعادة تستبدل بيانات ميزان الحالية بالكامل. احتفظ بنسخة حديثة قبل المتابعة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        MizanText("Mizan 1.0.0 • البيانات محفوظة محلياً على هذا الجهاز", style = MaterialTheme.typography.bodySmall)
    }
    editingCategory?.let { category ->
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { MizanText("تعديل التصنيف") },
            text = { OutlinedTextField(value = editingCategoryName, onValueChange = { editingCategoryName = it }, label = { MizanText("اسم التصنيف") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.renameCategory(category.id, editingCategoryName); editingCategory = null }) { MizanText("حفظ") } },
            dismissButton = { TextButton(onClick = { editingCategory = null }) { MizanText("إلغاء") } }
        )
    }
    pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { MizanText("معاينة النسخة الاحتياطية") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MizanText("الملف صالح ويمكن استعادته.")
                MizanText("المعاملات: ${backup.transactions.size}")
                MizanText("الميزانيات: ${backup.budgets.size}")
                MizanText("الإعدادات: ${backup.settings.size}")
                MizanText("الحسابات المصرفية: ${backup.bankConnections.size}")
                MizanText("عمليات الاستيراد المصرفي: ${backup.bankImportedTransactions.size}")
                MizanText("سيتم استبدال جميع البيانات الحالية بهذه النسخة.", color = MaterialTheme.colorScheme.error)
            } },
            confirmButton = { TextButton(onClick = { vm.restoreBackup(backup); pendingRestore = null }) { MizanText("استعادة واستبدال البيانات") } },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { MizanText("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun MizanDatePickerDialog(
    initialDateMillis: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initialLocalDate = Instant.ofEpochMilli(initialDateMillis).atZone(zone).toLocalDate()
    val pickerInitialMillis = initialLocalDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(initialSelectedDateMillis = pickerInitialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { utcMillis ->
                    val selectedLocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    onSelect(selectedLocalDate.atStartOfDay(zone).toInstant().toEpochMilli())
                }
            }) { MizanText("اختيار") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { MizanText("إلغاء") } }
    ) { DatePicker(state = state) }
}

private fun defaultCategories(type: String): List<String> = if (type == "INCOME") {
    listOf("راتب", "عمل تجاري", "عمل حر", "استثمار", "هدية", "غير مصنف", "أخرى")
} else {
    listOf("طعام", "مواصلات", "سكن", "تسوق", "صحة", "ترفيه", "تعليم", "فواتير", "غير مصنف", "أخرى")
}

@Composable private fun AddTransactionDialog(incomeCategories: List<String>, expenseCategories: List<String>, onDismiss: () -> Unit, onSave: (String, String, String, String, String, Boolean, Long) -> Unit) {
    var type by remember { mutableStateOf("EXPENSE") }; var amount by remember { mutableStateOf("") }; var category by remember { mutableStateOf("طعام") }; var categoryMenuExpanded by remember { mutableStateOf(false) }; var desc by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("") }; var applyToMerchant by remember { mutableStateOf(false) }; var selectedDate by remember { mutableLongStateOf(System.currentTimeMillis()) }; var showDatePicker by remember { mutableStateOf(false) }; var showBulkConfirm by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }
    val categoryOptions = (defaultCategories(type) + if (type == "INCOME") incomeCategories else expenseCategories).distinct().sorted()
    AlertDialog(onDismissRequest = onDismiss, title = { MizanText("إضافة عملية") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row { FilterChip(type == "EXPENSE", { type = "EXPENSE"; if (category !in defaultCategories("EXPENSE")) category = "طعام" }, label = { MizanText("مصروف") }); Spacer(Modifier.width(8.dp)); FilterChip(type == "INCOME", { type = "INCOME"; if (category !in defaultCategories("INCOME")) category = "راتب" }, label = { MizanText("دخل") }) }
        OutlinedButton(onClick = { showDatePicker = true }) { MizanText("تاريخ العملية: " + java.text.SimpleDateFormat("yyyy/MM/dd", MizanLanguageState.locale).format(Date(selectedDate))) }
        OutlinedTextField(amount, { amount = it }, label = { MizanText("المبلغ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        Box {
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { MizanText("التصنيف") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { categoryMenuExpanded = true }) {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = localizeMizanText("عرض التصنيفات", MizanLanguageState.current))
                    }
                },
                modifier = Modifier.fillMaxWidth()
                    .semantics { contentDescription = localizeMizanText("التصنيف", MizanLanguageState.current) }
            )
            DropdownMenu(
                expanded = categoryMenuExpanded,
                onDismissRequest = { categoryMenuExpanded = false },
                modifier = Modifier.heightIn(max = 280.dp)
            ) {
                categoryOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { MizanText(option) },
                        onClick = {
                            category = option
                            categoryMenuExpanded = false
                        }
                    )
                }
            }
        }
        OutlinedTextField(desc, { desc = it }, label = { MizanText(if (type == "INCOME") "اسم التاجر / مصدر الدخل" else "الوصف") }, singleLine = true)
        if (type == "INCOME" && desc.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = applyToMerchant, onCheckedChange = { applyToMerchant = it })
                MizanText("تطبيق هذا التصنيف على كل الدخل السابق من هذا التاجر")
            }
        }
        OutlinedTextField(notes, { notes = it }, label = { MizanText("ملاحظات") })
        error?.let { MizanText(it, color = MaterialTheme.colorScheme.error) }
    } }, confirmButton = { TextButton(onClick = { if (AmountParser.parse(amount)?.let { it > BigDecimal.ZERO } != true) error = "أدخل مبلغاً صحيحاً" else if (type == "INCOME" && applyToMerchant && desc.isNotBlank()) showBulkConfirm = true else onSave(type, amount, category.ifBlank { "أخرى" }, desc, notes, false, selectedDate) }) { MizanText("حفظ") } }, dismissButton = { TextButton(onClick = onDismiss) { MizanText("إلغاء") } })
    if (showDatePicker) { MizanDatePickerDialog(initialDateMillis = selectedDate, onDismiss = { showDatePicker = false }, onSelect = { selectedDate = it; showDatePicker = false }) }
    if (showBulkConfirm) AlertDialog(onDismissRequest = { showBulkConfirm = false }, title = { MizanText("تأكيد تحديث التصنيفات") }, text = { MizanText("سيتم تغيير تصنيف جميع عمليات الدخل السابقة والحالية المسجلة باسم هذا التاجر إلى «${category.ifBlank { "أخرى" }}». هل تريد المتابعة؟") }, confirmButton = { TextButton(onClick = { showBulkConfirm = false; onSave(type, amount, category.ifBlank { "أخرى" }, desc, notes, true, selectedDate) }) { MizanText("تأكيد وتحديث الكل") } }, dismissButton = { TextButton(onClick = { showBulkConfirm = false }) { MizanText("العودة") } })
}


@Composable private fun EmptyState(title: String, body: String) { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Inbox, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(40.dp)); MizanText(title, fontWeight = FontWeight.SemiBold); MizanText(body, style = MaterialTheme.typography.bodySmall) } }
private fun money(value: BigDecimal, currency: String): String = try { NumberFormat.getNumberInstance(MizanLanguageState.locale).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(value) + " " + currency } catch (_: Exception) { "$value $currency" }
