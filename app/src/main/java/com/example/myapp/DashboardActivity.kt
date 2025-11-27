package com.example.myapp

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.io.OutputStream
import java.util.*

class DashboardActivity : AppCompatActivity() {

    private val ESP_DEVICE_NAME = "Dark_Shift"
    private val MY_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val REQUEST_BLUETOOTH_PERMISSIONS = 1

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null

    private lateinit var btnIgnition: Button
    private lateinit var btnLights: Button
    private lateinit var btnMotor: Button
    private lateinit var btnOthers: Button
    private lateinit var btnConnect: Button
    private lateinit var statusText: TextView

    private var ignitionOn = false
    private var lightsOn = false
    private var othersOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        btnIgnition = findViewById(R.id.btn_ignition)
        btnLights = findViewById(R.id.btn_lights)
        btnMotor = findViewById(R.id.btn_motor)
        btnOthers = findViewById(R.id.btn_others)
        btnConnect = findViewById(R.id.btn_connect)
        statusText = findViewById(R.id.status_text)

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()

        checkBluetoothPermission()

        btnConnect.setOnClickListener {
            autoConnectBluetooth()
        }

        btnIgnition.setOnClickListener {
            ignitionOn = !ignitionOn
            btnIgnition.setBackgroundTintList(
                getColorStateList(
                    if (ignitionOn) android.R.color.holo_red_dark else android.R.color.holo_green_dark
                )
            )
            sendCommand(if (ignitionOn) "IGNITION_ON" else "IGNITION_OFF")

            if (!ignitionOn) {
                lightsOn = false
                btnLights.setBackgroundTintList(getColorStateList(android.R.color.holo_green_dark))
                sendCommand("LIGHTS_OFF")

                othersOn = false
                btnOthers.setBackgroundTintList(getColorStateList(android.R.color.darker_gray))
                btnMotor.setBackgroundTintList(getColorStateList(android.R.color.darker_gray))
                sendCommand("OTHERS_OFF")
            } else {
                btnOthers.setBackgroundTintList(
                    getColorStateList(
                        if (othersOn) android.R.color.holo_red_dark else android.R.color.holo_green_dark
                    )
                )
                btnMotor.setBackgroundTintList(getColorStateList(android.R.color.darker_gray))
            }
        }

        btnLights.setOnClickListener {
            if (!ignitionOn) {
                Toast.makeText(this, "Turn on Ignition First", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lightsOn = !lightsOn
            btnLights.setBackgroundTintList(
                getColorStateList(
                    if (lightsOn) android.R.color.holo_red_dark else android.R.color.holo_green_dark
                )
            )
            sendCommand(if (lightsOn) "LIGHTS_ON" else "LIGHTS_OFF")
        }

        btnMotor.setOnTouchListener { _, event ->
            if (!ignitionOn) {
                Toast.makeText(this, "Turn on Ignition First", Toast.LENGTH_SHORT).show()
                return@setOnTouchListener true
            }

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    btnMotor.setBackgroundTintList(getColorStateList(android.R.color.holo_red_dark))
                    sendCommand("MOTOR_ON")
                }

                MotionEvent.ACTION_UP -> {
                    btnMotor.setBackgroundTintList(getColorStateList(android.R.color.darker_gray))
                    sendCommand("MOTOR_OFF")
                }
            }
            true
        }

        btnOthers.setOnClickListener {
            if (!ignitionOn) {
                Toast.makeText(this, "Turn on Ignition First", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            othersOn = !othersOn
            btnOthers.setBackgroundTintList(
                getColorStateList(
                    if (othersOn) android.R.color.holo_red_dark else android.R.color.holo_green_dark
                )
            )
            sendCommand(if (othersOn) "OTHERS_ON" else "OTHERS_OFF")
        }

        // Initial UI state
        btnIgnition.setBackgroundTintList(getColorStateList(android.R.color.holo_green_dark))
        btnLights.setBackgroundTintList(getColorStateList(android.R.color.holo_green_dark))
        btnMotor.setBackgroundTintList(getColorStateList(android.R.color.darker_gray))
        btnOthers.setBackgroundTintList(getColorStateList(android.R.color.darker_gray))
    }

    private fun hasBluetoothPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkBluetoothPermission() {
        if (!hasBluetoothPermission()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                REQUEST_BLUETOOTH_PERMISSIONS
            )
        } else {
            autoConnectBluetooth()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_BLUETOOTH_PERMISSIONS && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Bluetooth Permission Granted", Toast.LENGTH_SHORT).show()
            autoConnectBluetooth()
        } else {
            Toast.makeText(this, "Bluetooth Permission Denied", Toast.LENGTH_SHORT).show()
        }
    }

    private fun autoConnectBluetooth() {
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth not supported", Toast.LENGTH_SHORT).show()
            return
        }

        if (!bluetoothAdapter!!.isEnabled) {
            Toast.makeText(this, "Please enable Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

        if (!hasBluetoothPermission()) {
            Toast.makeText(this, "Missing Bluetooth Permission", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val pairedDevices = bluetoothAdapter!!.bondedDevices
            for (device in pairedDevices) {
                try {
                    if (device.name == ESP_DEVICE_NAME) {
                        Thread {
                            try {
                                bluetoothSocket =
                                    device.createRfcommSocketToServiceRecord(MY_UUID)
                                bluetoothSocket?.connect()
                                outputStream = bluetoothSocket?.outputStream

                                runOnUiThread {
                                    Toast.makeText(
                                        this,
                                        "Connected to $ESP_DEVICE_NAME",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    statusText.text = "Connected"
                                    statusText.setTextColor(getColor(android.R.color.holo_green_light))
                                }

                            } catch (e: IOException) {
                                e.printStackTrace()
                                runOnUiThread {
                                    Toast.makeText(
                                        this,
                                        "Connection Failed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    statusText.text = "Disconnected"
                                    statusText.setTextColor(getColor(android.R.color.holo_red_light))
                                }
                            }
                        }.start()
                        return
                    }
                } catch (se: SecurityException) {
                    se.printStackTrace()
                    Toast.makeText(this, "Permission error reading device name", Toast.LENGTH_SHORT)
                        .show()
                }
            }

            Toast.makeText(this, "Device not found", Toast.LENGTH_SHORT).show()

        } catch (se: SecurityException) {
            se.printStackTrace()
            Toast.makeText(this, "Permission error accessing paired devices", Toast.LENGTH_SHORT)
                .show()
        }
    }

    private fun sendCommand(command: String) {
        try {
            outputStream?.write((command + "\n").toByteArray())
        } catch (e: IOException) {
            e.printStackTrace()
            Toast.makeText(this, "Send Failed", Toast.LENGTH_SHORT).show()
        }
    }
}
