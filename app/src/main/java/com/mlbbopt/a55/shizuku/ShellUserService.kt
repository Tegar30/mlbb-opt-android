package com.mlbbopt.a55.shizuku

import android.content.Context
import android.os.Process
import androidx.annotation.Keep
import com.mlbbopt.a55.IShellService
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

class ShellUserService : IShellService.Stub {

    @Keep
    constructor() : super()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun exec(command: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()

            val output = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.readText()
            }
            val exitCode = process.waitFor()
            if (exitCode == 0) {
                output.trimEnd()
            } else {
                val trimmed = output.trimEnd()
                if (trimmed.isEmpty()) "[EXIT=$exitCode]" else "[EXIT=$exitCode]\n$trimmed"
            }
        } catch (t: Throwable) {
            "[EXIT=-1]\n${t.message ?: t.javaClass.simpleName}"
        }
    }

    override fun getUid(): Int = Process.myUid()

    override fun destroy() {
        exitProcess(0)
    }
}
