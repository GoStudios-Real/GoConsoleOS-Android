package com.gostudios.console.cloud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.gostudios.console.sdk.ConsoleHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GoConsoleTheme {
                CloudGamingApp(deepLink = intent?.data)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Re-create so the deep link is handled from a clean state
        recreate()
    }
}

enum class Screen {
    DISCOVERY,
    LIBRARY,
    STREAM,
    DASHBOARD,
}

@Composable
fun CloudGamingApp(deepLink: android.net.Uri? = null) {
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    DisposableEffect(Unit) { onDispose { scope.cancel() } }

    var currentScreen by remember { mutableStateOf(Screen.DISCOVERY) }
    var selectedConsole by remember { mutableStateOf<ConsoleHost?>(null) }
    var selectedGame by remember { mutableStateOf<GameInfo?>(null) }

    val connection = remember { ConsoleConnection() }
    var foundConsoles by remember { mutableStateOf<List<ConsoleHost>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var games by remember { mutableStateOf<List<GameInfo>>(emptyList()) }
    var isLoadingGames by remember { mutableStateOf(false) }
    var gameError by remember { mutableStateOf<String?>(null) }
    var isConnectingCode by remember { mutableStateOf(false) }
    var codeError by remember { mutableStateOf<String?>(null) }
    var connectHost by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var candidateHost by remember { mutableStateOf<ConsoleHost?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            connection.stopDiscovery()
        }
    }

    // Auto-start scanning on launch (D-pad / remote friendly entry for TVs)
    LaunchedEffect(Unit) {
        isScanning = true
        foundConsoles = emptyList()
        connection.startDiscovery { host ->
            foundConsoles = foundConsoles.filter { it.id != host.id } + host
            if (connectHost.isBlank()) {
                connectHost = host.address
                candidateHost = host
            }
        }
    }

    fun loadGames() {
        isLoadingGames = true
        gameError = null
        scope.launch {
            val result = connection.fetchGames()
            games = result
            isLoadingGames = false
            if (result.isEmpty()) {
                gameError = "No games found or connection failed."
            }
        }
    }

    fun startScanning() {
        isScanning = true
        foundConsoles = emptyList()
        connection.startDiscovery { host ->
            foundConsoles = foundConsoles.filter { it.id != host.id } + host
            if (connectHost.isBlank()) {
                connectHost = host.address
                candidateHost = host
            }
        }
    }

    fun stopScanning() {
        isScanning = false
        connection.stopDiscovery()
    }

    fun connectToConsole(host: ConsoleHost) {
        // Pre-fill the pairing card with this console - the user enters the
        // 6-character code shown on the console screen.
        stopScanning()
        candidateHost = host
        connectHost = host.address
        codeError = null
    }

    fun connectWithCode() {
        val host = candidateHost?.takeIf { it.address == connectHost }
            ?: ConsoleHost(
                id = connectHost.ifBlank { "manual" },
                name = connectHost.ifBlank { "Console" },
                address = connectHost.trim(),
                apiPort = 39210,
            )
        if (host.address.isBlank()) {
            codeError = "Enter the console's IP address (it fills in automatically when a console is found)."
            return
        }
        if (pairingCode.trim().length != 6) {
            codeError = "The pairing code is 6 characters."
            return
        }
        isConnectingCode = true
        codeError = null
        scope.launch {
            val success = connection.verifyPairingCode(host, pairingCode)
            isConnectingCode = false
            if (success) {
                stopScanning()
                selectedConsole = host
                connection.connect(host)
                currentScreen = Screen.LIBRARY
                loadGames()
            } else {
                codeError = "Could not verify the code. Make sure it matches the one on the console and has not expired."
            }
        }
    }

    // Handle goconsoleos://connect?host=..&http=..&link=..&code=.. (QR scan / deep link)
    LaunchedEffect(deepLink) {
        val uri = deepLink ?: return@LaunchedEffect
        if (uri.scheme != "goconsoleos" || uri.host != "connect") return@LaunchedEffect
        val hostParam = uri.getQueryParameter("host") ?: return@LaunchedEffect
        val httpParam = uri.getQueryParameter("http")?.toIntOrNull() ?: 39210
        val linkParam = uri.getQueryParameter("link")?.toIntOrNull() ?: 39101
        val codeParam = uri.getQueryParameter("code") ?: ""
        candidateHost = ConsoleHost(
            id = hostParam,
            name = "GoConsoleOS",
            address = hostParam,
            port = linkParam,
            apiPort = httpParam,
        )
        connectHost = hostParam
        pairingCode = codeParam.uppercase()
        if (codeParam.isNotBlank()) connectWithCode()
    }

    fun launchGame(game: GameInfo) {
        selectedGame = game
        currentScreen = Screen.STREAM
    }

    fun navigateBack() {
        when (currentScreen) {
            Screen.STREAM -> {
                currentScreen = Screen.LIBRARY
                selectedGame = null
            }
            Screen.LIBRARY -> {
                currentScreen = Screen.DISCOVERY
                selectedConsole = null
                games = emptyList()
                connection.disconnect()
            }
            Screen.DASHBOARD -> {
                currentScreen = Screen.DISCOVERY
                connection.disconnect()
            }
            Screen.DISCOVERY -> {}
        }
    }

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            fadeIn() + slideInHorizontally { if (targetState == Screen.DISCOVERY) -it else it } togetherWith
                fadeOut() + slideOutHorizontally { if (targetState == Screen.DISCOVERY) it else -it }
        },
        modifier = Modifier.fillMaxSize(),
        label = "screen_transition",
    ) { screen ->
        when (screen) {
            Screen.DISCOVERY -> DiscoveryScreen(
                foundConsoles = foundConsoles,
                isScanning = isScanning,
                onScanToggle = {
                    if (isScanning) stopScanning() else startScanning()
                },
                onConnect = ::connectToConsole,
                connectHost = connectHost,
                onConnectHostChange = {
                    connectHost = it
                    candidateHost = null
                },
                pairingCode = pairingCode,
                onPairingCodeChange = { pairingCode = it },
                onConnectWithCode = ::connectWithCode,
                isConnectingCode = isConnectingCode,
                codeError = codeError,
            )

            Screen.LIBRARY -> GameLibraryScreen(
                consoleName = selectedConsole?.name ?: "Console",
                games = games,
                isLoading = isLoadingGames,
                error = gameError,
                onBack = ::navigateBack,
                onGameLaunch = ::launchGame,
                onRefresh = ::loadGames,
                onOpenDashboard = { currentScreen = Screen.DASHBOARD },
            )

            Screen.STREAM -> StreamScreen(
                gameTitle = selectedGame?.title ?: "Game",
                streamUrl = connection.getStreamUrl("/stream"),
                onBack = ::navigateBack,
            )

            Screen.DASHBOARD -> DashboardScreen(
                dashboardUrl = connection.getDashboardUrl(),
                consoleName = selectedConsole?.name ?: "Console",
                onBack = { currentScreen = Screen.LIBRARY },
                onLaunchGame = ::launchGame,
            )
        }
    }
}