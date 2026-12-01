package com.personal.audiolibrary

import android.app.Application
import com.personal.audiolibrary.data.AudiobookDatabase
import com.personal.audiolibrary.data.PreferencesStore

class AudiolibraryApp : Application() {
    val database: AudiobookDatabase by lazy { AudiobookDatabase.getInstance(this) }
    val preferences: PreferencesStore by lazy { PreferencesStore(this) }
}
