package com.rjxavier.y2fit

import android.app.Application
import com.rjxavier.y2fit.data.AppDatabase
import com.rjxavier.y2fit.data.Prefs
import com.rjxavier.y2fit.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple service locator: one database, one repository, one prefs store. */
class Y2FitApp : Application() {
    lateinit var repo: Repository
        private set
    lateinit var prefs: Prefs
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.build(this).dao())
        prefs = Prefs(this)
        appScope.launch { repo.seedIfEmpty() }
    }
}
