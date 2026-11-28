package com.rjxavier.repcore

import android.app.Application
import com.rjxavier.repcore.data.AppDatabase
import com.rjxavier.repcore.data.Prefs
import com.rjxavier.repcore.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple service locator: one database, one repository, one prefs store. */
class RepApp : Application() {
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
