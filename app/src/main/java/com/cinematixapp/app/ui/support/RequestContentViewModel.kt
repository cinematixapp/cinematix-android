package com.cinematixapp.app.ui.support

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.PreferencesManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class SubmissionState {
    object Idle : SubmissionState()
    object Loading : SubmissionState()
    object Success : SubmissionState()
    object ProfileRequired : SubmissionState()
    data class Error(val message: String) : SubmissionState()
}

class RequestContentViewModel(application: Application) : AndroidViewModel(application) {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val prefs = PreferencesManager.getInstance(application)

    private val _submissionState = MutableStateFlow<SubmissionState>(SubmissionState.Idle)
    val submissionState: StateFlow<SubmissionState> = _submissionState.asStateFlow()

    fun checkProfileAndSubmit(contentName: String, contentType: String, notes: String) {
        if (contentName.isBlank()) {
            _submissionState.value = SubmissionState.Error("يرجى إدخال اسم المحتوى")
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
                val user = auth.currentUser
                val requestData = hashMapOf(
                    "title" to contentName,
                    "movieName" to contentName,
                    "type" to contentType,
                    "notes" to notes,
                    "userName" to (localName ?: "مستخدم"),
                    "profileName" to (localName ?: "مستخدم"),
                    "userId" to user?.uid,
                    "userEmail" to user?.email,
                    "platform" to "android",
                    "source" to "android",
                    "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "status" to "pending",
                )

                firestore.collection("requests")
                    .add(requestData)
                    .await()

                _submissionState.value = SubmissionState.Success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _submissionState.value = SubmissionState.Error("حدث خطأ: ${e.localizedMessage}")
            }
        }
    }

    fun resetState() {
        _submissionState.value = SubmissionState.Idle
    }
}
