package com.example.estrella.viewmodel

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.estrella.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class TripViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = EstrellaDatabase.get(app).trips()
    var trips by mutableStateOf<List<TripHistory>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    private var saving = false

    init { load() }

    fun load() {
        error = null
        viewModelScope.launch {
            try {
                dao.initialize()
                dao.observe().collect {
                    trips = it
                    loaded = true
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                loaded = false
                trips = emptyList()
                error = "Could not open trips. Retry to reload your data."
            }
        }
    }

    fun save(change: suspend TripDao.() -> Unit, done: () -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                dao.change()
                done()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = "Could not save. Please try again." }
            finally { saving = false }
        }
    }
}
