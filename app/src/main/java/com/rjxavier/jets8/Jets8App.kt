package com.rjxavier.jets8

import android.app.Application
import com.rjxavier.jets8.data.AppDatabase
import com.rjxavier.jets8.data.Prefs
import com.rjxavier.jets8.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple service locator: one database, one repository, one prefs store. */
class Jets8App : Application() {
    lateinit var repo: Repository
        private set
    lateinit var prefs: Prefs
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.build(this))
        prefs = Prefs(this)
        com.rjxavier.jets8.ui.components.Wall.init(this)
        com.rjxavier.jets8.ui.components.Hints.bind(prefs.hintsDone, prefs::setHintsDone)
        appScope.launch { repo.seedIfEmpty() }
    }
}
