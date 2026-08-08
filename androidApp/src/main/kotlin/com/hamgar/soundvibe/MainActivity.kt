package com.hamgar.soundvibe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hamgar.soundvibe.core.permissions.PermissionController
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Registering the permission-result launcher must happen before this activity
        // reaches STARTED, so PermissionController is built here and handed to Koin
        // rather than resolved as a static dependency.
        val permissionController = PermissionController(this)
        loadKoinModules(module { single { permissionController } })

        setContent {
            App()
        }
    }
}
