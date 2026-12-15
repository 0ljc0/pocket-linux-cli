package com.pocketlinux.pocket_linux
internal object Pty {
    const val RUNNING=-1000
    init { System.loadLibrary("pocket_pty") }
    external fun spawn(args: Array<String>, env: Array<String>, cols: Int, rows: Int, discard: Boolean): Long
    external fun receive(fd: Int, data: ByteArray, ms: Int): Int
    external fun send(fd: Int, data: ByteArray, offset: Int): Int
    external fun status(pid: Int): Int
    external fun resize(fd: Int, cols: Int, rows: Int): Boolean
    external fun signalGroup(pid: Int, sig: Int)
    external fun closeMaster(fd: Int)
}
