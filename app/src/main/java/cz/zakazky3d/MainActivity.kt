package cz.zakazky3d

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cz.zakazky3d.ui.AppRoot

/** Kam má aplikace přejít na základě příchozího intentu. */
sealed interface NavTarget {
    data class Open(val id: String) : NavTarget
    data class Create(val draft: Order) : NavTarget
}

class MainActivity : ComponentActivity() {
    private var target by mutableStateOf<NavTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) handle(intent)
        setContent { AppRoot(store, target) { target = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val id = intent.getStringExtra(Reminders.EXTRA_ORDER)
        val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
        target = when {
            intent.action == Intent.ACTION_SEND && !shared.isNullOrBlank() ->
                NavTarget.Create(orderFromShared(shared.take(5000), intent.getStringExtra(Intent.EXTRA_SUBJECT)))
            id != null -> NavTarget.Open(id)
            else -> null
        }
    }
}
