package com.bubblebreaker.monarch.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import com.humanware.keysoftsdk.selfbrailling.aidl.ISelfBrailling
import java.util.concurrent.Executors

class SelfBraillingClient(
    private val context: Context,
    private val onConnected: () -> Unit = {}
) {
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var service: ISelfBrailling? = null

    @Volatile
    private var bound: Boolean = false

    @Volatile
    private var pendingDotsJson: String? = null

    val isConnected: Boolean
        get() = service != null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val aidl = ISelfBrailling.Stub.asInterface(binder)
            service = aidl
            executor.execute {
                pendingDotsJson?.let { json ->
                    pendingDotsJson = null
                    sendDotsInternal(json)
                }
            }
            onConnected()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    fun bind(): Boolean {
        if (bound) return true
        val intent = Intent().apply {
            setClassName(KEYSOFT_PACKAGE, SELF_BRAILLING_SERVICE)
        }
        return try {
            bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            bound
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException binding SelfBraillingService", e)
            bound = false
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed binding SelfBraillingService", e)
            bound = false
            false
        }
    }

    fun unbind() {
        if (!bound) return
        try {
            context.unbindService(connection)
        } catch (e: Exception) {
            Log.w(TAG, "unbind() failed", e)
        } finally {
            bound = false
            service = null
        }
    }

    fun displayDots(json: String) {
        if (service == null) {
            pendingDotsJson = json
            return
        }
        executor.execute {
            sendDotsInternal(json)
        }
    }

    fun announceText(text: String): Boolean {
        val aidl = service ?: return false
        executor.execute {
            try {
                aidl.announceText(text)
            } catch (e: Exception) {
                Log.w(TAG, "announceText failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        return true
    }

    fun release() {
        unbind()
        executor.shutdownNow()
    }

    private fun sendDotsInternal(json: String, attempt: Int = 0) {
        val aidl = service ?: return
        try {
            if (aidl.brailleDisplayDotsSizeX <= 0 || aidl.brailleDisplayDotsSizeY <= 0) {
                if (attempt < MAX_READY_RETRIES) {
                    Thread.sleep(READY_RETRY_DELAY_MS)
                    sendDotsInternal(json, attempt + 1)
                }
                return
            }
            aidl.displayDots(json)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (e: Exception) {
            Log.w(TAG, "displayDots failed (attempt $attempt): ${e.javaClass.simpleName}: ${e.message}")
            if (attempt < MAX_READY_RETRIES && service != null) {
                try {
                    Thread.sleep(READY_RETRY_DELAY_MS)
                    sendDotsInternal(json, attempt + 1)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
    }

    companion object {
        private const val TAG = "SelfBraillingClient"
        private const val KEYSOFT_PACKAGE = "com.humanware.keysoft"
        private const val SELF_BRAILLING_SERVICE =
            "com.humanware.keysoft.display.selfbrailling.SelfBraillingService"
        private const val MAX_READY_RETRIES = 10
        private const val READY_RETRY_DELAY_MS = 250L
    }
}
