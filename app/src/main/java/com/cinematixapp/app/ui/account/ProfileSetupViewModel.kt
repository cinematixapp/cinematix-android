package com.cinematixapp.app.ui.account

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.PreferencesManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileSetupViewModel : ViewModel() {

    private val _currentStep = MutableStateFlow(1)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    // Step 1 State
    val nameInput = MutableStateFlow("")
    val selectedAvatarUrl = MutableStateFlow("https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-11/original/Male-11.png?height=550&width=550&croppingPoint=&version=1&type=avif")

    // Step 2 State
    val selectedGender = MutableStateFlow<String?>(null)
    val selectedAgeRange = MutableStateFlow<String?>(null)
    val hasChildren = MutableStateFlow<Boolean?>(null)

    // Step 3 State
    private val _selectedCategories = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategories: StateFlow<Set<String>> = _selectedCategories.asStateFlow()

    fun nextStep() {
        if (_currentStep.value < 3) {
            _currentStep.value += 1
        }
    }

    fun previousStep() {
        if (_currentStep.value > 1) {
            _currentStep.value -= 1
        }
    }

    fun toggleCategory(category: String) {
        val current = _selectedCategories.value
        if (current.contains(category)) {
            _selectedCategories.value = current - category
        } else if (current.size < 5) {
            _selectedCategories.value = current + category
        }
    }

    fun finishSetup(context: Context, onComplete: () -> Unit) {
        viewModelScope.launch {
            val prefs = PreferencesManager.getInstance(context)
            
            // Smart String Splitting for name
            val fullName = nameInput.value.trim()
            val parts = fullName.split(" ", limit = 2)
            val firstName = parts.getOrNull(0) ?: ""
            val lastName = parts.getOrNull(1) ?: ""
            
            prefs.saveUserName(firstName)
            prefs.saveUserLastName(lastName)
            prefs.saveUserAvatar(selectedAvatarUrl.value)
            
            // Generate unique User ID for guest profiles
            val ageSegment = selectedAgeRange.value ?: "unknown"
            val randomPart = java.util.UUID.randomUUID().toString().take(8)
            val generatedId = "${firstName.ifEmpty { "Guest" }}_${ageSegment}_$randomPart"
            prefs.saveUserId(generatedId)
            
            selectedGender.value?.let { prefs.saveUserGender(it) }
            
            // Note: Birth year is explicitly excluded from transfer to keep it empty for manual entry
            // hasChildren.value?.let { ... }
            
            onComplete()
        }
    }
}
