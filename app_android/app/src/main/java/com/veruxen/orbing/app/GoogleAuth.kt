package com.veruxen.orbing.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * ネイティブ Google Sign-In を開始するラムダを返す.
 * アカウント選択や認可が必要な場合は Identity AuthorizationClient の UI を
 * IntentSender 経由で起動し, 結果の serverAuthCode は VM が BFF /login/android
 * でセッションに交換する
 */
@Composable
fun rememberGoogleLogin(vm: MainViewModel): () -> Unit {
    val context = LocalContext.current
    val launcherRef = remember { mutableStateOf<ActivityResultLauncher<IntentSenderRequest>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        vm.handleAuthIntent(result.data) { sender ->
            launcherRef.value?.launch(IntentSenderRequest.Builder(sender).build())
        }
    }
    launcherRef.value = launcher
    return {
        vm.startGoogleAuth(context) { sender ->
            launcher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }
}
