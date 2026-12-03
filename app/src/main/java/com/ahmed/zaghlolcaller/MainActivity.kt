package com.ahmed.zaghlolcaller

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.ahmed.zaghlolcaller.ui.OnboardingScreen
import com.ahmed.zaghlolcaller.ui.PrivacyScreen
import com.ahmed.zaghlolcaller.ui.SearchScreen
import com.ahmed.zaghlolcaller.ui.SettingsScreen
import com.ahmed.zaghlolcaller.ui.TagsScreen
import com.ahmed.zaghlolcaller.ui.TealAccent
import com.ahmed.zaghlolcaller.ui.WhoSavedScreen
import com.ahmed.zaghlolcaller.ui.ZLogo
import com.ahmed.zaghlolcaller.ui.ZaghlolCallerTheme

private enum class Tab { SEARCH, WHO, TAGS, PRIVACY, SETTINGS }

class MainActivity : ComponentActivity() {

    private lateinit var vm: AppViewModel

    /** Re-composed when permissions change (launcher result / onResume). */
    private var permsTick by mutableIntStateOf(0)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permsTick++
    }

    private fun runtimePermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list += Manifest.permission.POST_NOTIFICATIONS
        }
        return list.toTypedArray()
    }

    fun isGranted(perm: String): Boolean =
        ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED

    private fun requestRuntimePermissions() {
        permissionLauncher.launch(runtimePermissions())
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        permsTick++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm = ViewModelProvider(this)[AppViewModel::class.java]
        setContent {
            ZaghlolCallerTheme {
                // Force RTL for the Arabic UI regardless of system language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF0F1420),
                    ) {
                        var forceOnboarding by remember { mutableStateOf(false) }
                        if (!vm.onboardingDone || forceOnboarding) {
                            OnboardingScreen(
                                vm = vm,
                                onRequestContacts = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.READ_CONTACTS),
                                    )
                                },
                                onDone = {
                                    vm.finishOnboarding()
                                    forceOnboarding = false
                                },
                            )
                        } else {
                            MainScreen(
                                vm = vm,
                                permsTick = permsTick,
                                onRequestRuntimePermissions = ::requestRuntimePermissions,
                                onRequestOverlay = ::requestOverlayPermission,
                                onOpenOnboardingNumber = { forceOnboarding = true },
                                isGranted = ::isGranted,
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun MainScreen(
        vm: AppViewModel,
        permsTick: Int,
        onRequestRuntimePermissions: () -> Unit,
        onRequestOverlay: () -> Unit,
        onOpenOnboardingNumber: () -> Unit,
        isGranted: (String) -> Boolean,
    ) {
        var tab by remember { mutableStateOf(Tab.SEARCH) }
        // Ask for the runtime permissions once, the first time the main
        // screen appears. (permsTick is read so the status refreshes.)
        @Suppress("UNUSED_VARIABLE")
        val tick = permsTick
        var askedPerms by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (!askedPerms) {
                askedPerms = true
                if (!isGranted(Manifest.permission.READ_PHONE_STATE) ||
                    !isGranted(Manifest.permission.READ_CONTACTS)
                ) {
                    onRequestRuntimePermissions()
                }
            }
        }

        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ZLogo()
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "زغلول كولر",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Zaghlol Caller",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = { tab = Tab.SETTINGS }) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "الإعدادات",
                            tint = Color(0xFF94A3B8),
                        )
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF1A2233)) {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TealAccent,
                        selectedTextColor = TealAccent,
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF232E45),
                    )
                    NavigationBarItem(
                        selected = tab == Tab.SEARCH,
                        onClick = { tab = Tab.SEARCH },
                        icon = { Icon(Icons.Filled.Search, contentDescription = "بحث") },
                        label = { Text("بحث") },
                        colors = colors,
                    )
                    NavigationBarItem(
                        selected = tab == Tab.WHO,
                        onClick = { tab = Tab.WHO },
                        icon = { Icon(Icons.Filled.Group, contentDescription = "مين مسجلني") },
                        label = { Text("مين مسجلني") },
                        colors = colors,
                    )
                    NavigationBarItem(
                        selected = tab == Tab.TAGS,
                        onClick = { tab = Tab.TAGS },
                        icon = { Icon(Icons.Filled.Label, contentDescription = "الوسوم") },
                        label = { Text("الوسوم") },
                        colors = colors,
                    )
                    NavigationBarItem(
                        selected = tab == Tab.PRIVACY,
                        onClick = { tab = Tab.PRIVACY },
                        icon = { Icon(Icons.Filled.Shield, contentDescription = "الخصوصية") },
                        label = { Text("الخصوصية") },
                        colors = colors,
                    )
                }
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                when (tab) {
                    Tab.SEARCH -> SearchScreen(vm)
                    Tab.WHO -> WhoSavedScreen(vm, onOpenOnboardingNumber)
                    Tab.TAGS -> TagsScreen(vm) { number ->
                        vm.searchQuery = number
                        vm.search(number)
                        tab = Tab.SEARCH
                    }
                    Tab.PRIVACY -> PrivacyScreen(vm)
                    Tab.SETTINGS -> SettingsScreen(
                        vm = vm,
                        overlayGranted = Settings.canDrawOverlays(this@MainActivity),
                        phonePerm = isGranted(Manifest.permission.READ_PHONE_STATE),
                        callLogPerm = isGranted(Manifest.permission.READ_CALL_LOG),
                        contactsPerm = isGranted(Manifest.permission.READ_CONTACTS),
                        notifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            isGranted(Manifest.permission.POST_NOTIFICATIONS)
                        } else true,
                        onRequestRuntimePermissions = onRequestRuntimePermissions,
                        onRequestOverlay = onRequestOverlay,
                    )
                }
            }
        }
    }
}
