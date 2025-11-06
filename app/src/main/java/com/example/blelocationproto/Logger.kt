package com.example.blelocationproto

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object Logger {
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs = _logs.asStateFlow()

    fun log(tag: String, message: String) {
        val line = "[${System.currentTimeMillis() % 100000}] $tag: $message"
        Log.d(tag, message)
        val newList = (_logs.value + line).takeLast(500)
        _logs.value = newList
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
