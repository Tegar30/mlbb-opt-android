package com.mlbbopt.a55.core

import com.mlbbopt.a55.shizuku.ShizukuManager

data class ProcessRamInfo(
    val name: String,
    val kb: Long,
    val isProtected: Boolean
) {
    val mb: Double get() = kb / 1024.0
}

class OptimizerEngine(private val shizuku: ShizukuManager) {

    companion object {
        const val MLBB_PACKAGE = "com.mobile.legends"
        val DOWNSCALE_STEPS = listOf("0.6", "0.65", "0.7", "0.75", "0.8", "0.85", "0.9", "disable")
        val FPS_OPTIONS = listOf(60, 90, 120, 0)

        private val EXACT_PROTECTED = setOf(
            "system",
            "surfaceflinger",
            "cameraserver",
            "audioserver",
            "webview_zygote",
            "com.google.android.gms",
            "com.mlbbopt.a55",
            "com.mobile.legends"
        )

        private val PREFIX_PROTECTED = listOf(
            "com.android.",
            "android.",
            "com.samsung.",
            "com.sec.",
            "moe.shizuku.",
            "rikka.",
            "zygote",
            "media.",
            "vendor."
        )

        fun isProtectedProcess(name: String): Boolean {
            val lower = name.trim().lowercase()
            if (lower.isEmpty()) return true
            if (lower in EXACT_PROTECTED) return true
            return PREFIX_PROTECTED.any { lower.startsWith(it) }
        }

        fun parseMeminfoTop(output: String, limit: Int = 20): List<ProcessRamInfo> {
            val results = mutableListOf<ProcessRamInfo>()
            var inSection = false

            for (raw in output.lineSequence()) {
                val line = raw.trim()
                if (!inSection) {
                    if (line.startsWith("Total PSS by process:")) {
                        inSection = true
                    }
                    continue
                }

                if (line.isEmpty() || !line.contains("K:")) {
                    if (results.isNotEmpty() || line.isEmpty()) break
                    continue
                }

                val idx = line.indexOf("K:")
                if (idx <= 0) continue
                val kbStr = line.substring(0, idx).filter { it.isDigit() }
                val kb = kbStr.toLongOrNull() ?: continue
                val rest = line.substring(idx + 2).trim()
                val name = rest.split(Regex("\\s+")).firstOrNull().orEmpty()
                if (name.isEmpty()) continue

                results.add(
                    ProcessRamInfo(
                        name = name,
                        kb = kb,
                        isProtected = isProtectedProcess(name)
                    )
                )
                if (results.size >= limit) break
            }

            return results
        }
    }

    suspend fun applyBoost(downscale: String, fps: Int): Result<String> {
        val cmd = "cmd game set --downscale $downscale --fps $fps $MLBB_PACKAGE"
        return shizuku.exec(cmd).map { out ->
            val fpsText = if (fps == 0) "Uncapped (0)" else "$fps FPS"
            "Boost aktif: downscale=$downscale, fps=$fpsText\n${out.ifBlank { "OK" }}"
        }
    }

    suspend fun restoreNormal(): Result<String> {
        val r1 = shizuku.exec("cmd game set --downscale disable --fps 0 $MLBB_PACKAGE")
        if (r1.isFailure) return r1
        val r2 = shizuku.exec("cmd game mode standard $MLBB_PACKAGE")
        return r2.map { "MLBB dikembalikan ke mode standard." }
    }

    suspend fun compileApp(): Result<String> {
        return shizuku.exec("cmd package compile -m speed-profile -f $MLBB_PACKAGE").map { out ->
            if (out.isBlank()) "Compile speed-profile selesai." else out
        }
    }

    suspend fun getGameStatus(): Result<String> {
        val modes = shizuku.exec("cmd game list-modes $MLBB_PACKAGE")
        val configs = shizuku.exec("cmd game list-configs $MLBB_PACKAGE")
        if (modes.isFailure && configs.isFailure) {
            return Result.failure(modes.exceptionOrNull() ?: RuntimeException("Gagal membaca status game."))
        }
        val sb = StringBuilder()
        sb.appendLine("=== Game Modes ===")
        sb.appendLine(modes.getOrElse { it.message ?: "-" }.ifBlank { "(kosong)" })
        sb.appendLine()
        sb.appendLine("=== Game Configs ===")
        sb.appendLine(configs.getOrElse { it.message ?: "-" }.ifBlank { "(kosong)" })
        return Result.success(sb.toString().trim())
    }

    suspend fun scanTopRam(limit: Int = 20): Result<List<ProcessRamInfo>> {
        val cmd = "dumpsys meminfo | sed -n '/Total PSS by process:/,/^$/p' | head -n 45"
        return shizuku.exec(cmd).map { output ->
            parseMeminfoTop(output, limit)
        }
    }

    suspend fun forceStop(pkg: String): Result<String> {
        if (isProtectedProcess(pkg)) {
            return Result.failure(IllegalArgumentException("Ditolak: $pkg adalah proses sistem/terproteksi."))
        }
        return shizuku.exec("am force-stop $pkg").map { "Dihentikan: $pkg" }
    }
}
