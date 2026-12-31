package com.mizan.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class MizanLocalizationTest {
    @Test
    fun arabicRemainsTheDefaultLanguage() {
        assertEquals("الإعدادات", localizeMizanText("الإعدادات", "ar"))
    }

    @Test
    fun englishTranslatesCommonNavigationAndFinanceLabels() {
        assertEquals("Settings", localizeMizanText("الإعدادات", "en"))
        assertEquals("Transactions", localizeMizanText("العمليات", "en"))
        assertEquals("Income this month", localizeMizanText("دخل هذا الشهر", "en"))
    }

    @Test
    fun englishTranslatesBuiltInIncomeAndExpenseCategories() {
        assertEquals("Food", localizeMizanText("طعام", "en"))
        assertEquals("Uncategorized", localizeMizanText("غير مصنف", "en"))
        assertEquals("Salary", localizeMizanText("راتب", "en"))
        assertEquals("Uncategorized", localizeMizanText("غير مصنف", "en"))
        assertEquals("Transportation", localizeMizanText("مواصلات", "en"))
        assertEquals("Freelance", localizeMizanText("عمل حر", "en"))
    }

    @Test
    fun englishTranslatesDynamicValuesAndPreservesCustomText() {
        assertEquals("Year: 2026", localizeMizanText("السنة: 2026", "en"))
        assertEquals("Net movement for Month", localizeMizanText("صافي الحركة خلال Month", "en"))
        assertEquals("My custom category", localizeMizanText("My custom category", "en"))
    }
}
