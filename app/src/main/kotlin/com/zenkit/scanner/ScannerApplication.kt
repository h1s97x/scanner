package com.zenkit.scanner

import android.app.Application
import com.zenkit.scanner.data.AppContainer

class ScannerApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
