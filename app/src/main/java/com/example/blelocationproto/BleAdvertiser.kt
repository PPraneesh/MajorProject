package com.example.blelocationproto

import android.bluetooth.le.*
import android.content.Context
import android.os.ParcelUuid

class BleAdvertiser(private val context: Context) {
    private val advertiser: BluetoothLeAdvertiser? by lazy {
        android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.bluetoothLeAdvertiser
    }

    private var advertiseCallback: AdvertiseCallback? = null

    fun startAdvertising(payloadBytes: ByteArray) {
        if (advertiser == null) {
            Logger.log("BleAdvertiser", "Bluetooth advertiser not supported on this device.")
            return
        }

        Logger.log("BleAdvertiser", "Starting advertising (${payloadBytes.size} bytes).")

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(false)
            .build()

        val data = AdvertiseData.Builder()
            .addServiceUuid(ParcelUuid(Constants.SERVICE_UUID))
            .addServiceData(ParcelUuid(Constants.SERVICE_UUID), payloadBytes)
            .setIncludeDeviceName(false)
            .build()

        advertiseCallback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                Logger.log("BleAdvertiser", "Advertising started successfully.")
            }

            override fun onStartFailure(errorCode: Int) {
                Logger.log("BleAdvertiser", "Advertising failed: $errorCode")
            }
        }

        try {
            advertiser?.startAdvertising(settings, data, advertiseCallback)
        } catch (e: Exception) {
            Logger.log("BleAdvertiser", "Exception: ${e.localizedMessage}")
        }
    }

    fun stopAdvertising() {
        try {
            advertiser?.stopAdvertising(advertiseCallback)
            Logger.log("BleAdvertiser", "Stopped advertising.")
        } catch (e: Exception) {
            Logger.log("BleAdvertiser", "Error stopping: ${e.localizedMessage}")
        }
    }
}
