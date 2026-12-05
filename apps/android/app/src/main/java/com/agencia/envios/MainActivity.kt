package com.agencia.envios

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.agencia.envios.ui.AppNavigation
import com.agencia.envios.ui.theme.AgenciaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AgenciaTheme {
                AppNavigation()
            }
        }
    }
}
