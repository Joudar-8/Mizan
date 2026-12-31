package com.mizan.finance

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

val LocalMizanLanguage = compositionLocalOf { "ar" }

private val englishStrings = mapOf(
    "تمت إضافة التصنيف" to "Category added",
    "تعذرت إضافة التصنيف" to "Could not add category",
    "تم تعديل التصنيف وتحديث العمليات المرتبطة به" to "Category updated and matching transactions changed",
    "تعذر تعديل التصنيف" to "Could not update category",
    "تم إخفاء التصنيف" to "Category archived",
    "تعذر إخفاء التصنيف" to "Could not archive category",
    "تم حفظ الدخل وتحديث تصنيف العمليات السابقة من هذا التاجر" to "Income saved and previous transactions from this merchant recategorized",
    "تمت إضافة العملية" to "Transaction added",
    "تعذر الحفظ" to "Could not save",
    "تم تحديث العملية" to "Transaction updated",
    "تعذر تحديث العملية" to "Could not update transaction",
    "تم حذف العملية" to "Transaction deleted",
    "تعذر حذف العمليات" to "Could not delete transactions",
    "تعذر قراءة كشف " to "Could not read the ",
    "تم استيراد العملية إلى سجل ميزان" to "Transaction imported into Mizan",
    "هذه العملية لم تعد معلّقة أو سبق استيرادها" to "This transaction is no longer pending or was already imported",
    "تعذر استيراد العملية" to "Could not import transaction",
    "تم تجاهل العملية المصرفية" to "Bank transaction ignored",
    "تعذر تجاهل العملية" to "Could not ignore transaction",
    "تعذر إنشاء النسخة الاحتياطية" to "Could not create backup",
    "ملف النسخة الاحتياطية غير صالح" to "The backup file is invalid",
    "تمت استعادة النسخة الاحتياطية بنجاح" to "Backup restored successfully",
    "تعذرت استعادة النسخة الاحتياطية" to "Could not restore backup",
    "اليوم" to "Today",
    "ميزان" to "Mizan",
    "الإعدادات" to "Settings",
    "المظهر" to "Appearance",
    "الرئيسية" to "Home",
    "العمليات" to "Transactions",
    "الميزانية" to "Budget",
    "التقارير" to "Reports",
    "البنوك" to "Banks",
    "إضافة" to "Add",
    "حسناً" to "OK",
    "مرحباً بك في" to "Welcome to",
    "إجمالي رصيدك" to "Your total balance",
    "نظرة عامة" to "Overview",
    "الأسبوع" to "Week",
    "الشهر" to "Month",
    "الدخل" to "Income",
    "المصروفات" to "Expenses",
    "طعام" to "Food",
    "مواصلات" to "Transportation",
    "سكن" to "Housing",
    "تسوق" to "Shopping",
    "صحة" to "Health",
    "ترفيه" to "Entertainment",
    "تعليم" to "Education",
    "فواتير" to "Bills",
    "غير مصنف" to "Uncategorized",
    "أخرى" to "Other",
    "راتب" to "Salary",
    "عمل تجاري" to "Business",
    "عمل حر" to "Freelance",
    "استثمار" to "Investment",
    "هدية" to "Gift",
    "توزيع الحركة المالية" to "Cash flow",
    "آخر العمليات" to "Recent transactions",
    "لا توجد عمليات بعد" to "No transactions yet",
    "ابدأ بإضافة أول دخل أو مصروف لتظهر لك صورتك المالية هنا." to "Add your first income or expense to see your financial overview here.",
    "إضافة دخل أو مصروف" to "Add income or expense",
    "الكل" to "All",
    "كل الفترات" to "All periods",
    "كل التصنيفات" to "All categories",
    "هذا الشهر" to "This month",
    "آخر 30 يوماً" to "Last 30 days",
    "راجع دخلك ومصروفاتك وابحث وعدّل سجلاتك." to "Review, search and edit your income and expenses.",
    "ابحث بالوصف أو التصنيف أو المبلغ" to "Search description, category or amount",
    "مسح البحث" to "Clear search",
    "تحديد عمليات" to "Select transactions",
    "إلغاء تحديد الكل" to "Deselect all",
    "تحديد الكل" to "Select all",
    "حذف" to "Delete",
    "إلغاء" to "Cancel",
    "لا توجد نتائج" to "No results",
    "أضف عملية أو غيّر عامل التصفية." to "Add a transaction or change the filter.",
    "تأكيد حذف العملية" to "Confirm transaction deletion",
    "تأكيد حذف العمليات" to "Confirm transaction deletion",
    "هل تريد حذف هذه العملية؟" to "Delete this transaction?",
    "تعديل" to "Edit",
    "تعديل العملية" to "Edit transaction",
    "دخل" to "Income",
    "مصروف" to "Expense",
    "المبلغ" to "Amount",
    "التصنيف" to "Category",
    "إضافة Fio API Token" to "Add Fio API token",
    "أنشئ Token في Fio Internetbanking من الإعدادات ← API، واختر صلاحية مراقبة الحساب فقط (قراءة البيانات فقط)، وليس صلاحية إرسال المدفوعات. بعد إنشائه انتظر 5 دقائق قبل استخدامه." to "Create a token in Fio Internetbanking under Settings → API. Choose account monitoring only (read-only), not payment submission. Wait 5 minutes after creating it before use.",
    "Fio Token — 64 حرفاً/رقماً" to "Fio token — 64 characters/digits",
    "يُحفظ الرمز مشفراً على هذا الجهاز ولا يدخل في النسخ الاحتياطي. لا ترسله إلى أي شخص." to "The token is encrypted on this device and excluded from backups. Do not share it.",
    "حفظ بأمان" to "Save securely",
    "تغيير Token" to "Change token",
    "إضافة Token" to "Add token",
    "حذف Token" to "Remove token",
    "Token محفوظ على هذا الجهاز" to "Token saved on this device",
    "لم تتم إضافة Token بعد" to "No token added yet",
    "جلب عمليات آخر 90 يوماً" to "Fetch transactions from the last 90 days",
    "تم حذف Token المحفوظ من هذا الجهاز." to "Saved token removed from this device.",
    "تم حفظ Token بأمان. يمكنك الآن جلب عمليات آخر 90 يوماً." to "Token saved securely. You can now fetch the last 90 days of transactions.",
    "لا يوجد Token محفوظ لـ Fio. أضفه أولاً." to "No Fio token is saved. Add one first.",
    "تعذر الاتصال بـ Fio." to "Could not connect to Fio.",
    "تعذر حفظ Token." to "Could not save the token.",
    "ربط مباشر للقراءة فقط عبر Fio API Banking Token، مع استيراد CSV كخيار احتياطي." to "Read-only direct connection through the Fio API Banking token, with CSV import as a fallback.",
    "ربط Fio المباشر للقراءة فقط قيد الاختبار باستخدام Token. أما Revolut فيعتمد على استيراد CSV فقط. لم يتم التحقق من اتصال Fio الفعلي حتى الآن." to "Fio read-only direct connection is under test using a token. Revolut remains CSV-only. A live Fio connection has not yet been verified.",
    "صلاحية مراقبة الحساب فقط" to "Account monitoring only",
    "عرض التصنيفات" to "Show categories",
    "التصنيف" to "Category",
    "الوصف" to "Description",
    "ملاحظات" to "Notes",
    "أدخل مبلغاً صحيحاً أكبر من صفر" to "Enter a valid amount greater than zero",
    "التصنيف مطلوب" to "Category is required",
    "حفظ التعديلات" to "Save changes",
    "تابع حدود إنفاقك والمبلغ المتبقي خلال الشهر." to "Track your spending limit and the amount remaining this month.",
    "الميزانية المحددة" to "Budget limit",
    "لم تحدد ميزانية" to "No budget set",
    "المصروف هذا الشهر" to "Spent this month",
    "المتبقي" to "Remaining",
    "تجاوزت الميزانية الشهرية." to "You have exceeded your monthly budget.",
    "تنبيه: وصلت إلى 80% من الميزانية." to "Warning: You have used 80% of your budget.",
    "أدخل مبلغاً صحيحاً، ويمكن استخدام الفاصلة أو النقطة العشرية" to "Enter a valid amount. A comma or period can be used as the decimal separator.",
    "حفظ الميزانية" to "Save budget",
    "كل السنوات" to "All years",
    "التقارير والتحليل" to "Reports & analysis",
    "افهم اتجاهاتك المالية وقارن نتائجك بين الفترات." to "Understand your financial trends and compare periods.",
    "نطاق التقرير" to "Report range",
    "سنة محددة" to "Selected year",
    "تاريخ محدد" to "Selected date",
    "الرصيد الكلي لكل السنوات" to "Total balance across all years",
    "مجموع الدخل ناقص المصروفات لكل العمليات المسجلة بالعملة الرئيسية" to "Total income minus expenses for all transactions recorded in the primary currency",
    "المقارنة السنوية" to "Yearly comparison",
    "لا توجد بيانات سنوية" to "No yearly data",
    "أضف عملياتك لتظهر المقارنة بين السنوات." to "Add transactions to see comparisons between years.",
    "صافي السنة" to "Annual net",
    "دخل السنة ناقص مصروفاتها" to "Annual income minus expenses",
    "الرصيد التراكمي حتى نهاية السنة" to "Cumulative balance through year-end",
    "يشمل صافي السنوات السابقة والعمليات حتى نهاية السنة المحددة" to "Includes the net results of previous years and all transactions through the end of the selected year.",
    "مقارنة مع" to "Compared with",
    "دخل السنة السابقة" to "Previous year's income",
    "مصروفات السنة السابقة" to "Previous year's expenses",
    "فرق المصروفات السنوي" to "Year-over-year expense difference",
    "المصروفات أعلى من السنة السابقة" to "Expenses are higher than last year",
    "المصروفات أقل من السنة السابقة" to "Expenses are lower than last year",
    "المصروفات مساوية للسنة السابقة" to "Expenses are unchanged from last year",
    "الرصيد التراكمي لجميع العمليات حتى نهاية هذا اليوم" to "Cumulative balance from all transactions through this day",
    "دخل هذا اليوم" to "Income on this day",
    "مصروفات هذا اليوم" to "Expenses on this day",
    "صافي هذا اليوم" to "Net for this day",
    "دخل اليوم ناقص مصروفاته" to "Daily income minus expenses",
    "ملخص الشهر الحالي" to "Current month summary",
    "دخل هذا الشهر" to "Income this month",
    "مصروفات هذا الشهر" to "Expenses this month",
    "مقارنة المصروفات مع الشهر السابق" to "Expenses compared with last month",
    "المصروفات حسب التصنيف هذا الشهر" to "Expenses by category this month",
    "لا توجد بيانات كافية" to "Not enough data",
    "ستظهر تفاصيل التصنيفات بعد تسجيل المصروفات." to "Category details will appear after you record expenses.",
    "الأرصدة والمقارنات محسوبة بالعملة الرئيسية الحالية فقط. لا يتم جمع العملات المختلفة دون سعر صرف موثوق." to "Balances and comparisons use the current primary currency only. Different currencies are not combined without a reliable exchange rate.",
    "الدخل مقابل المصروفات سنوياً" to "Income vs. expenses by year",
    "لا توجد مبالغ كافية لعرض الرسم." to "There are not enough amounts to display this chart.",
    "توزيع المصروفات" to "Expense breakdown",
    "ترميز ملف CSV غير مدعوم" to "CSV file encoding is not supported",
    "تعذر فتح الملف المحدد" to "Could not open the selected file",
    "تعذر فتح ملف كشف Fio" to "Could not open the Fio statement file",
    "تعذر فتح ملف كشف Revolut" to "Could not open the Revolut statement file",
    "البنوك والحسابات" to "Banks & accounts",
    "إدارة الربط المصرفي ومراجعة العمليات قبل إضافتها إلى ميزان." to "Manage bank connections and review transactions before adding them to Mizan.",
    "حالة التكامل المصرفي" to "Bank integration status",
    "هذه النسخة تجهّز قاعدة البيانات ومسار الاستيراد، لكنها لا تنشئ اتصالاً مباشراً بالبنوك بعد." to "This version prepares the database and import workflow, but does not yet connect directly to banks.",
    "لن نطلب منك كلمة مرور البنك أو رقم PIN داخل التطبيق." to "We will never ask for your bank password or PIN in the app.",
    "البنوك ذات الأولوية" to "Priority banks",
    "الخطة المعتمدة: ربط مباشر عبر API Banking باستخدام Token، مع استيراد CSV كخيار احتياطي. المتاح حالياً هو استيراد CSV فقط." to "Planned: direct Fio API Banking connection using a token, with CSV import as a fallback. CSV import is currently available.",
    "الربط المباشر قيد التطوير" to "Direct connection in development",
    "اختيار كشف حساب Fio بصيغة CSV" to "Choose Fio CSV statement",
    "الخطة المعتمدة: استيراد كشوف CSV فقط. لن نطلب Token أو بيانات دخول Revolut." to "Planned: CSV statement import only. We will not ask for a Revolut token or login credentials.",
    "استيراد CSV متاح" to "CSV import available",
    "اختيار كشف حساب Revolut بصيغة CSV" to "Choose Revolut CSV statement",
    "البنوك الأوروبية الأخرى" to "Other European banks",
    "يمكن دراسة إضافتها لاحقاً عبر مزود Open Banking مرخّص بعد التحقق من التغطية والتكلفة." to "Other banks may be added later through a licensed Open Banking provider after checking coverage and cost.",
    "مرحلة مستقبلية" to "Future phase",
    "عمليات بانتظار المراجعة" to "Transactions awaiting review",
    "لا توجد عمليات معلّقة" to "No pending transactions",
    "متصل" to "Connected",
    "غير متصل" to "Disconnected",
    "استيراد كشف حساب" to "Statement import",
    "ستظهر هنا عمليات Fio بعد المزامنة المباشرة أو استيراد CSV، وعمليات Revolut بعد استيراد CSV. راجع العمليات قبل إضافتها إلى ميزان." to "Fio transactions will appear here after direct sync or CSV import, and Revolut transactions after CSV import. Review each transaction before adding it to Mizan.",
    "ستظهر هنا العمليات بعد استيرادها من مزود مصرفي. لا يوجد اتصال مباشر مفعّل حالياً." to "Transactions will appear here after importing a bank statement. No direct bank connection is active yet.",
    "عملية مصرفية" to "Bank transaction",
    "استيراد إلى ميزان" to "Import to Mizan",
    "تجاهل" to "Ignore",
    "الحسابات المحفوظة" to "Saved accounts",
    "لا توجد حسابات مصرفية مرتبطة" to "No bank accounts connected",
    "ستظهر الحسابات هنا بعد إتمام ربط البنك بموافقتك." to "Accounts will appear here after you authorize a bank connection.",
    "تم حفظ النسخة الاحتياطية بنجاح" to "Backup saved successfully",
    "تعذر حفظ النسخة الاحتياطية" to "Could not save backup",
    "تعذر قراءة الملف المحدد" to "Could not read the selected file",
    "تعذر قراءة ملف النسخة الاحتياطية" to "Could not read the backup file",
    "خصص ميزان واحتفظ بنسخة آمنة من بياناتك." to "Customize Mizan and keep a safe copy of your data.",
    "العملة الرئيسية" to "Primary currency",
    "تغيير العملة" to "Change currency",
    "ملاحظة: لا يتم تحويل العمليات المسجلة تلقائياً عند تغيير العملة. تبقى كل عملية محفوظة بعملتها الأصلية." to "Note: Existing transactions are not automatically converted when you change currency. Each transaction remains stored in its original currency.",
    "الوضع الداكن" to "Dark mode",
    "إدارة التصنيفات" to "Manage categories",
    "افصل تصنيفات الدخل عن المصروفات. تعديل الاسم يحدّث العمليات السابقة المرتبطة به، أما التصنيف المستخدم فلا يمكن إخفاؤه حتى لا تختفي بياناته من دون قصد." to "Keep income and expense categories separate. Renaming a category also updates its linked transactions. Categories in use cannot be archived, so transaction history remains clear.",
    "المصروفات" to "Expenses",
    "اسم التصنيف الجديد" to "New category name",
    "لا توجد تصنيفات بعد." to "No categories yet.",
    "التصنيفات المخفية" to "Archived categories",
    "استعادة" to "Restore",
    "النسخ الاحتياطي والاستعادة" to "Backup & restore",
    "يحفظ الملف معاملاتك وميزانياتك وإعداداتك وبيانات استيراد البنوك. لا يحتوي على كلمات مرور أو رموز دخول مصرفية." to "The file contains your transactions, budgets, settings and bank-import data. It does not contain passwords or bank access tokens.",
    "إنشاء نسخة احتياطية" to "Create backup",
    "اختيار ملف للاستعادة" to "Choose a file to restore",
    "تنبيه: الاستعادة تستبدل بيانات ميزان الحالية بالكامل. احتفظ بنسخة حديثة قبل المتابعة." to "Warning: Restoring replaces all current Mizan data. Keep a recent backup before continuing.",
    "Mizan 1.0.0 • البيانات محفوظة محلياً على هذا الجهاز" to "Mizan 1.0.0 • Your data is stored locally on this device",
    "لغة التطبيق" to "App language",
    "العربية" to "Arabic",
    "تعديل التصنيف" to "Edit category",
    "اسم التصنيف" to "Category name",
    "حفظ" to "Save",
    "معاينة النسخة الاحتياطية" to "Preview backup",
    "الملف صالح ويمكن استعادته." to "The file is valid and can be restored.",
    "سيتم استبدال جميع البيانات الحالية بهذه النسخة." to "All current data will be replaced by this backup.",
    "استعادة واستبدال البيانات" to "Restore and replace data",
    "اختيار" to "Select",
    "راتب" to "Salary",
    "عمل تجاري" to "Business",
    "عمل حر" to "Freelance",
    "استثمار" to "Investment",
    "هدية" to "Gift",
    "أخرى" to "Other",
    "طعام" to "Food",
    "مواصلات" to "Transportation",
    "سكن" to "Housing",
    "تسوق" to "Shopping",
    "صحة" to "Health",
    "ترفيه" to "Entertainment",
    "تعليم" to "Education",
    "فواتير" to "Bills",
    "إضافة عملية" to "Add transaction",
    "اسم التاجر / مصدر الدخل" to "Merchant / income source",
    "تطبيق هذا التصنيف على كل الدخل السابق من هذا التاجر" to "Apply this category to all previous income from this merchant",
    "أدخل مبلغاً صحيحاً" to "Enter a valid amount",
    "تأكيد تحديث التصنيفات" to "Confirm category update",
    "تأكيد وتحديث الكل" to "Confirm and update all",
    "العودة" to "Back",
    "عملية" to "transaction",
    "صف" to "row",
    "تاريخ العملية: " to "Transaction date: ",
    "لا يمكن التراجع عن حذف عمليات السجل." to "Deleting ledger transactions cannot be undone.",
    "إذا كانت هناك عملية مستوردة من كشف بنك، فسيتم حذفها من السجل وإعادتها إلى قائمة المراجعة البنكية؛ ويمكن استيرادها مرة أخرى." to "If this transaction came from a bank statement, it will be removed from the ledger and returned to bank review so it can be imported again.",
    "تنبيه: وصلت إلى 80% من الميزانية." to "Warning: You have used 80% of your budget.",
    "عمليات" to "transactions",
    "محددة" to "selected",
    "إخفاء" to "Archive",
    "استيراد" to "Import",
    "لا يمكن التراجع عن حذف عمليات السجل." to "Deleting ledger transactions cannot be undone.",
    "ربط Fio المباشر للقراءة فقط قيد الاختبار باستخدام Token. أما Revolut فيعتمد على استيراد CSV فقط. لم يتم التحقق من اتصال Fio الفعلي حتى الآن." to "Fio read-only direct connection using a token is under testing. Revolut remains CSV-import only. A live Fio account has not yet been verified.",
    "ربط مباشر للقراءة فقط عبر Fio API Banking Token، مع استيراد CSV كخيار احتياطي." to "Read-only direct connection through the Fio API Banking token, with CSV import as a fallback.",
    "Token محفوظ على هذا الجهاز" to "Token saved on this device",
    "لم تتم إضافة Token بعد" to "No token added yet",
    "تغيير Token" to "Change token",
    "إضافة Token" to "Add token",
    "حذف Token" to "Delete token",
    "تم حذف Token المحفوظ من هذا الجهاز." to "The saved token was removed from this device.",
    "جلب عمليات آخر 90 يوماً" to "Fetch transactions from the last 90 days",
    "إضافة Fio API Token" to "Add Fio API token",
    "أنشئ Token في Fio Internetbanking من الإعدادات ← API، واختر صلاحية مراقبة الحساب فقط (قراءة البيانات فقط)، وليس صلاحية إرسال المدفوعات. بعد إنشائه انتظر 5 دقائق قبل استخدامه." to "Create a token in Fio Internetbanking under Settings → API. Choose account monitoring (read-only), not payment submission. Wait five minutes after creating it before use.",
    "Fio Token — 64 حرفاً/رقماً" to "Fio token — 64 characters",
    "يُحفظ الرمز مشفراً على هذا الجهاز ولا يدخل في النسخ الاحتياطي. لا ترسله إلى أي شخص." to "The token is encrypted on this device and excluded from backups. Never share it.",
    "تم حفظ Token بأمان. يمكنك الآن جلب عمليات آخر 90 يوماً." to "Token saved securely. You can now fetch the last 90 days of transactions.",
    "تعذر حفظ Token." to "Could not save token.",
    "حفظ بأمان" to "Save securely",
    "إلغاء" to "Cancel",
    "لا يوجد Token محفوظ لـ Fio. أضفه أولاً." to "No Fio token is saved. Add one first.",
    "تعذر الاتصال بـ Fio." to "Could not connect to Fio.",
    "متصل" to "Connected",
    "غير متصل" to "Disconnected",
    "استيراد كشف حساب" to "Statement import"
)

object MizanLanguageState {
    @Volatile var current: String = "ar"
    val locale: java.util.Locale
        get() = if (current == "en") java.util.Locale.UK else java.util.Locale("ar")
}

fun localizeMizanText(value: String, language: String): String {
    if (language != "en") return value
    englishStrings[value]?.let { return it }
    return when {
        value.startsWith("صافي الحركة خلال ") -> "Net movement for " + when (value.removePrefix("صافي الحركة خلال ")) {
            "اليوم" -> "Today"
            "الأسبوع" -> "This week"
            "الشهر" -> "This month"
            else -> value.removePrefix("صافي الحركة خلال ")
        }
        value.startsWith("النتائج: ") -> "Results: " + value.removePrefix("النتائج: ")
        Regex("^\\d+ محددة$").matches(value) -> value.removeSuffix(" محددة") + " selected"
        value.startsWith("السنة: ") -> "Year: " + value.removePrefix("السنة: ")
        value.startsWith("مقارنة مع ") -> "Compared with " + value.removePrefix("مقارنة مع ")
        value.contains("•  تغيير العملة") -> value.replace("•  تغيير العملة", "•  Change currency")
        value.startsWith("التاريخ: ") -> "Date: " + value.removePrefix("التاريخ: ")
        value.startsWith("العملة: ") -> "Currency: " + value.removePrefix("العملة: ")
        value.startsWith("الرصيد التراكمي حتى نهاية السنة: ") -> "Cumulative balance through year-end: " + value.substringAfter("الرصيد التراكمي حتى نهاية السنة: ")
        value.startsWith("الرصيد التراكمي حتى نهاية ") -> "Cumulative balance through " + value.removePrefix("الرصيد التراكمي حتى نهاية ")
        value.startsWith("إجمالي الدخل في ") -> "Total income in " + value.removePrefix("إجمالي الدخل في ")
        value.startsWith("إجمالي المصروفات في ") -> "Total expenses in " + value.removePrefix("إجمالي المصروفات في ")
        value.startsWith("مصروفات الشهر السابق: ") -> "Previous month's expenses: " + value.removePrefix("مصروفات الشهر السابق: ")
        value.startsWith("استهلاك الميزانية: ") -> "Budget used: " + value.removePrefix("استهلاك الميزانية: ")
        value.startsWith("ميزانية الشهر (") -> "Monthly budget (" + value.removePrefix("ميزانية الشهر (")
        value.startsWith("الرصيد الكلي حتى ") -> "Total balance through " + value.removePrefix("الرصيد الكلي حتى ")
        value.startsWith("تاريخ العملية: ") -> "Transaction date: " + value.removePrefix("تاريخ العملية: ")
        value.startsWith("(Fio) أُضيفت ") -> value.replace("(Fio) أُضيفت ", "Fio: ").replace(" عملية للمراجعة، والمكرر: ", " transactions staged for review; duplicates: ").replace("؛ تعذّر فهم ", "; could not parse ").replace(" صف (أرقام الصفوف: ", " rows (row numbers: ")
        value.startsWith("Fio: تم جلب ") -> value.replace("Fio: تم جلب ", "Fio: fetched ").replace(" عملية؛ أضيفت ", " transactions; staged ").replace(" للمراجعة؛ المكرر: ", " for review; duplicates: ").replace(" للمراجعة؛ المكرر: ", " for review; duplicates: ").removeSuffix(" للمراجعة؛ المكرر: ")
        value.startsWith("(Revolut) أُضيفت ") -> value.replace("(Revolut) أُضيفت ", "Revolut: ").replace(" عملية للمراجعة، والمكرر: ", " transactions staged for review; duplicates: ").replace("؛ تعذّر فهم ", "; could not parse ").replace(" صف (أرقام الصفوف: ", " rows (row numbers: ")
        value.startsWith("تعذر قراءة كشف Fio") -> "Could not read the Fio statement"
        value.startsWith("تعذر قراءة كشف Revolut") -> "Could not read the Revolut statement"
        value.startsWith("تعذر إنشاء ملف النسخة الاحتياطية") -> "Could not create the backup file"
        value.startsWith("تم حذف ") && value.endsWith(" عملية") -> "Deleted " + value.removePrefix("تم حذف ").removeSuffix(" عملية") + " transactions"
        value.startsWith("المعاملات: ") -> "Transactions: " + value.removePrefix("المعاملات: ")
        value.startsWith("الميزانيات: ") -> "Budgets: " + value.removePrefix("الميزانيات: ")
        value.startsWith("الإعدادات: ") -> "Settings: " + value.removePrefix("الإعدادات: ")
        value.startsWith("الحسابات المصرفية: ") -> "Bank accounts: " + value.removePrefix("الحسابات المصرفية: ")
        value.startsWith("عمليات الاستيراد المصرفي: ") -> "Imported bank transactions: " + value.removePrefix("عمليات الاستيراد المصرفي: ")
        value.startsWith("تم حذف ") && value.endsWith(" عملية") -> "Deleted " + value.removePrefix("تم حذف ").removeSuffix(" عملية") + " transactions"
        value.startsWith("هل تريد حذف ") -> {
            val mainQuestion = value.substringBefore(" إذا كانت هناك")
            val deletionTail = value.substringAfter(" إذا كانت هناك", "")
            "Delete " + mainQuestion.removePrefix("هل تريد حذف ").replace(" عملية محددة؟", " selected transactions?") +
                if (deletionTail.isNotBlank()) " If a transaction was imported from a bank statement, it will be removed from the ledger and returned to bank review so it can be imported again. Ledger deletions cannot be undone." else ""
        }
        value.startsWith("سيتم تغيير تصنيف جميع عمليات الدخل") -> "The category of all past and current income transactions recorded under this merchant will be changed to " + value.substringAfter(" إلى ") .replace("». هل تريد المتابعة؟", ". Continue?")
        value.startsWith("تعذر قراءة كشف ") -> "Could not read the " + value.removePrefix("تعذر قراءة كشف ")
        else -> value
    }
}

@Composable
fun MizanText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (androidx.compose.ui.text.TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    val language = LocalMizanLanguage.current
    Text(
        text = localizeMizanText(text, language),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style
    )
}
