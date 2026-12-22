package com.example.data

import android.content.Context
import com.example.core.SlidingWindowRateLimiter

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferencesRepository = PreferencesRepository(appContext)
    val rateLimiter = SlidingWindowRateLimiter(maxRequestsPerMinute = 30)
    val healthMonitor = HealthMonitor(appContext, rateLimiter)
    val mediaAnalyzer = MediaAnalyzer(rateLimiter, database.errorLogDao())
    val downloadEngine = DownloadEngine(
        context = appContext,
        downloadDao = database.downloadDao(),
        errorLogDao = database.errorLogDao(),
        rateLimiter = rateLimiter,
        healthMonitor = healthMonitor
    )
    val aiSupportRepository = AiSupportRepository(database.chatMessageDao())
    val googleAccountManager = GoogleAccountManager(appContext)
}
