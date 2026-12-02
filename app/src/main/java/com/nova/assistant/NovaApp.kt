package com.nova.assistant

import android.app.Application
import androidx.room.Room
import com.nova.assistant.core.NovaBrain
import com.nova.assistant.data.NovaDb
import com.nova.assistant.data.SecureStore
import com.nova.assistant.data.SettingsRepo
import com.nova.assistant.robot.RobotLink
import com.nova.assistant.robot.RobotSimulator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NovaApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { SettingsRepo(this) }
    val secure by lazy { SecureStore(this) }
    val db by lazy { Room.databaseBuilder(this, NovaDb::class.java, "nova.db").build() }
    val sim by lazy { RobotSimulator() }
    val link by lazy { RobotLink() }
    val brain by lazy { NovaBrain(this) }

    override fun onCreate() {
        super.onCreate()
        sim.start(appScope)
    }
}
