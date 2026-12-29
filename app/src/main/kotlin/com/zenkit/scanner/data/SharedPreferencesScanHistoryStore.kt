package com.zenkit.scanner.data

import android.content.Context
import com.zenkit.scanner.domain.ScanHistory
import com.zenkit.scanner.domain.ScanHistoryStore
import com.zenkit.scanner.domain.ScanResult

/** 扫描历史的本机持久化：仅保存在应用私有 SharedPreferences。 */
class SharedPreferencesScanHistoryStore(context: Context) : ScanHistoryStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): List<ScanResult> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return ScanHistory.decode(raw).take(ScanHistory.MAX_ITEMS)
    }

    override fun save(items: List<ScanResult>) {
        prefs.edit()
            .putString(KEY_ITEMS, ScanHistory.encode(items.take(ScanHistory.MAX_ITEMS)))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "scanner_history"
        const val KEY_ITEMS = "items"
    }
}
