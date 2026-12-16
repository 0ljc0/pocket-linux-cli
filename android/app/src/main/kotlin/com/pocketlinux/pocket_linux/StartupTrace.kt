package com.pocketlinux.pocket_linux

/** One monotonic clock for the worker and main thread. Only fixed labels, integers
 * and durations are stored. Never pass child output, file names or QR data. */
internal class StartupTrace(
    val id: Long,
    val epoch: Long,
    private val origin: Long,
    private val clock: () -> Long,
    initial: String
) {
    private var scenario = initial
    private val times = linkedMapOf<String, Long>()
    private val tallies = linkedMapOf<String, Int>()
    private var outcome = "pending"
    private var end: Long? = null
    private var opening: Long? = null
    @Synchronized fun scenario(value: String) { scenario = value }
    @Synchronized fun count(name: String) {
        tallies[name] = (tallies[name] ?: 0) + 1
    }
    @Synchronized fun elapsed(label: String, from: Long) {
        val duration = (clock() - from).coerceAtLeast(0L)
        times[label] = (times[label] ?: 0L) + duration
    }
    fun start(): Long = clock()
    fun <T> time(label: String, block: () -> T): T {
        val start = clock()
        try { return block() } finally { elapsed(label, start) }
    }
    @Synchronized fun mark(label: String) {
        if (end != null || label in times) return
        val now = clock()
        if (label=="to_opening") opening=now
        times[label]=(now-origin).coerceAtLeast(0L)
        if (label=="to_chat_frame") opening?.let { times["tui.frame"]=(now-it).coerceAtLeast(0L) }
    }
    @Synchronized fun finish(result: String): Boolean {
        if (end != null) return false
        end = clock()
        outcome = result
        return true
    }
    @Synchronized fun ended() = end != null
    private fun ms(ns: Long): String {
        val us = ns.coerceAtLeast(0L) / 1000
        return (us / 1000).toString() + "." + (us % 1000).toString().padStart(3,'0')
    }
    @Synchronized fun render(): String = buildString {
        append("run=$id scene=$scenario result=$outcome")
        append(" elapsed_ms="+ms((end ?: clock()) - origin))
        append(" proot="+(tallies["spawn"] ?: 0))
        append(" read="+(tallies["read"] ?: 0))
        append(" hit="+(tallies["hit"] ?: 0))
        append(" qr="+(tallies["qr"] ?: 0))
        for ((key, value) in times) append("\n  $key="+ms(value)+" ms")
    }
    companion object {
        fun processClock(): Long = android.os.SystemClock.elapsedRealtimeNanos()
        fun local(): StartupTrace = StartupTrace(0,0,processClock(),::processClock,"probe")
    }
}
