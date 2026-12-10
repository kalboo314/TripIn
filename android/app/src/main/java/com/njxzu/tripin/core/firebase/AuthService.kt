package com.njxzu.tripin.core.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.njxzu.tripin.core.AuthErrors
import com.njxzu.tripin.model.AppUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object AuthService {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()

    /** Creates the account, sets the Auth profile name, and stores the user in Firestore. */
    suspend fun signUp(email: String, password: String, displayName: String): AppUser {
        try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = result.user!!
            firebaseUser.updateProfile(userProfileChangeRequest { this.displayName = displayName }).await()

            val user = AppUser(id = firebaseUser.uid, email = email, displayName = displayName)
            FirebaseFirestore.getInstance().collection("users").document(user.id).set(
                mapOf(
                    "email" to email,
                    "displayName" to displayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            return user
        } catch (e: Exception) {
            throw AuthErrors.signUpFailed
        }
    }

    suspend fun signIn(email: String, password: String): AppUser {
        try {
            val u = auth.signInWithEmailAndPassword(email, password).await().user!!
            return AppUser(id = u.uid, email = u.email ?: email, displayName = u.displayName.orEmpty())
        } catch (e: Exception) {
            throw AuthErrors.signInFailed
        }
    }

    fun signOut() = auth.signOut()

    /** Persists auth state across launches. */
    fun authState(): Flow<AppUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { fa -> trySend(fa.currentUser?.toAppUser()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun FirebaseUser.toAppUser() =
        AppUser(id = uid, email = email.orEmpty(), displayName = displayName.orEmpty())
}
