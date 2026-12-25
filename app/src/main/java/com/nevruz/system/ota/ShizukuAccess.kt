package com.nevruz.system.ota

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object ShizukuAccess {
    const val REQUEST_CODE = 4102

    @Volatile private var remote: ICommandService? = null
    @Volatile private var pending: CountDownLatch? = null
    @Volatile private var bound = false

    private lateinit var appContext: Context
    private val args by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext, CommandUserService::class.java)
        ).daemon(false).tag("fastota-command-service").version(1)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            remote = ICommandService.Stub.asInterface(service)
            pending?.countDown()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remote = null
            bound = false
        }
    }

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun isBinderAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean = isBinderAvailable() &&
        runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }
            .getOrDefault(false)

    fun requestPermission() {
        if (isBinderAvailable() && !hasPermission()) Shizuku.requestPermission(REQUEST_CODE)
    }

    fun run(command: String, timeoutSeconds: Long = 10): ShellResult {
        if (!isBinderAvailable()) return ShellResult(false, "", "Shizuku service is not running.")
        if (!hasPermission()) return ShellResult(false, "", "Shizuku permission has not been granted.")
        if (!::appContext.isInitialized) return ShellResult(false, "", "Shizuku backend is not initialized.")

        return try {
            var service = remote
            if (service?.asBinder()?.isBinderAlive != true) {
                val latch = CountDownLatch(1)
                pending = latch
                if (!bound) {
                    Shizuku.bindUserService(args, connection)
                    bound = true
                }
                if (!latch.await(8, TimeUnit.SECONDS)) {
                    return ShellResult(false, "", "Shizuku UserService connection timed out.")
                }
                service = remote
            }
            if (service == null) return ShellResult(false, "", "Shizuku UserService unavailable.")
            val output = arrayOf("")
            val code = service.runCommand(command, timeoutSeconds, output)
            ShellResult(code == 0, output[0].trim(),
                if (code == 0) "OK" else if (code == 124) "Command timed out." else "Command failed (exit $code).")
        } catch (error: Exception) {
            ShellResult(false, "", error.message ?: "Shizuku command failed.")
        } finally {
            pending = null
        }
    }
}
