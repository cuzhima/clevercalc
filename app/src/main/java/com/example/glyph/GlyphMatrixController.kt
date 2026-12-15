package com.example.glyph

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphException
import com.nothing.ketchum.GlyphMatrixFrame
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.GlyphMatrixObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface GlyphHardwareState {
    data object Disconnected : GlyphHardwareState
    data object Connecting : GlyphHardwareState
    data class Connected(val matrixSize: Int) : GlyphHardwareState
    data object SdkMissing : GlyphHardwareState
    data object UnsupportedDevice : GlyphHardwareState
    data class Error(val message: String) : GlyphHardwareState
}

/**
 * Strongly-typed controller for Nothing's official `glyph-matrix-sdk-2.0.aar`
 * (`com.nothing.ketchum.GlyphMatrixManager`).
 */
class GlyphMatrixController(context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<GlyphHardwareState>(GlyphHardwareState.Disconnected)
    val state: StateFlow<GlyphHardwareState> = _state.asStateFlow()

    private var manager: GlyphMatrixManager? = null
    private var matrixSize: Int = GlyphMatrixRenderer.DEFAULT_MATRIX_SIZE

    private var pendingPixels: IntArray? = null
    private var pendingBrightness: Int = 100

    private val callback = object : GlyphMatrixManager.Callback {
        override fun onServiceConnected(componentName: ComponentName?) {
            handleServiceConnected()
        }

        override fun onServiceDisconnected(componentName: ComponentName?) {
            _state.value = GlyphHardwareState.Disconnected
        }
    }

    fun connect() {
        val current = _state.value
        if (current is GlyphHardwareState.Connected || current is GlyphHardwareState.Connecting) {
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !isNothingGlyphPackageInstalled()) {
            _state.value = GlyphHardwareState.UnsupportedDevice
            return
        }

        _state.value = GlyphHardwareState.Connecting
        try {
            val gm = GlyphMatrixManager.getInstance(appContext)
            if (gm == null) {
                _state.value = GlyphHardwareState.UnsupportedDevice
                return
            }
            manager = gm
            matrixSize = resolveMatrixLength()
            gm.init(callback)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize GlyphMatrixManager", t)
            _state.value = GlyphHardwareState.Error(t.message ?: "Init failed")
        }
    }

    private fun handleServiceConnected() {
        val gm = manager ?: return
        try {
            val deviceId = if (Common.is25111p()) Glyph.DEVICE_25111p else Glyph.DEVICE_23112
            val registered = gm.register(deviceId)
            if (!registered) {
                _state.value = GlyphHardwareState.Error("register($deviceId) отклонено (проверьте Glyph Debug)")
                return
            }
            matrixSize = resolveMatrixLength()
            try {
                gm.setGlyphMatrixTimeout(false)
            } catch (_: Throwable) {
                // Optional on some Nothing OS builds
            }
            _state.value = GlyphHardwareState.Connected(matrixSize)

            pendingPixels?.let { pixels ->
                pushFrame(pixels, pendingBrightness)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to register Glyph Matrix device", t)
            _state.value = GlyphHardwareState.Error(t.message ?: "Register failed")
        }
    }

    fun pushFrame(pixels255: IntArray, brightnessPercent: Int) {
        pendingPixels = pixels255
        pendingBrightness = brightnessPercent

        if (_state.value !is GlyphHardwareState.Connected) return
        val gm = manager ?: return

        try {
            val bitmap = GlyphMatrixRenderer.toMatrixBitmap(
                pixels255 = pixels255,
                size = matrixSize,
                brightnessPercent = brightnessPercent
            )
            val scaled255 = (255 * brightnessPercent.coerceIn(10, 100) / 100)
            val matrixObj = GlyphMatrixObject.Builder()
                .setImageSource(bitmap)
                .setPosition(0, 0)
                .setScale(100)
                .setBrightness(scaled255)
                .build()

            val frame = GlyphMatrixFrame.Builder()
                .addTop(matrixObj)
                .build(appContext)

            gm.setAppMatrixFrame(frame)
        } catch (e: GlyphException) {
            Log.e(TAG, "GlyphException while pushing frame", e)
            _state.value = GlyphHardwareState.Error(e.message ?: "Glyph error")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to push Glyph Matrix frame", t)
        }
    }

    fun disconnect() {
        val gm = manager
        pendingPixels = null
        manager = null

        if (gm != null) {
            try {
                gm.closeAppMatrix()
            } catch (t: Throwable) {
                Log.w(TAG, "Error calling closeAppMatrix", t)
            }
            try {
                gm.turnOff()
            } catch (t: Throwable) {
                Log.w(TAG, "Error calling turnOff", t)
            }
            try {
                gm.unInit()
            } catch (t: Throwable) {
                Log.w(TAG, "Error calling unInit", t)
            }
        }
        _state.value = GlyphHardwareState.Disconnected
    }

    private fun resolveMatrixLength(): Int {
        return try {
            val length = Common.getDeviceMatrixLength()
            if (length in 8..64) length else GlyphMatrixRenderer.DEFAULT_MATRIX_SIZE
        } catch (_: Throwable) {
            GlyphMatrixRenderer.DEFAULT_MATRIX_SIZE
        }
    }

    private fun isNothingGlyphPackageInstalled(): Boolean {
        return try {
            appContext.packageManager.getPackageInfo(NOTHING_THIRDPARTY_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val TAG = "GlyphMatrixController"
        private const val NOTHING_THIRDPARTY_PACKAGE = "com.nothing.thirdparty"
    }
}
