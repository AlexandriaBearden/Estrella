package com.example.estrella.viewmodel

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.estrella.data.ExchangeRateRepository
import com.example.estrella.domain.Rates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ConverterViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = ExchangeRateRepository(app)
    val preferredFrom get() = repository.preferredFrom
    val preferredTo get() = repository.preferredTo
    fun rememberPair(from: String, to: String) = repository.rememberPair(from, to)

    var rates by mutableStateOf<Rates?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshFailed by mutableStateOf(false)
        private set

    init { refresh() }

    fun refresh() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            try {
                if (rates == null) rates = repository.cached()
                rates = repository.fetch()
                refreshFailed = false
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { refreshFailed = true }
            finally { loading = false }
        }
    }
}
