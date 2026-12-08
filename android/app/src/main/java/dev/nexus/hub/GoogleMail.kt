package dev.nexus.hub

import android.accounts.Account
import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val readScope = "https://www.googleapis.com/auth/gmail.readonly"

// Identity and counts live only in this activity. This identity does not authorize relay access.
class MailSession {
    var email by mutableStateOf<String?>(null)
    var summary by mutableStateOf<String?>(null)
    var status by mutableStateOf("")
    var recent by mutableStateOf<List<MailMemory.Row>>(emptyList())
    var folder by mutableStateOf("Primary")
    fun clear() { email=null; disconnect(); status="" }
    fun disconnect() { summary=null; recent=emptyList() }
}
private fun fetchCounts(token: String): String {
    val url = URL("https://gmail.googleapis.com/gmail/v1/users/me/labels/INBOX?fields=messagesTotal,messagesUnread")
    val connection = url.openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects=false
        connection.connectTimeout=6000; connection.readTimeout=6000
        connection.setRequestProperty("Authorization","Bearer $token")
        check(connection.responseCode==200)
        val counts = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        return "${counts.optInt("messagesUnread")} unread · ${counts.optInt("messagesTotal")} messages"
    } finally { connection.disconnect() }
}
private fun getJson(token: String, address: String): JSONObject {
    val connection = URL(address).openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects=false
        connection.connectTimeout=6000; connection.readTimeout=6000
        connection.setRequestProperty("Authorization","Bearer $token")
        check(connection.responseCode==200)
        return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally { connection.disconnect() }
}
/** Sender, subject and labels of matching messages. Bodies are not requested. */
private fun readMail(token: String, query: String): List<Mail> {
    val base = "https://gmail.googleapis.com/gmail/v1/users/me/messages"
    val list = getJson(token,"$base?$query&fields=messages/id").optJSONArray("messages") ?: return emptyList()
    return (0 until list.length()).map { index ->
        val id = list.getJSONObject(index).getString("id")
        require(id.all(Char::isLetterOrDigit))
        MailMemory.parse(getJson(token,"$base/$id?format=metadata&metadataHeaders=From&metadataHeaders=Subject&fields=labelIds,internalDate,payload/headers"))
    }
}
/** Adds up to 200 messages from the last 90 days to the learned priority list. */
private fun scanMail(context: Context, token: String): Int {
    val mails = readMail(token,"maxResults=200&q=newer_than:90d")
    Store.get(context).replaceSource(MailMemory.SOURCE,MailMemory.facts(mails,Rules.load(context),System.currentTimeMillis()))
    return mails.size
}
@Composable fun GoogleControls(activity: Activity, session: MailSession) {
    if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) {
        Text("Google is disconnected. Configure a client ID to enable sign-in.")
        return
    }
    val scope=rememberCoroutineScope()
    val credentials=remember { CredentialManager.create(activity) }
    val authorization=remember { Identity.getAuthorizationClient(activity) }
    var busy by remember { mutableStateOf(false) }
    fun consume(result: AuthorizationResult) {
        val token=result.accessToken
        if(token==null || readScope !in result.grantedScopes) {
            session.status="Gmail read access was not granted.";busy=false;return
        }
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { fetchCounts(token) } }
                .onSuccess { session.summary=it;session.status="Read-only Gmail connected." }
                .onFailure { session.status="Could not read Gmail counts. Reconnect to retry." }
            if(session.summary!=null) {
                runCatching { withContext(Dispatchers.IO) { MailMemory.rows(readMail(token,"maxResults=40&labelIds=INBOX"),Rules.load(activity.applicationContext)) } }
                    .onSuccess { session.recent=it }
                    .onFailure { session.status="Could not list recent mail. Refresh to retry." }
            }
            if(session.summary!=null && activity.prefs().getBoolean("learn",false)) {
                session.status="Reading recent mail for your priority list…"
                runCatching { withContext(Dispatchers.IO) { scanMail(activity.applicationContext,token) } }
                    .onSuccess { session.status="Added $it recent messages to your priority list." }
                    .onFailure { session.status="Could not scan mail. Refresh to retry." }
            }
            busy=false
        }
    }
    val consent=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { response ->
        if(response.resultCode==Activity.RESULT_OK) runCatching { authorization.getAuthorizationResultFromIntent(response.data) }
            .onSuccess(::consume).onFailure { busy=false;session.status="Gmail authorization failed." }
        else { busy=false;session.status="Gmail consent was declined." }
    }
    val email=session.email
    if(email==null) {
        Button(enabled=!busy,onClick={
            busy=true
            scope.launch {
                runCatching {
                    val option=GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
                    val request=GetCredentialRequest.Builder().addCredentialOption(option).build()
                    val returned=credentials.getCredential(activity,request).credential
                    require(returned is CustomCredential && returned.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                    GoogleIdTokenCredential.createFrom(returned.data).id
                }.onSuccess { session.email=it;session.status="Signed in." }
                    .onFailure { session.status="Sign-in unavailable or canceled." }
                busy=false
            }
        }) { Text("Sign in with Google") }
    } else {
        Text(email)
        Button(enabled=!busy,onClick={
            busy=true
            val request=AuthorizationRequest.builder().setAccount(Account(email,"com.google"))
                .setRequestedScopes(listOf(Scope(readScope))).build()
            authorization.authorize(request).addOnSuccessListener { result ->
                val intent=result.pendingIntent
                if(result.hasResolution() && intent!=null) consent.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                else consume(result)
            }.addOnFailureListener { busy=false; session.status="Gmail authorization unavailable." }
        }) { Text(if(session.summary==null) "Connect read-only Gmail" else "Refresh Gmail counts") }
        Button(enabled=!busy,onClick={
            busy=true
            if(session.summary!=null) {
                authorization.revokeAccess(com.google.android.gms.auth.api.identity.RevokeAccessRequest.builder().setAccount(Account(email,"com.google")).setScopes(listOf(Scope(readScope))).build()).addOnSuccessListener { session.disconnect();session.status="Gmail disconnected.";busy=false }
                    .addOnFailureListener { session.status="Could not revoke access. Retry or use Google account settings.";busy=false }
            } else scope.launch {
                runCatching { credentials.clearCredentialState(ClearCredentialStateRequest()) }
                session.clear();busy=false
            }
        }) { Text(if(session.summary!=null) "Revoke Gmail access" else "Sign out") }
    }
    if(session.status.isNotEmpty()) Text(session.status)
}
