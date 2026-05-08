package com.smartchama.app.viewmodel

import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AuthViewModel : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    var name by mutableStateOf("")
        private set
    var email by mutableStateOf("")
        private set
    var password by mutableStateOf("")
        private set
    var confirmPassword by mutableStateOf("")
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var isLoggedIn by mutableStateOf(false)
        private set

    var nameError by mutableStateOf<String?>(null)
        private set
    var emailError by mutableStateOf<String?>(null)
        private set
    var passwordError by mutableStateOf<String?>(null)
        private set
    var confirmPasswordError by mutableStateOf<String?>(null)
        private set

    init {
        isLoggedIn = auth.currentUser != null
        observeAuthState()
    }

    private fun observeAuthState() {
        viewModelScope.launch {
            callbackFlow {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    trySend(auth.currentUser != null)
                }
                auth.addAuthStateListener(listener)
                awaitClose { auth.removeAuthStateListener(listener) }
            }.collectLatest { authenticated ->
                isLoggedIn = authenticated
            }
        }
    }

    fun onEmailChange(value: String) {
        email = value
        emailError = null
    }

    fun onPasswordChange(value: String) {
        password = value
        passwordError = null
    }

    fun onNameChange(value: String) {
        name = value
        nameError = null
    }

    fun onConfirmPasswordChange(value: String) {
        confirmPassword = value
        confirmPasswordError = null
    }

    fun clearErrors() {
        errorMessage = null
        nameError = null
        emailError = null
        passwordError = null
        confirmPasswordError = null
    }

    fun validateName(): Boolean {
        return when {
            name.isBlank() -> {
                nameError = "Name is required"
                false
            }
            else -> true
        }
    }

    fun validateEmail(): Boolean {
        return when {
            email.isBlank() -> {
                emailError = "Email is required"
                false
            }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                emailError = "Enter a valid email address"
                false
            }
            else -> true
        }
    }

    fun validatePassword(): Boolean {
        return when {
            password.isBlank() -> {
                passwordError = "Password is required"
                false
            }
            password.length < 6 -> {
                passwordError = "Password must be at least 6 characters"
                false
            }
            else -> true
        }
    }

    fun validateConfirmPassword(): Boolean {
        return when {
            confirmPassword.isBlank() -> {
                confirmPasswordError = "Please confirm your password"
                false
            }
            confirmPassword != password -> {
                confirmPasswordError = "Passwords do not match"
                false
            }
            else -> true
        }
    }

    fun login(onSuccess: () -> Unit) {
        clearErrors()

        if (!validateEmail() || !validatePassword()) return

        isLoading = true
        viewModelScope.launch {
            try {
                auth.signInWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener { task ->
                        isLoading = false
                        if (task.isSuccessful) {
                            isLoggedIn = true
                            onSuccess()
                        } else {
                            errorMessage = getAuthErrorMessage(task.exception)
                        }
                    }
            } catch (e: Exception) {
                isLoading = false
                errorMessage = e.message ?: "Login failed"
            }
        }
    }

    fun signup(onSuccess: () -> Unit) {
        clearErrors()

        if (!validateName() || !validateEmail() || !validatePassword() || !validateConfirmPassword()) return

        isLoading = true
        viewModelScope.launch {
            try {
                auth.createUserWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val firebaseUser = auth.currentUser
                            val userId = firebaseUser?.uid ?: ""

                            val profileUpdates = UserProfileChangeRequest.Builder()
                                .setDisplayName(name.trim())
                                .build()

                            firebaseUser?.updateProfile(profileUpdates)
                                ?.addOnCompleteListener { profileTask ->
                                    if (profileTask.isSuccessful) {
                                        // Include an empty chamaIds array in the user document
                                        val user = hashMapOf(
                                            "uid" to userId,
                                            "name" to name.trim(),
                                            "email" to email.trim(),
                                            "chamaIds" to emptyList<String>() // NEW: initialize chamaIds
                                        )

                                        firestore.collection("users").document(userId)
                                            .set(user)
                                            .addOnCompleteListener { firestoreTask ->
                                                isLoading = false
                                                if (firestoreTask.isSuccessful) {
                                                    isLoggedIn = true
                                                    onSuccess()
                                                } else {
                                                    errorMessage = firestoreTask.exception?.message ?: "Failed to save user data"
                                                }
                                            }
                                    } else {
                                        isLoading = false
                                        errorMessage = profileTask.exception?.message ?: "Failed to update profile"
                                    }
                                }
                        } else {
                            isLoading = false
                            errorMessage = getAuthErrorMessage(task.exception)
                        }
                    }
            } catch (e: Exception) {
                isLoading = false
                errorMessage = e.message ?: "Signup failed"
            }
        }
    }

    // --- NEW: Manage User's Chama IDs ---

    /**
     * Adds a chama ID to the current user's `chamaIds` array.
     * Should be called after a user creates or joins a chama.
     */
    fun addChamaToUser(chamaId: String, onComplete: ((Boolean, String?) -> Unit)? = null) {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            onComplete?.invoke(false, "User not logged in")
            return
        }

        firestore.collection("users").document(userId)
            .update("chamaIds", FieldValue.arrayUnion(chamaId))
            .addOnSuccessListener {
                onComplete?.invoke(true, null)
            }
            .addOnFailureListener { e ->
                onComplete?.invoke(false, e.message)
            }
    }

    /**
     * Removes a chama ID from the current user's `chamaIds` array.
     * Should be called if a user is removed from a chama or leaves voluntarily.
     */
    fun removeChamaFromUser(chamaId: String, onComplete: ((Boolean, String?) -> Unit)? = null) {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            onComplete?.invoke(false, "User not logged in")
            return
        }

        firestore.collection("users").document(userId)
            .update("chamaIds", FieldValue.arrayRemove(chamaId))
            .addOnSuccessListener {
                onComplete?.invoke(true, null)
            }
            .addOnFailureListener { e ->
                onComplete?.invoke(false, e.message)
            }
    }

    /**
     * Retrieves the list of chama IDs for the current user.
     * Useful for debugging or one‑time fetch.
     */
    fun getUserChamaIds(onResult: (List<String>) -> Unit) {
        val userId = auth.currentUser?.uid ?: run {
            onResult(emptyList())
            return
        }

        firestore.collection("users").document(userId)
            .get()
            .addOnSuccessListener { doc ->
                val chamaIds = doc.get("chamaIds") as? List<String> ?: emptyList()
                onResult(chamaIds)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    fun logout() {
        auth.signOut()
        isLoggedIn = false
        name = ""
        email = ""
        password = ""
        confirmPassword = ""
        clearErrors()
    }

    private fun getAuthErrorMessage(exception: Exception?): String {
        return when (exception) {
            is FirebaseAuthInvalidUserException -> "No account found with this email"
            is FirebaseAuthInvalidCredentialsException -> "Invalid email or password"
            is FirebaseAuthWeakPasswordException -> "Password is too weak"
            is FirebaseAuthUserCollisionException -> "An account with this email already exists"
            null -> "An unknown error occurred"
            else -> exception.message ?: "Authentication failed"
        }
    }
}