package com.nova.assistant.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nova.assistant.NovaApp
import com.nova.assistant.data.CustomCommand
import com.nova.assistant.data.NovaSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val a = app as NovaApp
    val settings: StateFlow<NovaSettings> = a.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, NovaSettings())
    val commands = a.db.commands().all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history = a.db.history().all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun save(s: NovaSettings) { viewModelScope.launch { a.settings.save(s) } }
    fun upsert(c: CustomCommand) { viewModelScope.launch { a.db.commands().upsert(c) } }
    fun delete(c: CustomCommand) { viewModelScope.launch { a.db.commands().delete(c) } }
    fun clearHistory() { viewModelScope.launch { a.db.history().clear() } }
    fun setApiKey(k: String) = a.secure.put("api_key", k.trim())
    fun hasApiKey() = a.secure.has("api_key")
}
