package com.floatingfriends.service

/** Tiny in-process state holder so the UI can show what the service is doing. */
object ServiceState {
    @Volatile var running: Boolean = false
    @Volatile var paused: Boolean = false
    @Volatile var hidden: Boolean = false
    @Volatile var activeCount: Int = 0

    fun reset() {
        running = false
        paused = false
        hidden = false
        activeCount = 0
    }
}
