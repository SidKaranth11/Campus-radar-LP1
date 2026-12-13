package com.campusassassin.radar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.campusassassin.radar.tracking.Prey
import com.campusassassin.radar.ui.AppRoot
import com.campusassassin.radar.ui.RadarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prey.init(applicationContext)
        setContent {
            RadarTheme {
                AppRoot()
            }
        }
    }
}
