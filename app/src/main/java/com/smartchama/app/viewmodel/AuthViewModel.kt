package com.smartchama.app.viewmodel

import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltViewModel
class AuthViewModel @Inject constructor() : ViewModel() {

    val auth: FirebaseAuth = FirebaseAuth.getInstance()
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
        if (isLoggedIn) {
            loadUserProfile()
        }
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
                if (authenticated) {
                    loadUserProfile()
                } else {
                    name = ""
                    email = ""
                }
            }
        }
    }

    private fun loadUserProfile() {
        val userId = auth.currentUser?.uid ?: return
        firestore.collection("users").document(userId)
            .get()
            .addOnSuccessListener { doc ->
                name = doc.getString("name") ?: auth.currentUser?.displayName ?: ""
                email = doc.getString("email") ?: auth.currentUser?.email ?: ""
            }
            .addOnFailureListener {
                // Fallback to Firebase Auth data
                name = auth.currentUser?.displayName ?: ""
                email = auth.currentUser?.email ?: ""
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
                            loadUserProfile()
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
                                        val user = hashMapOf(
                                            "uid" to userId,
                                            "name" to name.trim(),
                                            "email" to email.trim(),
                                            "chamaIds" to emptyList<String>()
                                        )

                                        firestore.collection("users").document(userId)
                                            .set(user)
                                            .addOnCompleteListener { firestoreTask ->
                                                isLoading = false
                                                if (firestoreTask.isSuccessful) {
                                                    isLoggedIn = true
                                                    loadUserProfile()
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

    // --- Profile Editing Functions ---

    fun updateDisplayName(newName: String, onComplete: (Boolean, String?) -> Unit) {
        val user = auth.currentUser ?: return onComplete(false, "Not logged in")
        val profileUpdates = UserProfileChangeRequest.Builder()
            .setDisplayName(newName)
            .build()
        user.updateProfile(profileUpdates)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Update Firestore users doc
                    val userId = user.uid
                    firestore.collection("users").document(userId)
                        .update("name", newName)
                        .addOnSuccessListener {
                            name = newName
                            onComplete(true, null)
                        }
                        .addOnFailureListener { e ->
                            onComplete(false, e.message)
                        }
                } else {
                    onComplete(false, task.exception?.message)
                }
            }
    }

    fun changePassword(oldPassword: String, newPassword: String, onComplete: (Boolean, String?) -> Unit) {
        val user = auth.currentUser ?: return onComplete(false, "Not logged in")
        val credential = EmailAuthProvider.getCredential(user.email!!, oldPassword)
        user.reauthenticate(credential)
            .addOnCompleteListener { reauthTask ->
                if (reauthTask.isSuccessful) {
                    user.updatePassword(newPassword)
                        .addOnCompleteListener { updateTask ->
                            if (updateTask.isSuccessful) {
                                onComplete(true, null)
                            } else {
                                onComplete(false, updateTask.exception?.message)
                            }
                        }
                } else {
                    onComplete(false, "Old password is incorrect")
                }
            }
    }

    fun changeEmail(newEmail: String, password: String, onComplete: (Boolean, String?) -> Unit) {
        val user = auth.currentUser ?: return onComplete(false, "Not logged in")
        val credential = EmailAuthProvider.getCredential(user.email!!, password)
        user.reauthenticate(credential)
            .addOnCompleteListener { reauthTask ->
                if (reauthTask.isSuccessful) {
                    user.verifyBeforeUpdateEmail(newEmail)
                        .addOnCompleteListener { updateTask ->
                            if (updateTask.isSuccessful) {
                                // Update Firestore as well
                                firestore.collection("users").document(user.uid)
                                    .update("email", newEmail)
                                    .addOnSuccessListener {
                                        email = newEmail
                                        onComplete(true, null)
                                    }
                                    .addOnFailureListener { e ->
                                        onComplete(false, e.message)
                                    }
                            } else {
                                onComplete(false, updateTask.exception?.message)
                            }
                        }
                } else {
                    onComplete(false, "Password is incorrect")
                }
            }
    }

    // --- Chama ID Management (existing) ---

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