package com.navhud.bridge

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.UUID

/** BLE 连接大屏: 扫描目标名 -> 连接 -> 发现服务 -> 写特征; 断线自动重连, 连上补发最后一帧 */
class BleBridgeManager(private val context: Context) {

    interface Listener {
        fun onState(connected: Boolean, msg: String)
    }

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter = bluetoothManager.adapter

    private var gatt: BluetoothGatt? = null
    private var characteristic: BluetoothGattCharacteristic? = null
    private var leScanner: android.bluetooth.le.BluetoothLeScanner? = null
    private var listener: Listener? = null
    private var lastFrame: ByteArray? = null

    fun setListener(l: Listener) { listener = l }

    fun start() {
        if (!hasBlePermission()) {
            listener?.onState(false, "缺少 BLE 权限")
            return
        }
        scan()
    }

    fun stop() {
        gatt?.close()
        gatt = null
        characteristic = null
    }

    @SuppressLint("MissingPermission")
    private fun scan() {
        leScanner = adapter.bluetoothLeScanner ?: return
        val filters = listOf(
            ScanFilter.Builder().setDeviceName(Config.DEVICE_NAME).build()
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        leScanner?.startScan(filters, settings, scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            if (device.name != Config.DEVICE_NAME) return
            leScanner?.stopScan(this)
            connect(device)
        }
    }

    @SuppressLint("MissingPermission")
    private fun connect(device: BluetoothDevice) {
        gatt = device.connectGatt(context, false, gattCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    characteristic = null
                    gatt = null
                    listener?.onState(false, "已断开, 重连中")
                    scan()
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val svc = g.getService(UUID.fromString(Config.SERVICE_UUID)) ?: return
            characteristic = svc.getCharacteristic(UUID.fromString(Config.CHAR_UUID))
            listener?.onState(true, "已连接大屏")
            lastFrame?.let { send(it) }
        }
    }

    @SuppressLint("MissingPermission")
    fun send(frame: ByteArray) {
        lastFrame = frame
        val ch = characteristic ?: return
        ch.value = frame
        gatt?.writeCharacteristic(ch)
    }

    private fun hasBlePermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            Manifest.permission.BLUETOOTH_CONNECT
        else
            Manifest.permission.ACCESS_FINE_LOCATION
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }
}
