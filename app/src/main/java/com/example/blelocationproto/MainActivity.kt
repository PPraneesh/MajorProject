package com.example.blelocationproto

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val mainScope = MainScope()

    private lateinit var locationProvider: LocationProvider
    private lateinit var bleAdvertiser: BleAdvertiser
    private lateinit var bleScanner: BleScanner

    private var advJobKey: Any? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        Logger.log("MainActivity", "Permissions result: $perms")
    }

    private val enableBtLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        Logger.log("MainActivity", "Bluetooth enable activity returned: ${result.resultCode}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        locationProvider = LocationProvider(this.applicationContext)
        bleAdvertiser = BleAdvertiser(this)
        bleScanner = BleScanner(this)

        setContent {
            BleLocationScreen()
        }

        requestNeededPermissions()
        checkAndRequestEnableBluetooth()
    }

    override fun onDestroy() {
        super.onDestroy()
        mainScope.cancel()
    }

    private fun requestNeededPermissions() {
        val perms = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)

        // Bluetooth runtime permissions (Android 12+)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED)
            perms.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)

        if (perms.isNotEmpty()) {
            permissionLauncher.launch(perms.toTypedArray())
        } else {
            Logger.log("MainActivity", "All required permissions already granted.")
        }
    }

    private fun checkAndRequestEnableBluetooth() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null) {
            Logger.log("MainActivity", "Device has no Bluetooth adapter.")
            return
        }
        if (!adapter.isEnabled) {
            Logger.log("MainActivity", "Bluetooth is disabled. Prompting user to enable.")
            val enableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBtLauncher.launch(enableIntent)
        } else {
            Logger.log("MainActivity", "Bluetooth is already enabled.")
        }
    }

    @Composable
    fun BleLocationScreen() {
        var isAdvertising by remember { mutableStateOf(false) }
        var isScanning by remember { mutableStateOf(false) }
        val nearby by bleScanner.nearby.collectAsState()
        val logs by Logger.logs.collectAsState()

        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Text("BLE Location Debug Prototype", style = MaterialTheme.typography.h6)
            Spacer(Modifier.height(8.dp))

            val adapter = BluetoothAdapter.getDefaultAdapter()
            val enabled = adapter?.isEnabled == true
            Text("Bluetooth Enabled: $enabled")

            Row {
                Button(onClick = {
                    if (!isAdvertising) startAdvertising() else stopAdvertising()
                    isAdvertising = !isAdvertising
                }) {
                    Text(if (isAdvertising) "Stop Advertising" else "Start Advertising")
                }

                Spacer(Modifier.width(8.dp))

                Button(onClick = {
                    if (!isScanning) bleScanner.startScan() else bleScanner.stopScan()
                    isScanning = !isScanning
                }) {
                    Text(if (isScanning) "Stop Scan" else "Start Scan")
                }

                Spacer(Modifier.width(8.dp))
                Button(onClick = { Logger.clear() }) { Text("Clear Logs") }
            }

            Spacer(Modifier.height(12.dp))
            Text("Nearby devices: ${nearby.size}", style = MaterialTheme.typography.subtitle1)
            Spacer(Modifier.height(4.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(items = nearby.values.toList()) { item ->
                    Card(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("ID: ${item.id}")
                            Text(String.format("Lat: %.5f", item.lat))
                            Text(String.format("Lon: %.5f", item.lon))
                            Text("RSSI: ${item.rssi}")
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Divider()
            Text("Logs:", style = MaterialTheme.typography.subtitle1)
            Spacer(Modifier.height(4.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(logs) { line ->
                    Text(line, style = MaterialTheme.typography.h5)
                }
            }
        }
    }

    private fun startAdvertising() {
        mainScope.launch {
            // Collect latest location and advertise. This keeps a short subscription.
            locationProvider.locationUpdates(2000L).collectLatest { loc ->
                val payload = PayloadParser.encodeBinary(loc)
                Logger.log("BleAdvertiser", "Payload hex=${PayloadParser.toHex(payload)} len=${payload.size}")
                bleAdvertiser.stopAdvertising()
                bleAdvertiser.startAdvertising(payload)
            }
        }
    }

    private fun stopAdvertising() {
        bleAdvertiser.stopAdvertising()
    }
}
