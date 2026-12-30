package com.cinematixapp.app.ui.support

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.PreferencesManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.cinematixapp.app.R

sealed class SubmissionState {
    object Idle : SubmissionState()
    object Loading : SubmissionState()
    object Success : SubmissionState()
    object ProfileRequired : SubmissionState()
    data class Error(val messageRes: Int, val messageArg: String? = null) : SubmissionState()
}

class RequestContentViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: com.cinematixapp.app.data.ContentDataSource =
        com.cinematixapp.app.data.DataSource.get()
    private val auth = FirebaseAuth.getInstance()
    private val prefs = PreferencesManager.getInstance(application)

    private val _submissionState = MutableStateFlow<SubmissionState>(SubmissionState.Idle)
    val submissionState: StateFlow<SubmissionState> = _submissionState.asStateFlow()

    fun checkProfileAndSubmit(contentName: String, contentType: String, notes: String) {
        if (contentName.isBlank()) {
            _submissionState.value = SubmissionState.Error(R.string.request_err_name)
            return
        }

        viewModelScope.launch {
            val localName = prefs.userNameFlow.first()
            if (localName.isNullOrBlank()) {
                _submissionState.value = SubmissionState.ProfileRequired
            } else {
                submitRequest(contentName, contentType, notes)
            }
        }
    }

    fun submitRequest(contentName: String, contentType: String, notes: String) {
        viewModelScope.launch {
            _submissionState.value = SubmissionState.Loading
            
            // Check for Profile (Local Name)
            val localName = prefs.userNameFlow.first()

            try {
                val uid = com.cinematixapp.app.data.AccountSession.cachedUid()
                val result = repository.submitContentRequest(
                    com.cinematixapp.app.data.ContentRequest(
                        title = contentName,
                        type = contentType,
                        notes = notes,
                        userName = localName ?: "مستخدم",
                        userId = uid,
                        userEmail = com.cinematixapp.app.data.AccountSession.cachedEmail()
                    )
                )
                _submissionState.value = if (result.isSuccess) {
                    SubmissionState.Success
                } else {
                    SubmissionState.Error(
                        if (result.exceptionOrNull()?.localizedMessage.isNullOrBlank())
                            R.string.request_err_generic_plain else R.string.request_err_generic,
                        result.exceptionOrNull()?.localizedMessage
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _submissionState.value = SubmissionState.Error(
                    if (e.localizedMessage.isNullOrBlank())
                        R.string.request_err_generic_plain else R.string.request_err_generic,
                    e.localizedMessage
                )
            }
        }
    }

    fun resetState() {
        _submissionState.value = SubmissionState.Idle
    }
}
