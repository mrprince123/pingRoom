package com.example.pingroom.call.ui

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.pingroom.R
import com.example.pingroom.call.data.CallPreferencesStore
import com.example.pingroom.call.data.CallRepositoryImpl
import com.example.pingroom.call.service.ActiveCallBridge
import com.example.pingroom.call.service.CallActionReceiver
import com.example.pingroom.chat.data.ChatRepositoryImpl
import com.example.pingroom.contacts.data.ContactsRepositoryImpl
import com.example.pingroom.data.model.CallType
import com.example.pingroom.settings.data.AppPreferencesStore
import com.example.pingroom.ui.theme.PingRoomTheme
import com.google.firebase.auth.FirebaseAuth

class CallActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_TARGET_UID = "extra_target_uid"
        const val EXTRA_PARTNER_NAME = "extra_partner_name"
        const val EXTRA_PARTNER_PHOTO = "extra_partner_photo"
        const val EXTRA_CALL_TYPE = "extra_call_type"
        const val EXTRA_IS_CALLER = "extra_is_caller"
        const val EXTRA_USER_NAME = "extra_user_name"
        const val EXTRA_USER_PHOTO = "extra_user_photo"

        fun createIntent(
            context: Context,
            callId: String,
            targetUid: String,
            partnerName: String,
            callType: String,
            isCaller: Boolean,
            partnerPhoto: String = "",
            currentUserName: String = "",
            currentUserPhoto: String = ""
        ): Intent {
            return Intent(context, CallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_TARGET_UID, targetUid)
                putExtra(EXTRA_PARTNER_NAME, partnerName)
                putExtra(EXTRA_PARTNER_PHOTO, partnerPhoto)
                putExtra(EXTRA_CALL_TYPE, callType)
                putExtra(EXTRA_IS_CALLER, isCaller)
                putExtra(EXTRA_USER_NAME, currentUserName)
                putExtra(EXTRA_USER_PHOTO, currentUserPhoto)
            }
        }
    }

    private var inPipMode by mutableStateOf(false)
    private var currentCallIntent by mutableStateOf<Intent?>(null)
    private val callRepository = CallRepositoryImpl()
    private val chatRepository = ChatRepositoryImpl()
    private val contactsRepository = ContactsRepositoryImpl()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val security = AppPreferencesStore.get(this).security.value
        if (security.blockScreenshots) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }

        val initialCallId = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
        if (initialCallId.isBlank()) {
            finish()
            return
        }
        currentCallIntent = intent
        updatePipParams()

        setContent {
            val activeIntent = currentCallIntent ?: intent
            val callId = activeIntent.getStringExtra(EXTRA_CALL_ID).orEmpty()
            val targetUid = activeIntent.getStringExtra(EXTRA_TARGET_UID).orEmpty()
            val partnerName = activeIntent.getStringExtra(EXTRA_PARTNER_NAME) ?: "PingRoom Contact"
            val partnerPhoto = activeIntent.getStringExtra(EXTRA_PARTNER_PHOTO).orEmpty()
            val callTypeStr = activeIntent.getStringExtra(EXTRA_CALL_TYPE) ?: "VIDEO"
            val isCaller = activeIntent.getBooleanExtra(EXTRA_IS_CALLER, true)
            val currentUserId = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
            val currentUserName = activeIntent.getStringExtra(EXTRA_USER_NAME).orEmpty()
                .ifBlank { runCatching { FirebaseAuth.getInstance().currentUser?.displayName.orEmpty() }.getOrDefault("User") }
            val currentUserPhoto = activeIntent.getStringExtra(EXTRA_USER_PHOTO).orEmpty()
            val callType = if (callTypeStr.equals("AUDIO", ignoreCase = true)) CallType.AUDIO else CallType.VIDEO

            PingRoomTheme {
                androidx.compose.runtime.key(callId) {
                    CallScreen(
                        callId = callId,
                        targetUid = targetUid,
                        partnerName = partnerName,
                        callType = callType,
                        isCaller = isCaller,
                        currentUserId = currentUserId,
                        currentUserName = currentUserName,
                        callerPhotoUrl = currentUserPhoto,
                        receiverPhotoUrl = partnerPhoto,
                        callRepository = callRepository,
                        chatRepository = chatRepository,
                        contactsRepository = contactsRepository,
                        inPipMode = inPipMode,
                        onMinimizeCall = { enterPipSafely() },
                        onCallEnded = {
                            ActiveCallBridge.clear()
                            finishAndRemoveTask()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!intent.getStringExtra(EXTRA_CALL_ID).isNullOrBlank()) {
            currentCallIntent = intent
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val autoPip = CallPreferencesStore.get(this).state.value.autoPipOnLeave
        if (autoPip && ActiveCallBridge.summary.value.isActive) {
            enterPipSafely()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    private fun enterPipSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(buildPipParams())
            }.onFailure {
                moveTaskToBack(true)
            }
        } else {
            moveTaskToBack(true)
        }
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                setPictureInPictureParams(buildPipParams())
            }
        }
    }

    private fun buildPipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(9, 16))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(CallPreferencesStore.get(this).state.value.autoPipOnLeave)
            builder.setSeamlessResizeEnabled(true)
        }
        val muteIntent = PendingIntent.getBroadcast(
            this,
            301,
            Intent(this, CallActionReceiver::class.java).apply { action = CallActionReceiver.ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hangupIntent = PendingIntent.getBroadcast(
            this,
            302,
            Intent(this, CallActionReceiver::class.java).apply { action = CallActionReceiver.ACTION_HANGUP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val actions = listOf(
            RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_ping_bolt),
                "Mute",
                "Toggle microphone mute",
                muteIntent
            ),
            RemoteAction(
                Icon.createWithResource(this, R.drawable.ic_check),
                "Hang Up",
                "End call",
                hangupIntent
            )
        )
        builder.setActions(actions)
        return builder.build()
    }
}
