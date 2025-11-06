package com.example.blelocationproto

import android.bluetooth.le.*
import android.os.ParcelUuid
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredLocation(
    val id: String,
    val lat: Double,
    val lon: Double,
    val timestamp: Long,
    val rssi: Int
)

class BleScanner(private val context: android.content.Context) {

    private val scanner by lazy {
        android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner
    }

    private val _nearby = MutableStateFlow<Map<String, DiscoveredLocation>>(emptyMap())
    val nearby = _nearby.asStateFlow()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val record = result.scanRecord ?: return
            val data = record.serviceData[ParcelUuid(Constants.SERVICE_UUID)] ?: return

            // Log basic info first
            Logger.log(
                "BleScanner",
                "Packet RSSI=${result.rssi} bytes=${data.size} raw=${Base64.encodeToString(data, Base64.NO_WRAP)}"
            )

            // Decode payload
            val parsed = PayloadParser.parseBinary(data)
            if (parsed == null) {
                Logger.log("BleScanner", "⚠️ Unable to decode payload!")
                return
            }

            // Convert scaled ints to proper coordinates
            val lat = parsed.lat / 1e5
            val lon = parsed.lon / 1e5

            // Save/update in our state map
            val current = _nearby.value.toMutableMap()
            current[parsed.id] = DiscoveredLocation(parsed.id, lat, lon, parsed.timestamp, result.rssi)
            _nearby.value = current

            // Log the readable result
            Logger.log(
                "BleScanner",
                "✅ Received from ${parsed.id} -> Lat: %.5f, Lon: %.5f, RSSI=%d".format(lat, lon, result.rssi)
            )
        }

        override fun onScanFailed(errorCode: Int) {
            Logger.log("BleScanner", "❌ Scan failed: $errorCode")
        }
    }

    fun startScan() {
        Logger.log("BleScanner", "🔍 Starting scan for UUID=${Constants.SERVICE_UUID}")
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(Constants.SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner?.startScan(listOf(filter), settings, scanCallback)
        } catch (e: Exception) {
            Logger.log("BleScanner", "Exception startScan: ${e.localizedMessage}")
        }
    }

    fun stopScan() {
        try {
            scanner?.stopScan(scanCallback)
            Logger.log("BleScanner", "🛑 Stopped scan.")
        } catch (e: Exception) {
            Logger.log("BleScanner", "Exception stopScan: ${e.localizedMessage}")
        }
    }
}
