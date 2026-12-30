package com.mlbbopt.a55

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mlbbopt.a55.core.DeviceTelemetry
import com.mlbbopt.a55.core.OptimizerEngine
import com.mlbbopt.a55.core.PrefsStore
import com.mlbbopt.a55.core.ProcessRamInfo
import com.mlbbopt.a55.core.TelemetrySnapshot
import com.mlbbopt.a55.core.UpdateInfo
import com.mlbbopt.a55.core.UpdateManager
import com.mlbbopt.a55.overlay.FloatingThermalService
import com.mlbbopt.a55.shizuku.ShizukuManager
import com.mlbbopt.a55.shizuku.ShizukuState
import com.mlbbopt.a55.ui.theme.AmberWarn
import com.mlbbopt.a55.ui.theme.BgDark
import com.mlbbopt.a55.ui.theme.CoralRed
import com.mlbbopt.a55.ui.theme.CyanAccent
import com.mlbbopt.a55.ui.theme.EmeraldGreen
import com.mlbbopt.a55.ui.theme.MlbbOptTheme
import com.mlbbopt.a55.ui.theme.SurfaceDark
import com.mlbbopt.a55.ui.theme.SurfaceVariantDark
import com.mlbbopt.a55.ui.theme.TextMuted
import com.mlbbopt.a55.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var shizukuManager: ShizukuManager
    private lateinit var engine: OptimizerEngine
    private lateinit var prefs: PrefsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shizukuManager = ShizukuManager(applicationContext)
        engine = OptimizerEngine(shizukuManager)
        prefs = PrefsStore(applicationContext)
        shizukuManager.register()

        setContent {
            MlbbOptTheme {
                MainScreen(
                    shizukuManager = shizukuManager,
                    engine = engine,
                    prefs = prefs,
                    onLaunchMlbb = { launchMlbbApp() },
                    onToggleOverlay = { enable -> handleOverlayToggle(enable) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        shizukuManager.refresh()
    }

    override fun onDestroy() {
        super.onDestroy()
        shizukuManager.unregister()
    }

    private fun launchMlbbApp(): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(OptimizerEngine.MLBB_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return true
    }

    private fun handleOverlayToggle(enable: Boolean): Boolean {
        if (!enable) {
            prefs.overlayEnabled = false
            stopService(Intent(this, FloatingThermalService::class.java))
            return false
        }
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return false
        }
        prefs.overlayEnabled = true
        startService(Intent(this, FloatingThermalService::class.java))
        return true
    }
}

@Composable
private fun MainScreen(
    shizukuManager: ShizukuManager,
    engine: OptimizerEngine,
    prefs: PrefsStore,
    onLaunchMlbb: () -> Boolean,
    onToggleOverlay: (Boolean) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuState by shizukuManager.state.collectAsState()
    val overlayRunning by FloatingThermalService.isRunning.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var downscale by remember { mutableStateOf(prefs.downscale) }
    var fps by remember { mutableIntStateOf(prefs.fps) }
    var isBusy by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("Siap. Pilih preset lalu tekan Terapkan & Buka MLBB.") }
    var ramList by remember { mutableStateOf<List<ProcessRamInfo>>(emptyList()) }
    var telemetry by remember { mutableStateOf(DeviceTelemetry.read(context)) }

    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        UpdateManager.checkForUpdate(BuildConfig.VERSION_NAME).onSuccess { found ->
            updateInfo = found
        }
        while (true) {
            telemetry = DeviceTelemetry.read(context)
            delay(2000L)
        }
    }

    LaunchedEffect(shizukuState) {
        if (shizukuState is ShizukuState.Error) {
            logText = "SHIZUKU ERROR: ${(shizukuState as ShizukuState.Error).message}"
        }
    }

    Scaffold(
        containerColor = BgDark
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            HeaderBar(
                shizukuState = shizukuState,
                isCheckingUpdate = isCheckingUpdate,
                onConnectClick = { shizukuManager.requestPermissionOrConnect() },
                onCheckUpdateClick = {
                    scope.launch {
                        isCheckingUpdate = true
                        UpdateManager.checkForUpdate(BuildConfig.VERSION_NAME).fold(
                            onSuccess = { found ->
                                updateInfo = found
                                logText = if (found != null) {
                                    "Update tersedia: v${found.latestVersion}"
                                } else {
                                    "Sudah menggunakan versi terbaru (v${BuildConfig.VERSION_NAME})."
                                }
                            },
                            onFailure = { err ->
                                logText = "Gagal cek update: ${err.message}"
                            }
                        )
                        isCheckingUpdate = false
                    }
                }
            )

            updateInfo?.let { info ->
                Spacer(modifier = Modifier.height(8.dp))
                UpdateBannerCard(
                    info = info,
                    progress = downloadProgress,
                    onDownloadClick = {
                        scope.launch {
                            downloadProgress = 0
                            UpdateManager.downloadApk(context, info.downloadUrl) { pct ->
                                downloadProgress = pct
                            }.fold(
                                onSuccess = { apkFile ->
                                    downloadProgress = null
                                    UpdateManager.installApk(context, apkFile)
                                },
                                onFailure = { err ->
                                    downloadProgress = null
                                    logText = "Gagal download update: ${err.message}"
                                }
                            )
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            TelemetryCard(telemetry = telemetry)
            Spacer(modifier = Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceDark,
                contentColor = CyanAccent,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Optimizer", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("RAM Monitor", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val isReady = shizukuState is ShizukuState.Ready

            if (selectedTab == 0) {
                OptimizerTab(
                    downscale = downscale,
                    fps = fps,
                    overlayRunning = overlayRunning,
                    isReady = isReady,
                    isBusy = isBusy,
                    logText = logText,
                    onDownscaleChange = {
                        downscale = it
                        prefs.downscale = it
                    },
                    onFpsChange = {
                        fps = it
                        prefs.fps = it
                    },
                    onOverlayToggle = { enable ->
                        val active = onToggleOverlay(enable)
                        if (enable && !active) {
                            logText = "Izinkan 'Display over other apps' untuk MLBB Optimizer, lalu aktifkan lagi."
                        }
                    },
                    onApplyAndLaunch = {
                        scope.launch {
                            isBusy = true
                            val res = engine.applyBoost(downscale, fps)
                            logText = res.fold(
                                onSuccess = { msg ->
                                    val launched = onLaunchMlbb()
                                    if (launched) "$msg\nMembuka Mobile Legends..." else "$msg\nMLBB tidak ditemukan di HP."
                                },
                                onFailure = { "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    },
                    onApplyOnly = {
                        scope.launch {
                            isBusy = true
                            logText = engine.applyBoost(downscale, fps).fold(
                                onSuccess = { it },
                                onFailure = { "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    },
                    onRestore = {
                        scope.launch {
                            isBusy = true
                            logText = engine.restoreNormal().fold(
                                onSuccess = { it },
                                onFailure = { "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    },
                    onCompile = {
                        scope.launch {
                            isBusy = true
                            logText = "Menjalankan compile speed-profile..."
                            logText = engine.compileApp().fold(
                                onSuccess = { it },
                                onFailure = { "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    },
                    onCheckStatus = {
                        scope.launch {
                            isBusy = true
                            logText = engine.getGameStatus().fold(
                                onSuccess = { it },
                                onFailure = { "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    }
                )
            } else {
                RamMonitorTab(
                    ramList = ramList,
                    isReady = isReady,
                    isBusy = isBusy,
                    logText = logText,
                    onConnectShizuku = { shizukuManager.requestPermissionOrConnect() },
                    onScan = {
                        scope.launch {
                            isBusy = true
                            engine.scanTopRam(20).fold(
                                onSuccess = { list ->
                                    ramList = list
                                    logText = if (list.isEmpty()) {
                                        "Tidak ada proses terbaca dari dumpsys meminfo."
                                    } else {
                                        "Ditemukan ${list.size} proses teratas."
                                    }
                                },
                                onFailure = { logText = "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    },
                    onStopApp = { pkg ->
                        scope.launch {
                            isBusy = true
                            engine.forceStop(pkg).fold(
                                onSuccess = { msg ->
                                    ramList = ramList.filterNot { it.name == pkg }
                                    logText = msg
                                },
                                onFailure = { logText = "ERROR: ${it.message}" }
                            )
                            isBusy = false
                        }
                    },
                    onStopAllUser = {
                        scope.launch {
                            isBusy = true
                            val targets = ramList.filter { !it.isProtected }.map { it.name }
                            var stopped = 0
                            for (pkg in targets) {
                                if (engine.forceStop(pkg).isSuccess) {
                                    stopped++
                                }
                            }
                            ramList = ramList.filter { it.isProtected }
                            logText = "Menghentikan $stopped aplikasi [USER] di latar belakang."
                            isBusy = false
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun HeaderBar(
    shizukuState: ShizukuState,
    isCheckingUpdate: Boolean,
    onConnectClick: () -> Unit,
    onCheckUpdateClick: () -> Unit
) {
    val (dotColor, statusText, showAction) = when (shizukuState) {
        is ShizukuState.Ready -> Triple(EmeraldGreen, "Shizuku Aktif (UID ${shizukuState.uid})", false)
        ShizukuState.Connecting -> Triple(AmberWarn, "Menghubungkan...", false)
        ShizukuState.PermissionRequired -> Triple(AmberWarn, "Butuh Izin Shizuku", true)
        ShizukuState.NotRunning -> Triple(CoralRed, "Shizuku Tidak Aktif", true)
        is ShizukuState.Error -> Triple(CoralRed, "Shizuku Error (tap Hubungkan)", true)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "MLBB Optimizer",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    fontSize = 11.sp,
                    color = CyanAccent
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = statusText, fontSize = 12.sp, color = TextMuted)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onCheckUpdateClick,
                enabled = !isCheckingUpdate
            ) {
                if (isCheckingUpdate) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CyanAccent, strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Default.SystemUpdate,
                        contentDescription = "Cek Update",
                        tint = CyanAccent
                    )
                }
            }

            if (showAction) {
                Button(
                    onClick = onConnectClick,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = BgDark),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Hubungkan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun UpdateBannerCard(
    info: UpdateInfo,
    progress: Int?,
    onDownloadClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update Tersedia: v${info.latestVersion}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanAccent
                    )
                    Text(
                        text = info.releaseNotes,
                        fontSize = 11.sp,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onDownloadClick,
                    enabled = progress == null,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = BgDark),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (progress == null) "Update" else "$progress%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (progress != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = EmeraldGreen,
                    trackColor = SurfaceDark,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TelemetryCard(telemetry: TelemetrySnapshot) {
    val tempColor = when {
        telemetry.tempC < 39f -> EmeraldGreen
        telemetry.tempC <= 42f -> AmberWarn
        else -> CoralRed
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Thermostat, contentDescription = null, tint = tempColor, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text("Suhu", fontSize = 11.sp, color = TextMuted)
                    Text(
                        text = String.format("%.1f °C", telemetry.tempC),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = tempColor
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text("Baterai", fontSize = 11.sp, color = TextMuted)
                    Text(
                        text = "${telemetry.batteryLevel}%",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Memory, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text("RAM Bebas", fontSize = 11.sp, color = TextMuted)
                    Text(
                        text = "${telemetry.ramAvailMb} MB",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptimizerTab(
    downscale: String,
    fps: Int,
    overlayRunning: Boolean,
    isReady: Boolean,
    isBusy: Boolean,
    logText: String,
    onDownscaleChange: (String) -> Unit,
    onFpsChange: (Int) -> Unit,
    onOverlayToggle: (Boolean) -> Unit,
    onApplyAndLaunch: () -> Unit,
    onApplyOnly: () -> Unit,
    onRestore: () -> Unit,
    onCompile: () -> Unit,
    onCheckStatus: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Preset Cepat (Target High + 120 FPS)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetButton("Adem\n0.80", downscale == "0.8" && fps == 120, Modifier.weight(1f)) {
                        onDownscaleChange("0.8")
                        onFpsChange(120)
                    }
                    PresetButton("Seimbang\n0.85", downscale == "0.85" && fps == 120, Modifier.weight(1f)) {
                        onDownscaleChange("0.85")
                        onFpsChange(120)
                    }
                    PresetButton("Tajam\n0.90", downscale == "0.9" && fps == 120, Modifier.weight(1f)) {
                        onDownscaleChange("0.9")
                        onFpsChange(120)
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                val numericSteps = listOf("0.6", "0.65", "0.7", "0.75", "0.8", "0.85", "0.9")
                val currentIdx = numericSteps.indexOf(downscale).let { if (it >= 0) it else 5 }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (downscale == "disable") "Skala Resolusi: Disable (100%)" else "Skala Resolusi: $downscale",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    TextButton(onClick = {
                        onDownscaleChange(if (downscale == "disable") "0.85" else "disable")
                    }) {
                        Text(if (downscale == "disable") "Aktifkan" else "Matikan", color = CyanAccent, fontSize = 12.sp)
                    }
                }

                if (downscale != "disable") {
                    Slider(
                        value = currentIdx.toFloat(),
                        onValueChange = { idx ->
                            onDownscaleChange(numericSteps[idx.roundToInt().coerceIn(0, numericSteps.lastIndex)])
                        },
                        valueRange = 0f..(numericSteps.lastIndex.toFloat()),
                        steps = numericSteps.size - 2,
                        colors = SliderDefaults.colors(
                            thumbColor = CyanAccent,
                            activeTrackColor = CyanAccent
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Target FPS", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptimizerEngine.FPS_OPTIONS.forEach { opt ->
                        val label = if (opt == 0) "Uncapped (0)" else "$opt FPS"
                        FilterChip(
                            selected = fps == opt,
                            onClick = { onFpsChange(opt) },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanAccent,
                                selectedLabelColor = BgDark
                            )
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating Thermal Overlay", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Text("Tampilkan suhu & baterai melayang di atas MLBB (ketuk 2x untuk tutup)", fontSize = 11.sp, color = TextMuted)
                }
                Switch(
                    checked = overlayRunning,
                    onCheckedChange = onOverlayToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = BgDark, checkedTrackColor = CyanAccent)
                )
            }
        }

        Button(
            onClick = onApplyAndLaunch,
            enabled = isReady && !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = BgDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BgDark, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("TERAPKAN & BUKA MLBB", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onApplyOnly,
                enabled = isReady && !isBusy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Terapkan Saja", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onRestore,
                enabled = isReady && !isBusy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Restore Normal", fontSize = 12.sp, color = AmberWarn)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCompile,
                enabled = isReady && !isBusy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Compile MLBB", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onCheckStatus,
                enabled = isReady && !isBusy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Cek Config Aktif", fontSize = 12.sp)
            }
        }

        LogCard(logText = logText)
    }
}

@Composable
private fun PresetButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) CyanAccent else SurfaceVariantDark,
            contentColor = if (selected) BgDark else TextPrimary
        ),
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RamMonitorTab(
    ramList: List<ProcessRamInfo>,
    isReady: Boolean,
    isBusy: Boolean,
    logText: String,
    onConnectShizuku: () -> Unit,
    onScan: () -> Unit,
    onStopApp: (String) -> Unit,
    onStopAllUser: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (!isReady) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hubungkan Shizuku terlebih dahulu untuk scan & stop aplikasi.",
                        fontSize = 12.sp,
                        color = AmberWarn,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onConnectShizuku,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = BgDark),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Hubungkan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onScan,
                enabled = isReady && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = BgDark),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scan RAM", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            OutlinedButton(
                onClick = onStopAllUser,
                enabled = isReady && !isBusy && ramList.any { !it.isProtected },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoralRed)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Stop Semua [USER]", fontSize = 12.sp, color = CoralRed)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LogCard(logText = logText)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(ramList, key = { it.name }) { proc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (proc.isProtected) "[SYSTEM]" else "[USER]",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (proc.isProtected) AmberWarn else EmeraldGreen
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = String.format("%.1f MB", proc.mb),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = proc.name,
                                fontSize = 12.sp,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!proc.isProtected) {
                            OutlinedButton(
                                onClick = { onStopApp(proc.name) },
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Stop", fontSize = 11.sp, color = CoralRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogCard(logText: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = logText,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = TextPrimary,
            modifier = Modifier.padding(10.dp)
        )
    }
}
