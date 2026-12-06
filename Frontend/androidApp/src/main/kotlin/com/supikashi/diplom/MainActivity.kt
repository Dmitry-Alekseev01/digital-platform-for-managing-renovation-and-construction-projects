package com.supikashi.diplom

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.supikashi.diplom.app.di.isLocalAuthServerActive
import com.supikashi.diplom.app.navigation.PasswordResetLinks

class MainActivity : ComponentActivity() {
    private val passwordResetLinks = PasswordResetLinks()
    private var waitingForLocalNetworkPermission by mutableStateOf(false)
    private val requestLocalNetworkPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        waitingForLocalNetworkPermission = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) handleLink(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN && isLocalAuthServerActive()) {
            val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                waitingForLocalNetworkPermission = savedInstanceState?.getBoolean(WAITING_FOR_LOCAL_NETWORK_PERMISSION) ?: true
                if (savedInstanceState == null) requestLocalNetworkPermission.launch(permission)
            }
        }

        setContent {
            if (!waitingForLocalNetworkPermission) App(passwordResetLinks)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(WAITING_FOR_LOCAL_NETWORK_PERMISSION, waitingForLocalNetworkPermission)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) {
            intent.dataString?.let(passwordResetLinks::open)
        }
    }

    private companion object {
        const val WAITING_FOR_LOCAL_NETWORK_PERMISSION = "waitingForLocalNetworkPermission"
    }
}

