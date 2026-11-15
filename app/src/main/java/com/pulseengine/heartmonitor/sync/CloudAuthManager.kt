package com.pulseengine.heartmonitor.sync

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.pulseengine.heartmonitor.MainActivity
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object CloudAuthManager {
    const val ACTION_AUTH_COMPLETE = "com.pulseengine.heartmonitor.ACCESS_AUTH_COMPLETE"
    private const val AUTH_REQUEST_CODE = 7101
    private const val CANCEL_REQUEST_CODE = 7102

    fun beginSignIn(activity: Activity, onError: (String) -> Unit) {
        if (!CloudAuthStore.isConfigured()) {
            onError("Set pulseApiBaseUrl and pulseAccessClientId in your local Gradle properties first.")
            return
        }

        val metadataUrl = Uri.parse("${CloudConfig.apiBaseUrl}/.well-known/oauth-authorization-server")
        AuthorizationServiceConfiguration.fetchFromUrl(metadataUrl) { serviceConfig, exception ->
            if (exception != null || serviceConfig == null) {
                onError(exception?.errorDescription ?: "Could not load Cloudflare Access OAuth settings.")
                return@fetchFromUrl
            }

            val (codeVerifier, codeChallenge) = createPkcePair()
            val authRequest = AuthorizationRequest.Builder(
                serviceConfig,
                CloudConfig.accessClientId,
                ResponseTypeValues.CODE,
                Uri.parse(CloudConfig.redirectUri)
            )
                .setCodeVerifier(
                    codeVerifier,
                    codeChallenge,
                    AuthorizationRequest.CODE_CHALLENGE_METHOD_S256
                )
                .setAdditionalParameters(mapOf("resource" to CloudConfig.resource))
                .build()

            val completeIntent = Intent(activity, MainActivity::class.java).setAction(ACTION_AUTH_COMPLETE)
            val cancelIntent = Intent(activity, MainActivity::class.java).setAction(ACTION_AUTH_COMPLETE)
                .putExtra("auth_cancelled", true)
            val completePendingIntent = PendingIntent.getActivity(
                activity,
                AUTH_REQUEST_CODE,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelPendingIntent = PendingIntent.getActivity(
                activity,
                CANCEL_REQUEST_CODE,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            AuthorizationService(activity).performAuthorizationRequest(
                authRequest,
                completePendingIntent,
                cancelPendingIntent
            )
        }
    }

    fun completeAuthorization(context: Context, intent: Intent, onComplete: (Result<Unit>) -> Unit) {
        if (intent.getBooleanExtra("auth_cancelled", false)) {
            onComplete(Result.failure(IllegalStateException("Sign in was cancelled.")))
            return
        }
        val response = AuthorizationResponse.fromIntent(intent)
        val exception = AuthorizationException.fromIntent(intent)
        val existing = CloudAuthStore.load(context)
        val state = existing ?: response?.let { AuthState(it.request.configuration) }
        if (state == null) {
            onComplete(Result.failure(exception ?: IllegalStateException("No authorization response was returned.")))
            return
        }
        state.update(response, exception)
        if (response == null) {
            CloudAuthStore.save(context, state)
            onComplete(Result.failure(exception ?: IllegalStateException("Sign in failed.")))
            return
        }

        val service = AuthorizationService(context)
        val tokenRequest = response.createTokenExchangeRequest(mapOf("resource" to CloudConfig.resource))
        service.performTokenRequest(tokenRequest) { tokenResponse, tokenException ->
            state.update(tokenResponse, tokenException)
            CloudAuthStore.save(context, state)
            service.dispose()
            if (tokenException == null && state.isAuthorized) {
                onComplete(Result.success(Unit))
            } else {
                onComplete(Result.failure(tokenException ?: IllegalStateException("Access did not issue a session.")))
            }
        }
    }

    suspend fun freshAccessToken(context: Context): String? = suspendCancellableCoroutine { continuation ->
        val state = CloudAuthStore.load(context)
        if (state == null || !state.isAuthorized) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        val service = AuthorizationService(context)
        state.performActionWithFreshTokens(service, mapOf("resource" to CloudConfig.resource)) { accessToken, _, exception ->
            CloudAuthStore.save(context, state)
            service.dispose()
            if (continuation.isActive) {
                if (exception != null) continuation.resumeWithException(exception)
                else continuation.resume(accessToken)
            }
        }
        continuation.invokeOnCancellation { service.dispose() }
    }

    private fun createPkcePair(): Pair<String, String> {
        val random = SecureRandom()
        val sha256 = MessageDigest.getInstance("SHA-256")
        val base64Flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        while (true) {
            val randomBytes = ByteArray(32).also(random::nextBytes)
            val verifier = Base64.encodeToString(randomBytes, base64Flags)
            val challenge = Base64.encodeToString(
                sha256.digest(verifier.toByteArray(Charsets.ISO_8859_1)),
                base64Flags
            )
            if (challenge.first().isLetterOrDigit()) return verifier to challenge
        }
    }
}
