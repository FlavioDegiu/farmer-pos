package com.farmerpos.app

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.farmerpos.app.printing.TestReceipt
import com.farmerpos.app.printing.transport.TcpPrinterTransport
import java.io.IOException
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor =
        Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val hostInput =
            findViewById<EditText>(R.id.printerHost)

        val printButton =
            findViewById<Button>(R.id.printTestButton)

        val status =
            findViewById<TextView>(R.id.printerStatus)

        printButton.setOnClickListener {

            val host = hostInput.text.toString().trim()

            if (host.isBlank()) {
                hostInput.error =
                    getString(R.string.printer_invalid_host)

                return@setOnClickListener
            }

            printButton.isEnabled = false

            status.setText(R.string.printer_sending)

            executor.execute {

                val message = try {

                    val transport = TcpPrinterTransport(host)

                    transport.send(TestReceipt.build())

                    getString(R.string.printer_sent)

                } catch (error: IOException) {

                    getString(
                        R.string.printer_error,
                        error.message ?: "I/O error"
                    )
                }

                runOnUiThread {

                    if (!isFinishing && !isDestroyed) {
                        status.text = message
                        printButton.isEnabled = true
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
