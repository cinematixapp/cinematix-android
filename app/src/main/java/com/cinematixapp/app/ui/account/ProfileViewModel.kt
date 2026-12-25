package com.cinematixapp.app.ui.account

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.PlaybackProgress
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

class ProfileViewModel : ViewModel() {

    private val repository: ContentDataSource = DataSource.get()

    private val _myList = MutableStateFlow<List<Content>>(emptyList())
    val myList: StateFlow<List<Content>> = _myList.asStateFlow()

    private val _watchHistory = MutableStateFlow<List<PlaybackProgress>>(emptyList())
    val watchHistory: StateFlow<List<PlaybackProgress>> = _watchHistory.asStateFlow()

    private val _userName = MutableStateFlow<String?>(null)
    val userName: StateFlow<String?> = _userName.asStateFlow()

    private val _userLastName = MutableStateFlow<String?>(null)
    val userLastName: StateFlow<String?> = _userLastName.asStateFlow()

    private val _userAvatar = MutableStateFlow<String?>(null)
    val userAvatar: StateFlow<String?> = _userAvatar.asStateFlow()

    private val _userGender = MutableStateFlow<String?>(null)
    val userGender: StateFlow<String?> = _userGender.asStateFlow()

    private val _userBirthYear = MutableStateFlow<String?>(null)
    val userBirthYear: StateFlow<String?> = _userBirthYear.asStateFlow()

    private val _userBirthMonth = MutableStateFlow<String?>(null)
    val userBirthMonth: StateFlow<String?> = _userBirthMonth.asStateFlow()

    private val _userEmail = MutableStateFlow<String?>(null)
    val userEmail: StateFlow<String?> = _userEmail.asStateFlow()

    private val _isInitialLoading = MutableStateFlow(true)
    val isInitialLoading: StateFlow<Boolean> = _isInitialLoading.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    fun setSelectedTab(index: Int) {
        _selectedTab.value = index
    }

    private var isDataLoaded = false

    fun loadProfileData(context: Context) {
        if (isDataLoaded) return
        isDataLoaded = true

        viewModelScope.launch(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            _myList.value = prefs.getMyList()
            _watchHistory.value = prefs.getWatchHistory()

            _userName.value = prefs.userNameFlow.first()
            _userLastName.value = prefs.userLastNameFlow.first()
            _userAvatar.value = prefs.userAvatarFlow.first()
            _userGender.value = prefs.userGenderFlow.first()
            _userBirthYear.value = prefs.userBirthYearFlow.first()
            _userBirthMonth.value = prefs.userBirthMonthFlow.first()
            _userEmail.value = prefs.userEmailFlow.first()

            _isInitialLoading.value = false

            // Sync Admin Status asynchronously
            val userId = FirebaseAuth.getInstance().currentUser?.uid
            if (userId != null) {
                try {
                    val userDoc = FirebaseFirestore.getInstance().collection("users").document(userId).get().await()
                    val isAdmin = userDoc.getBoolean("isAdmin") ?: false
                    prefs.saveAdminStatus(isAdmin)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("ProfileViewModel", "Error syncing admin status", e)
                }
            }

            // Single set of active flow collectors
            launch { prefs.userNameFlow.collect { _userName.value = it } }
            launch { prefs.userLastNameFlow.collect { _userLastName.value = it } }
            launch { prefs.userAvatarFlow.collect { _userAvatar.value = it } }
            launch { prefs.userGenderFlow.collect { _userGender.value = it } }
            launch { prefs.userBirthYearFlow.collect { _userBirthYear.value = it } }
            launch { prefs.userBirthMonthFlow.collect { _userBirthMonth.value = it } }
            launch { prefs.userEmailFlow.collect { _userEmail.value = it } }
            launch { prefs.watchHistoryFlow.collect { _watchHistory.value = it } }
        }
    }

    fun toggleMyList(context: Context, content: Content) {
        viewModelScope.launch {
            val prefs = PreferencesManager.getInstance(context)
            if (prefs.isInMyList(content.safeId)) {
                prefs.removeFromMyList(content.safeId)
            } else {
                prefs.addToMyList(content)
            }
            _myList.value = prefs.getMyList()
        }
    }

    fun isInMyList(context: Context, contentId: String): Boolean {
        return PreferencesManager.getInstance(context).isInMyList(contentId)
    }

    fun fetchContentById(context: Context, id: String, onResult: (Content?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            val isAdmin = prefs.isAdminFlow.first()
            var content = repository.fetchContentById(id, isAdmin)
            if (content == null) {
                val ep = repository.fetchEpisodeById(id, isAdmin)
                if (ep != null) content = repository.fetchContentById(ep.safeSeriesId, isAdmin)
            }
            withContext(Dispatchers.Main) { onResult(content) }
        }
    }

    fun updateUserName(context: Context, name: String) {
        viewModelScope.launch {
            val prefs = PreferencesManager.getInstance(context)
            prefs.saveUserName(name)
        }
    }

    fun updateUserAvatar(context: Context, url: String) {
        viewModelScope.launch {
            val prefs = PreferencesManager.getInstance(context)
            prefs.saveUserAvatar(url)
        }
    }

    fun saveProfileData(
        context: Context,
        firstName: String,
        lastName: String,
        gender: String,
        year: String,
        month: String,
        email: String,
        avatar: String? = null
    ) {
        viewModelScope.launch {
            val prefs = PreferencesManager.getInstance(context)
            prefs.saveUserName(firstName)
            prefs.saveUserLastName(lastName)
            prefs.saveUserGender(gender)
            prefs.saveUserBirthYear(year)
            prefs.saveUserBirthMonth(month)
            prefs.saveUserEmail(email)
            avatar?.let { prefs.saveUserAvatar(it) }

            // Save to Firestore
            val userId = FirebaseAuth.getInstance().currentUser?.uid
            if (userId != null) {
                val db = FirebaseFirestore.getInstance()
                val userData = hashMapOf(
                    "firstName" to firstName,
                    "lastName" to lastName,
                    "gender" to gender,
                    "birthYear" to year,
                    "birthMonth" to month,
                    "email" to email,
                    "lastUpdated" to com.google.firebase.Timestamp.now()
                )

                db.collection("users").document(userId)
                    .set(userData, com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        android.util.Log.d("ProfileViewModel", "Profile successfully saved to Firestore")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("ProfileViewModel", "Error saving profile to Firestore", e)
                    }
            }
        }
    }
}
