package com.cinematixapp.app.ui.settings_and_info

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ContactUiState {
    object Idle : ContactUiState()
    object Loading : ContactUiState()
    object Success : ContactUiState()
    data class Error(val message: String) : ContactUiState()
}

class ContactUsViewModel : ViewModel() {

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message.asStateFlow()

    private val _uiState = MutableStateFlow<ContactUiState>(ContactUiState.Idle)
    val uiState: StateFlow<ContactUiState> = _uiState.asStateFlow()

    fun onNameChange(newName: String) {
        _name.value = newName
    }

    fun onEmailChange(newEmail: String) {
        _email.value = newEmail
    }

    fun onMessageChange(newMessage: String) {
        _message.value = newMessage
    }

    fun sendMessage() {
        val currentName = _name.value
        val currentEmail = _email.value
        val currentMessage = _message.value

        if (currentName.isBlank() || currentEmail.isBlank() || currentMessage.isBlank()) {
            _uiState.value = ContactUiState.Error("يرجى ملء جميع الحقول المطلوبة")
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(currentEmail).matches()) {
            _uiState.value = ContactUiState.Error("يرجى إدخال بريد إلكتروني صحيح")
            return
        }

        viewModelScope.launch {
            _uiState.value = ContactUiState.Loading
            try {
                // محاكاة عملية الإرسال
                delay(2000)
                _uiState.value = ContactUiState.Success
                // إعادة ضبط الحقول بعد النجاح
                _name.value = ""
                _email.value = ""
                _message.value = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ContactUiState.Error("حدث خطأ أثناء الإرسال، حاول مرة أخرى")
            }
        }
    }

    fun resetState() {
        _uiState.value = ContactUiState.Idle
    }
}
