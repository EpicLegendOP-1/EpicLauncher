package com.epicstudios.epicclient

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** The one long job that can run at a time (install, download, start), shown on top of the launcher. */
object EpicWork {
    data class State(val title: String, val text: String = "", val progress: Float? = null, val starting: Boolean = false)

    private val _state = MutableStateFlow<State?>(null)
    val state = _state.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)

    /** Something that went wrong, shown until the player closes it. */
    val message = _message.asStateFlow()
    private var job: Job? = null

    fun status(text: String, progress: Float? = null) {
        _state.value = _state.value?.copy(text = text, progress = progress)
    }

    fun show(message: String?) {
        if (message != null) EpicSound.play(EpicSound.Sound.Error)
        _message.value = message
    }

    fun run(scope: CoroutineScope, title: String, starting: Boolean = false, block: suspend () -> Unit) {
        if (_state.value != null) return
        _state.value = State(title, starting = starting)
        job = scope.launch {
            try {
                block()
                if (!starting) EpicSound.play(EpicSound.Sound.Success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("EpicWork", title, e)
                show(readable(e))
            } finally {
                _state.value = null
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    fun readable(e: Throwable): String = when (e) {
        is UnknownHostException, is SocketTimeoutException -> "No connection to the internet. Check your Wi-Fi or mobile data and try again."
        else -> e.message ?: e.toString()
    }
}
