package com.poseit.app.ui.onboarding

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    Button(onDone) { Text("Start") }
}
