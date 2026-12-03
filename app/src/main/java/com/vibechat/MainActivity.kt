package com.vibechat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    private val vm: VibeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        channel(this)
        setContent { VibeTheme { App(vm) } }
    }

    override fun onStop() {
        super.onStop()
        // The microphone is only used while the app is on screen.
        if (!isChangingConfigurations) {
            vm.handsFree = false
            if (vm.orb == OrbState.LISTENING) vm.stop()
        }
    }
}

private val tabs = listOf(
    Triple("home", "Home", Icons.Default.Home),
    Triple("chats", "Chat", Icons.Default.ChatBubbleOutline),
    Triple("routine", "Routine", Icons.Default.Timer),
    Triple("care", "Phone Care", Icons.Default.PhoneAndroid),
    Triple("more", "More", Icons.Default.MoreHoriz)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App(vm: VibeViewModel) {
    // Simple back stack, kept across rotation.
    var path by rememberSaveable { mutableStateOf("home") }
    val route = path.substringAfterLast('/')
    val go: (String) -> Unit = { to -> path = if (tabs.any { it.first == to }) to else "$path/$to" }
    val back = {
        vm.stop()
        path = if ('/' in path) path.substringBeforeLast('/') else "home"
    }
    BackHandler(enabled = path != "home") { back() }

    Scaffold(
        containerColor = Night,
        bottomBar = {
            if (route == "water" || tabs.any { it.first == route }) NavigationBar(containerColor = CardBg) {
                tabs.forEach { (id, label, icon) ->
                    NavigationBarItem(
                        selected = route == id,
                        onClick = { vm.stop(); go(id) },
                        icon = { Icon(icon, label) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding()) {
            when (route) {
                "home" -> HomeScreen(vm, go)
                "chats" -> ChatListScreen(vm, go)
                "chat" -> ChatScreen(vm, back)
                "voice" -> VoiceScreen(vm, back, go)
                "study" -> StudyScreen(vm, back, go)
                "routine" -> RoutineScreen(vm, "Meals")
                "water" -> RoutineScreen(vm, "Hydration")
                "care" -> CareScreen(vm, go)
                "eye" -> EyeScreen(vm, back)
                "files" -> FilesScreen(back)
                "memory" -> MemoryScreen(vm, back)
                "settings" -> SettingsScreen(vm, back)
                "more" -> MoreScreen(vm, go)
            }
        }
    }
}
