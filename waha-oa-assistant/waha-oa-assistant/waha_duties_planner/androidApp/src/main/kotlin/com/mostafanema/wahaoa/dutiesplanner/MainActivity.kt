package com.mostafanema.wahaoa.dutiesplanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mostafanema.wahaoa.dutiesplanner.shared.CarDailyPlannerApp
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.createWahaDutiesPlannerDatabase
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.createPlannerSavedValuesStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val savedValuesStore = createPlannerSavedValuesStore(this)
        val database = createWahaDutiesPlannerDatabase(this)
        setContent {
            CarDailyPlannerApp(database = database, savedValuesStore = savedValuesStore)
        }
    }
}
