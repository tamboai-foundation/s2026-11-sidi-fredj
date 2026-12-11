package ai.tambo.foundation.ngoma

import ai.tambo.foundation.ngoma.bridge.AccountBridge
import ai.tambo.foundation.ngoma.bridge.AccountBridgeTm
import ai.tambo.foundation.ngoma.bridge.MessagingBridge
import ai.tambo.foundation.ngoma.bridge.MessagingBridgeTm
import ai.tambo.foundation.ngoma.bridge.VideoBridge
import ai.tambo.foundation.ngoma.bridge.VideoBridgeTm
import ai.tambo.foundation.ngoma.ui.NGomaApp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

// Point de bascule mock -> TModeler : remplacer ces trois instances par des implémentations TModeler.
object Bridges {
    val account: AccountBridge = AccountBridgeTm()
    val messaging: MessagingBridge = MessagingBridgeTm()
    val video: VideoBridge = VideoBridgeTm()
}

fun main() {
    NGomaTm.start()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "NGoma",
            icon = painterResource("ngoma.png"),
            state = rememberWindowState(size = DpSize(1100.dp, 720.dp)),
        ) {
            NGomaApp(Bridges.account, Bridges.messaging, Bridges.video)
        }
    }
}
