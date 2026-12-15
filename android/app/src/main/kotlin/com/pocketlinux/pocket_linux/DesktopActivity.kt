package com.pocketlinux.pocket_linux

import android.app.Activity
import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.Color
import android.view.MotionEvent
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class DesktopActivity : Activity() {
    private val socket = Socket()
    private val inputWorker = Executors.newSingleThreadExecutor()
    @Volatile private var output: DataOutputStream? = null
    @Volatile private var closing = false
    private lateinit var screen: ImageView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val password = UbuntuRuntime.viewerPassword() ?: run { finish(); return }
        status = TextView(this).apply { text = "正在连接 Ubuntu 图形界面…" }
        screen = ImageView(this).apply {
            setBackgroundColor(Color.BLACK)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnTouchListener { _, event -> pointer(event) }
        }
        val entry = EditText(this).apply {
            hint = "输入文字"
            setSingleLine()
        }
        val keys = LinearLayout(this).apply {
            addView(entry, LinearLayout.LayoutParams(0, -2, 1f))
            addView(Button(context).apply {
                text = "输入"
                setOnClickListener {
                    val symbols = entry.text.toString().codePoints().toArray()
                    transmit {
                        for (symbol in symbols) key(if (symbol in 32..255) symbol else symbol or 0x01000000)
                    }
                    entry.text.clear()
                }
            })
            addView(Button(context).apply {
                text = "回车"
                setOnClickListener { transmit { key(0xff0d) } }
            })
            addView(Button(context).apply {
                text = "退格"
                setOnClickListener { transmit { key(0xff08) } }
            })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(status)
            addView(screen, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(keys)
        })
        Thread({
            try {
                connect(password)
            } catch (error: Exception) {
                if (!closing) runOnUiThread { status.text = "图形连接结束：${error.message ?: "连接断开"}" }
            } finally {
                output = null
                socket.close()
            }
        }, "desktop-rfb").start()
    }

    private fun connect(password: String) {
        socket.connect(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 5901), 4000)
        socket.tcpNoDelay = true
        socket.soTimeout = 8000
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val writer = DataOutputStream(socket.getOutputStream())
        check(String(input.bytes(12), Charsets.US_ASCII) == "RFB 003.008\n") { "VNC 协议版本不匹配" }
        writer.writeBytes("RFB 003.008\n")
        check(input.bytes(input.readUnsignedByte()).contains(2.toByte())) { "VNC 服务没有提供密码认证" }
        writer.writeByte(2)
        val challenge = input.bytes(16)
        val key = password.toByteArray(Charsets.US_ASCII).copyOf(8)
        for (index in key.indices) key[index] = (Integer.reverse(key[index].toInt() and 255) ushr 24).toByte()
        val cipher = Cipher.getInstance("DES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "DES"))
        writer.write(cipher.doFinal(challenge))
        check(input.readInt() == 0) { "VNC 密码认证失败" }
        writer.writeByte(1)
        val width = input.readUnsignedShort()
        val height = input.readUnsignedShort()
        check(width in 1..1920 && height in 1..1200) { "图形分辨率超出支持范围" }
        input.bytes(16)
        val nameSize = input.readInt()
        check(nameSize in 0..4096)
        input.bytes(nameSize)
        // 32-bit little-endian true color, with raw framebuffer rectangles.
        writer.write(byteArrayOf(0, 0, 0, 0, 32, 24, 0, 1, 0, -1, 0, -1, 0, -1, 16, 8, 0, 0, 0, 0))
        writer.write(byteArrayOf(2, 0, 0, 1, 0, 0, 0, 0))
        val pixels = IntArray(width * height)
        output = writer
        socket.soTimeout = 0
        runOnUiThread { status.text = "Ubuntu 图形界面 · 首次打开微信需要联网安装" }
        var incremental = false
        while (!closing) {
            synchronized(writer) {
                writer.writeByte(3)
                writer.writeByte(if (incremental) 1 else 0)
                writer.writeInt(0)
                writer.writeShort(width)
                writer.writeShort(height)
            }
            while (true) {
                when (input.readUnsignedByte()) {
                    0 -> break
                    2 -> Unit
                    3 -> {
                        input.bytes(3)
                        val length = input.readInt()
                        check(length in 0..1_048_576)
                        input.bytes(length)
                    }
                    else -> error("收到不支持的 VNC 消息")
                }
            }
            input.readByte()
            repeat(input.readUnsignedShort()) {
                val x = input.readUnsignedShort()
                val y = input.readUnsignedShort()
                val rectWidth = input.readUnsignedShort()
                val rectHeight = input.readUnsignedShort()
                check(input.readInt() == 0 && x + rectWidth <= width && y + rectHeight <= height)
                val row = ByteArray(rectWidth * 4)
                for (line in y until y + rectHeight) {
                    input.readFully(row)
                    for (column in 0 until rectWidth) {
                        val offset = column * 4
                        pixels[line * width + x + column] = Color.rgb(
                            row[offset + 2].toInt() and 255, row[offset + 1].toInt() and 255,
                            row[offset].toInt() and 255,
                        )
                    }
                }
            }
            val frame = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
            runOnUiThread { if (!closing) screen.setImageBitmap(frame) }
            incremental = true
        }
    }

    private fun pointer(event: MotionEvent): Boolean {
        val drawable = screen.drawable ?: return false
        val inverse = android.graphics.Matrix()
        if (!screen.imageMatrix.invert(inverse)) return false
        val point = floatArrayOf(event.x, event.y)
        inverse.mapPoints(point)
        val x = point[0].toInt().coerceIn(0, drawable.intrinsicWidth - 1)
        val y = point[1].toInt().coerceIn(0, drawable.intrinsicHeight - 1)
        val down = event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE
        transmit {
            writeByte(5)
            writeByte(if (down) 1 else 0)
            writeShort(x)
            writeShort(y)
        }
        return true
    }

    private fun transmit(send: DataOutputStream.() -> Unit) {
        val writer = output ?: return
        inputWorker.execute {
            try {
                synchronized(writer) { writer.send() }
            } catch (_: java.io.IOException) {
                socket.close()
            }
        }
    }

    private fun DataOutputStream.key(symbol: Int) {
        for (pressed in listOf(1, 0)) {
            writeByte(4)
            writeByte(pressed)
            writeShort(0)
            writeInt(symbol)
        }
    }

    private fun DataInputStream.bytes(length: Int) = ByteArray(length).also { readFully(it) }

    override fun onDestroy() {
        closing = true
        socket.close()
        inputWorker.shutdownNow()
        super.onDestroy()
    }
}
