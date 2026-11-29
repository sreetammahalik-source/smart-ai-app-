package com.example.data

import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException

fun handleFirestoreError(e: Exception): String {
    return when (e) {
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied. Please make sure you are signed in to your own account."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud Firestore is temporarily unavailable. Please check your internet connection."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "That conversation could not be found in your cloud history."
            FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                "Cloud sync precondition failed. Please refresh and try again."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session has expired. Please sign in again to continue."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Cloud request timed out. Please try again."
            else -> e.localizedMessage ?: "A cloud database error occurred. Please try again."
        }
        is FirebaseNetworkException ->
            "Network error while contacting Firebase. Check your connection and try again."
        is FirebaseException ->
            e.localizedMessage ?: "Firebase error occurred. Please try again."
        else ->
            e.localizedMessage ?: "Something went wrong. Please try again."
    }
}
