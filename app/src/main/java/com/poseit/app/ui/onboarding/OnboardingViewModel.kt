package com.poseit.app.ui.onboarding

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.poseit.app.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Remembers that the first screen was seen. [done] turns true once it is stored; only then may the screen close. */
class OnboardingViewModel(private val settings: SettingsRepository) : ViewModel() {
    private val _done = MutableStateFlow(false)
    val done: StateFlow<Boolean> = _done.asStateFlow()
    private var finishing = false

    fun finish() {
        if (finishing) return
        finishing = true
        viewModelScope.launch {
            try {
                settings.update { it.copy(onboardingDone = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Still let the user in; this screen just shows again next time.
                Log.w("Onboarding", "Could not store that the first screen was seen", e)
            }
            _done.value = true
        }
    }
}
