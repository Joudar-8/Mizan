package com.mizan.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dashboardLaunchesAndMainTabsOpen() {
        composeRule.onNodeWithText("ملخصك المالي").assertIsDisplayed()
        composeRule.onNodeWithText("العمليات").performClick()
        composeRule.onNodeWithText("سجل العمليات").assertIsDisplayed()
        composeRule.onNodeWithText("الميزانية").performClick()
        composeRule.onNodeWithText("الميزانية الشهرية").assertIsDisplayed()
        composeRule.onAllNodesWithText("التقارير")[1].performClick()
        composeRule.onNodeWithText("الدخل الشهري").assertIsDisplayed()
        composeRule.onAllNodesWithText("الإعدادات")[1].performClick()
        composeRule.onNodeWithText("العملة الرئيسية").assertIsDisplayed()
    }
}
