package com.example.estrella

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class ConverterNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun cancelSettingsReturnsToConverter() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Home currency").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription("Swap currencies").assertIsDisplayed()
    }
}
