package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.babudivana.maya.core.MayaContainer
import com.babudivana.maya.core.MayaViewModel
import com.babudivana.maya.core.configureAppCheck
import com.babudivana.maya.ui.navigation.MayaAppRoot

class MainActivity : ComponentActivity() {

    private lateinit var mayaContainer: MayaContainer
    private lateinit var mayaViewModel: MayaViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // Step 2: Enable Edge-to-Edge modern windowing
        enableEdgeToEdge()

        // Step 3: Initialize constructor-injected app container & ViewModel
        mayaContainer = MayaContainer(applicationContext)
        mayaViewModel = ViewModelProvider(
            this,
            MayaViewModel.Factory(mayaContainer)
        )[MayaViewModel::class.java]

        // Step 4: Render Maya Jetpack Compose root
        setContent {
            MayaAppRoot(viewModel = mayaViewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::mayaViewModel.isInitialized) {
            mayaViewModel.refreshSystemStatus()
        }
    }
}
