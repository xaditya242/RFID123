package com.aditya.rfidduplicator

import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var nfcAdapter: NfcAdapter? = null
    private var pendingIntent: PendingIntent? = null
    private var intentFiltersArray: Array<IntentFilter>? = null
    private var techListsArray: Array<Array<String>>? = null

    private var isReadingMode = true
    private var cardData: ByteArray? = null
    private var cardType: String = ""

    // UI Components
    private lateinit var cardStatusIcon: ImageView
    private lateinit var tvStatus: TextView
    private lateinit var tvInstruction: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvProgress: TextView
    private lateinit var cardInfoContainer: LinearLayout
    private lateinit var tvCardInfo: TextView
    private lateinit var btnSwitchMode: Button
    private lateinit var btnClearData: Button
    private lateinit var btnSettings: Button

    companion object {
        private const val TAG = "NFCDuplicator"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Setup ActionBar
        supportActionBar?.title = "NFC Card Duplicator"
        supportActionBar?.elevation = 8f

        initializeViews()
        initializeNFC()
        setupUI()
    }

    private fun initializeViews() {
        cardStatusIcon = findViewById(R.id.cardStatusIcon)
        tvStatus = findViewById(R.id.tvStatus)
        tvInstruction = findViewById(R.id.tvInstruction)
        progressBar = findViewById(R.id.progressBar)
        tvProgress = findViewById(R.id.tvProgress)
        cardInfoContainer = findViewById(R.id.cardInfoContainer)
        tvCardInfo = findViewById(R.id.tvCardInfo)
        btnSwitchMode = findViewById(R.id.btnSwitchMode)
        btnClearData = findViewById(R.id.btnClearData)
        btnSettings = findViewById(R.id.btnSettings)
    }

    private fun initializeNFC() {
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)

        if (nfcAdapter == null) {
            Toast.makeText(this, getString(R.string.toast_nfc_not_supported), Toast.LENGTH_LONG).show()
            finish()
            return
        }

        if (nfcAdapter?.isEnabled == false) {
            Toast.makeText(this, getString(R.string.toast_nfc_disabled), Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
        }

        // Setup PendingIntent
        pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_MUTABLE
        )

        // Setup IntentFilters
        val ndef = IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED)
        val tech = IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED)
        val tag = IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)

        intentFiltersArray = arrayOf(ndef, tech, tag)

        // Setup TechLists
        techListsArray = arrayOf(
            arrayOf(MifareClassic::class.java.name),
            arrayOf(Ndef::class.java.name),
            arrayOf(NdefFormatable::class.java.name)
        )
    }

    private fun setupUI() {
        updateUI()

        btnSwitchMode.setOnClickListener {
            switchMode()
        }

        btnClearData.setOnClickListener {
            clearData()
        }

        btnSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
        }
    }

    private fun updateUI() {
        if (isReadingMode) {
            // Reading Mode UI
            cardStatusIcon.setImageDrawable(
                ContextCompat.getDrawable(this, R.drawable.ic_nfc_read)
            )
            tvStatus.text = getString(R.string.mode_read)
            tvInstruction.text = getString(R.string.instruction_read)
            btnSwitchMode.text = getString(R.string.btn_switch_to_write)

            // Update progress
            if (cardData != null) {
                progressBar.progress = 50
                tvProgress.text = getString(R.string.progress_data_stored)
                btnSwitchMode.isEnabled = true
            } else {
                progressBar.progress = 0
                tvProgress.text = getString(R.string.progress_no_data)
                btnSwitchMode.isEnabled = false
            }
        } else {
            // Writing Mode UI
            cardStatusIcon.setImageDrawable(
                ContextCompat.getDrawable(this, R.drawable.ic_nfc_write)
            )
            tvStatus.text = getString(R.string.mode_write)
            tvInstruction.text = getString(R.string.instruction_write)
            btnSwitchMode.text = getString(R.string.btn_switch_to_read)
            btnSwitchMode.isEnabled = true

            if (cardData != null) {
                progressBar.progress = 75
                tvProgress.text = getString(R.string.progress_ready_write)
            }
        }

        // Update card info
        if (cardData != null) {
            tvCardInfo.text = getString(R.string.card_info_format, cardType, cardData!!.size)
            cardInfoContainer.background = ContextCompat.getDrawable(this, R.drawable.card_success_bg)
        } else {
            tvCardInfo.text = getString(R.string.card_info_empty)
            cardInfoContainer.background = ContextCompat.getDrawable(this, R.drawable.card_default_bg)
        }

        btnClearData.isEnabled = cardData != null
    }

    private fun switchMode() {
        isReadingMode = !isReadingMode
        updateUI()

        val message = if (isReadingMode) {
            getString(R.string.toast_switch_to_read)
        } else {
            getString(R.string.toast_switch_to_write)
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun clearData() {
        cardData = null
        cardType = ""
        isReadingMode = true
        updateUI()
        Toast.makeText(this, getString(R.string.toast_data_cleared), Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.enableForegroundDispatch(this, pendingIntent, intentFiltersArray, techListsArray)
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        if (NfcAdapter.ACTION_TAG_DISCOVERED == intent.action ||
            NfcAdapter.ACTION_TECH_DISCOVERED == intent.action ||
            NfcAdapter.ACTION_NDEF_DISCOVERED == intent.action) {

            val tag = intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG)
            tag?.let { handleNfcTag(it) }
        }
    }

    private fun handleNfcTag(tag: Tag) {
        if (isReadingMode) {
            readCard(tag)
        } else {
            writeCard(tag)
        }
    }

    private fun readCard(tag: Tag) {
        try {
            // Get card information
            val techList = tag.techList
            cardType = when {
                techList.contains("android.nfc.tech.MifareClassic") -> "Mifare Classic"
                techList.contains("android.nfc.tech.MifareUltralight") -> "Mifare Ultralight"
                techList.contains("android.nfc.tech.Ndef") -> "NDEF"
                techList.contains("android.nfc.tech.IsoDep") -> "ISO-DEP"
                else -> "Unknown (${techList.firstOrNull() ?: "N/A"})"
            }

            // For demonstration, we'll simulate reading card data
            // In real implementation, you'd read actual card data based on card type
            val cardId = tag.id
            val simulatedData = "CARD_DATA_${System.currentTimeMillis()}".toByteArray()
            cardData = cardId + simulatedData

            runOnUiThread {
                progressBar.progress = 100
                tvProgress.text = getString(R.string.progress_card_read)
                updateUI()

                Toast.makeText(
                    this,
                    getString(R.string.toast_card_read_success, cardData!!.size),
                    Toast.LENGTH_LONG
                ).show()
            }

            Log.d(TAG, "Card read successfully. Type: $cardType, Size: ${cardData!!.size}")

        } catch (e: Exception) {
            runOnUiThread {
                Toast.makeText(
                    this,
                    getString(R.string.toast_read_error, e.message ?: "Unknown error"),
                    Toast.LENGTH_LONG
                ).show()
            }
            Log.e(TAG, "Error reading card", e)
        }
    }

    private fun writeCard(tag: Tag) {
        if (cardData == null) {
            Toast.makeText(this, getString(R.string.toast_no_data_to_write), Toast.LENGTH_SHORT).show()
            return
        }

        try {
            // Simulate writing card data
            // In real implementation, you'd write actual card data based on card type
            // This is where you would implement the actual writing logic

            // Simulate some processing time
            Thread.sleep(1000)

            runOnUiThread {
                progressBar.progress = 100
                tvProgress.text = getString(R.string.progress_card_written)

                Toast.makeText(this, getString(R.string.toast_card_duplicated), Toast.LENGTH_LONG).show()

                // Reset after successful write
                clearData()
            }

            Log.d(TAG, "Card written successfully")

        } catch (e: Exception) {
            runOnUiThread {
                Toast.makeText(
                    this,
                    getString(R.string.toast_write_error, e.message ?: "Unknown error"),
                    Toast.LENGTH_LONG
                ).show()
            }
            Log.e(TAG, "Error writing card", e)
        }
    }
}