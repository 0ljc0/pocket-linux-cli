package com.pocketlinux.pocket_linux

/** This receipt caches only two deterministic subprocess results. The caller
 * still hashes the actual files against constants from the signed APK. */
internal object BootPolicy {
    const val SCHEMA = "verify-v2"
    fun scene(repair: Boolean, existing: Boolean, stamp: String?, build: String): String =
        when {
            repair -> "repair"
            !existing && stamp == null -> "first"
            stamp == null || stamp.substringBefore('\n') != build -> "upgrade"
            else -> "cold"
        }

    fun reusable(scene: String, original: String?, expected: String, replaced: Boolean) =
        scene == "cold" && !replaced && original == expected

    enum class Sync { ACCEPT, LOGIN, BUSY, REJECT, WAIT, STATUS }
    // Both "status" and "read --json" select the same profile and call
    // nativeStore.state(). Only an explicit auth failure leads to pairing.
    fun sync(code: Int, diagnostic: String): Sync = when {
        code == 0 -> Sync.ACCEPT
        diagnostic.contains("invalid or unsupported native session") ||
        diagnostic.contains("invalid native state.json") ||
        diagnostic.contains("session may need login again") ||
        diagnostic.contains("not logged in natively") ||
        diagnostic.contains("native account logged out") -> Sync.LOGIN
        diagnostic.contains("reader") || diagnostic.contains("busy") -> Sync.BUSY
        diagnostic.contains("native sync status") -> Sync.REJECT
        diagnostic.contains("profile directory contains a different account type") -> Sync.STATUS
        else -> Sync.WAIT
    }
}
