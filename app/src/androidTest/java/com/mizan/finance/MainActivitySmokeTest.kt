package com.mizan.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dashboardLaunchesAndMainTabsOpen() {
        composeRule.onNodeWithText("مرحباً بك في").assertIsDisplayed()
        composeRule.onNodeWithText("العمليات").performClick()
        composeRule.onNodeWithText("راجع دخلك ومصروفاتك وابحث وعدّل سجلاتك.").assertIsDisplayed()
        composeRule.onNodeWithText("الميزانية").performClick()
        composeRule.onNodeWithText("الميزانية المحددة").assertIsDisplayed()
        composeRule.onNodeWithText("التقارير").performClick()
        composeRule.onNodeWithText("التقارير والتحليل").assertIsDisplayed()
        composeRule.onNodeWithText("الرصيد الكلي لكل السنوات").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("البنوك").performClick()
        composeRule.onNodeWithText("إضافة Token").assertIsDisplayed()
        composeRule.onNodeWithText("جلب عمليات آخر 90 يوماً").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("الإعدادات").performClick()
        composeRule.onNodeWithText("العملة الرئيسية").assertIsDisplayed()
        composeRule.onNodeWithText("English").performClick()
        composeRule.onNodeWithText("Primary currency").assertIsDisplayed()
        composeRule.onNodeWithText("App language").assertIsDisplayed()
        composeRule.onNodeWithText("Banks").performClick()
        composeRule.onNodeWithText("Add token").assertIsDisplayed()
        composeRule.onNodeWithText("Fetch transactions from the last 90 days").performScrollTo().assertIsDisplayed()
    }
}
