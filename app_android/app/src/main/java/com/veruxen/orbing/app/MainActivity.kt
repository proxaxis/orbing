package com.veruxen.orbing.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay

class MainActivity : ComponentActivity() {

    private var vm: MainViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel()
            this.vm = vm
            val theme by vm.prefs.collectAsStateWithLifecycle()
            SyncSystemBars(theme.theme)
            OrbingTheme(theme = theme.theme) {
                val backStack = rememberNavBackStack(Route.Main)
                NavDisplay(
                    backStack = backStack,
                    // ルート (Main) は pop できない (空になると NavDisplay がクラッシュする) ので
                    // 通常の戻る動作どおりタスクをバックグラウンドへ送る
                    onBack = {
                        if (backStack.size > 1) backStack.removeLastOrNull()
                        else moveTaskToBack(true)
                    },
                    entryProvider = entryProvider {
                        entry<Route.Main> {
                            MainScreen(vm, onNav = { backStack.add(it) })
                        }
                        entry<Route.EventDetail> { key ->
                            EventDetailScreen(
                                eventId = key.eventId,
                                vm = vm,
                                onBack = { backStack.removeLastOrNull() },
                                onNav = { backStack.add(it) },
                            )
                        }
                        entry<Route.EventForm> { key ->
                            EventFormScreen(
                                mode = key.mode,
                                eventId = key.eventId,
                                vm = vm,
                                onBack = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<Route.Templates> {
                            TemplateListScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.Search> {
                            EventSearchScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.CalendarDetail> {
                            CalendarDetailScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.SharingConfig> {
                            SharingConfigScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.ShareManage> {
                            ShareManageScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.CalendarCreator> {
                            CalendarCreatorScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.CalendarAdder> {
                            CalendarAdderScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<Route.Config> {
                            ConfigScreen(
                                vm,
                                onBack = { backStack.removeLastOrNull() },
                                onNav = { backStack.add(it) },
                            )
                        }
                        entry<Route.SetAlarms> {
                            SetAlarmsScreen(onBack = { backStack.removeLastOrNull() })
                        }
                    },
                )
            }
        }
        // コールドスタートでディープリンク起動された場合
        vm?.handleDeepLink(intent?.dataString)
    }

    /** singleTask なので OAuth コールバックは既存インスタンスの onNewIntent に届く */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        vm?.handleDeepLink(intent.dataString)
    }

    /** 個人設定のテーマに合わせてステータスバー/ナビバーを更新する */
    @Composable
    private fun SyncSystemBars(theme: String) {
        val dark = isOrbingDark(theme)
        val colors = orbingPalette(theme)
        SideEffect {
            window.statusBarColor = colors.bg.toArgb()
            window.navigationBarColor = colors.bg.toArgb()
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
}
