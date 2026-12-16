package com.ranna.callingassistant.domain.usecase

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.domain.model.QueueContact
import com.ranna.callingassistant.service.CallSessionManager
import com.ranna.callingassistant.service.RannaCallService
import com.ranna.callingassistant.util.PhoneNumbers
import com.ranna.callingassistant.util.QueueOrder

class StartCallingSessionUseCase(private val context: Context) {
    operator fun invoke(selectedContacts: List<Contact>) {
        // Queue: Short Ringing contacts first, then Full Ringing contacts, each in saved order.
        val queue = QueueOrder.buildQueue(selectedContacts).map {
            QueueContact(id = it.id, name = it.name, phoneNumber = it.phoneNumber, mode = it.mode)
        }
        RannaCallService.start(context, queue)
    }
}

class PauseCallingSessionUseCase(private val context: Context) {
    operator fun invoke() = RannaCallService.pause(context)
}

class ResumeCallingSessionUseCase(private val context: Context) {
    operator fun invoke() = RannaCallService.resume(context)
}

class StopCallingSessionUseCase(private val context: Context) {
    operator fun invoke() = RannaCallService.stop(context)
}

/**
 * Places a call from Ranna's keypad. Requires the default phone app role, as
 * required by TelecomManager.placeCall for direct dialing. The Automatic
 * Speakerphone setting is forwarded through Telecom's official call extra and
 * CallSessionManager applies it to the real call audio route once the call exists.
 */
class PlaceManualCallUseCase(
    private val context: Context,
    private val callSessionManager: CallSessionManager,
) {
    operator fun invoke(rawNumber: String, autoSpeakerphone: Boolean): Result<Unit> {
        val number = PhoneNumbers.cleanForDial(rawNumber)
            ?: return Result.failure(IllegalArgumentException("Invalid number"))
        val telecom = context.getSystemService(TelecomManager::class.java)
            ?: return Result.failure(IllegalStateException("Telecom unavailable"))
        if (telecom.defaultDialerPackage != context.packageName) {
            return Result.failure(IllegalStateException("Not default dialer"))
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return Result.failure(IllegalStateException("Missing CALL_PHONE"))
        }
        return try {
            callSessionManager.prepareOutgoingCall(autoSpeakerphone)
            val extras = Bundle().apply {
                putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, autoSpeakerphone)
            }
            telecom.placeCall(Uri.fromParts("tel", number, null), extras)
            Result.success(Unit)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
