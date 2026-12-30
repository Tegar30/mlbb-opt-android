package com.mlbbopt.a55.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.mlbbopt.a55.BuildConfig
import com.mlbbopt.a55.IShellService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

sealed interface ShizukuState {
    data object NotRunning : ShizukuState
    data object PermissionRequired : ShizukuState
    data object Connecting : ShizukuState
    data class Ready(val uid: Int) : ShizukuState
    data class Error(val message: String) : ShizukuState
}

class ShizukuManager(private val context: Context) {

    companion object {
        const val REQUEST_CODE = 5501
    }

    private val _state = MutableStateFlow<ShizukuState>(ShizukuState.NotRunning)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    @Volatile
    private var shellService: IShellService? = null

    @Volatile
    private var isBound = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context, ShellUserService::class.java))
            .daemon(false)
            .processNameSuffix("shell_service")
            .tag("mlbb_shell_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = IShellService.Stub.asInterface(service)
            shellService = stub
            isBound = stub != null
            val uid = try {
                stub?.uid ?: -1
            } catch (t: Throwable) {
                _state.value = ShizukuState.Error("Gagal membaca UID service: ${t.message}")
                return
            }
            _state.value = if (stub != null && uid >= 0) {
                ShizukuState.Ready(uid)
            } else {
                ShizukuState.Error("Service terhubung tapi UID tidak valid ($uid).")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            isBound = false
            refresh()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refresh()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        isBound = false
        _state.value = ShizukuState.NotRunning
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    bindService()
                } else {
                    _state.value = ShizukuState.PermissionRequired
                }
            }
        }

    fun register() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refresh()
    }

    fun unregister() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        unbindService()
    }

    fun refresh() {
        if (!Shizuku.pingBinder()) {
            _state.value = ShizukuState.NotRunning
            return
        }
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (t: Throwable) {
            _state.value = ShizukuState.Error("Gagal cek izin Shizuku: ${t.message}")
            return
        }
        if (!granted) {
            _state.value = ShizukuState.PermissionRequired
            return
        }
        if (shellService != null && isBound) {
            return
        }
        bindService()
    }

    fun requestPermissionOrConnect() {
        if (!Shizuku.pingBinder()) {
            _state.value = ShizukuState.Error(
                "Shizuku belum aktif / binder belum diterima. Pastikan Shizuku-Next Running lalu coba lagi."
            )
            return
        }
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (t: Throwable) {
            _state.value = ShizukuState.Error("Gagal cek izin Shizuku: ${t.message}")
            return
        }
        if (!granted) {
            try {
                Shizuku.requestPermission(REQUEST_CODE)
            } catch (t: Throwable) {
                _state.value = ShizukuState.Error("Gagal meminta izin Shizuku: ${t.message}")
            }
        } else {
            bindService()
        }
    }

    private fun bindService() {
        _state.value = ShizukuState.Connecting
        try {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        } catch (t: Throwable) {
            _state.value = ShizukuState.Error("Gagal bind UserService: ${t.message}")
        }
    }

    private fun unbindService() {
        if (isBound) {
            try {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            } catch (_: Throwable) {
            }
            isBound = false
            shellService = null
        }
    }

    suspend fun exec(cmd: String): Result<String> = withContext(Dispatchers.IO) {
        val svc = shellService
            ?: return@withContext Result.failure(IllegalStateException("Shizuku UserService belum terhubung."))
        try {
            val out = svc.exec(cmd) ?: ""
            if (out.startsWith("[EXIT=")) {
                Result.failure(RuntimeException(out))
            } else {
                Result.success(out)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
