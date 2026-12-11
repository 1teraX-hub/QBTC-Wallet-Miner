package org.qbtc.app

import android.app.Activity
import android.content.*
import android.os.Bundle
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var rate: TextView
    private lateinit var hashes: TextView
    private lateinit var blocks: TextView
    private lateinit var node: EditText
    private lateinit var walletAddress: TextView
    private lateinit var publicKey: TextView
    private lateinit var walletStatus: TextView
    private lateinit var createWalletButton: Button
    private lateinit var testSignButton: Button
    private lateinit var wallet: QbtcWallet

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == QbtcMiningService.ACTION_STATUS) {
                status.text = if (intent.getBooleanExtra("running", false)) "MINING" else "STOPPED"
                rate.text = "%.1f H/s".format(intent.getDoubleExtra("hashrate", 0.0))
                hashes.text = intent.getLongExtra("hashes", 0).toString()
                blocks.text = intent.getIntExtra("blocks", 0).toString()
            }
        }
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wallet = QbtcWallet(this)
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
            setBackgroundColor(Color.rgb(9,17,29))
        }
        fun label(s: String, size: Float=15f, color: Int=Color.WHITE, bold: Boolean=false) =
            TextView(this).apply {
                text=s; textSize=size; setTextColor(color)
                if(bold)setTypeface(null,Typeface.BOLD)
                setPadding(0,dp(7),0,dp(7))
            }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.qbtc_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(132), dp(132)).apply {
                gravity = android.view.Gravity.CENTER
                bottomMargin = dp(8)
            }
        }
        root.addView(logo)
        root.addView(label("QBTC",32f,Color.WHITE,true))
        root.addView(label("QUANTUM-RESISTANT WALLET + NATIVE MINER",12f,Color.rgb(100,215,170),true))

        root.addView(label("MINING",20f,Color.WHITE,true))
        root.addView(label("Node URL",13f,Color.LTGRAY,true))
        node=EditText(this).apply {
            setText("http://127.0.0.1:8787"); setSingleLine(true)
            setTextColor(Color.WHITE);setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.rgb(24,43,62));setPadding(dp(12),dp(8),dp(12),dp(8))
        }
        root.addView(node)
        status=label("STOPPED",22f,Color.rgb(100,215,170),true);root.addView(status)
        root.addView(label("LIVE HASHRATE",11f,Color.LTGRAY,true))
        rate=label("0.0 H/s",28f,Color.WHITE,true);root.addView(rate)
        root.addView(label("TOTAL HASHES",11f,Color.LTGRAY,true))
        hashes=label("0",18f);root.addView(hashes)
        root.addView(label("ACCEPTED BLOCKS",11f,Color.LTGRAY,true))
        blocks=label("0",18f);root.addView(blocks)
        val start=Button(this).apply{text="START NATIVE MINING"}
        val stop=Button(this).apply{text="STOP MINING"}
        root.addView(start);root.addView(stop)
        start.setOnClickListener {
            val url=node.text.toString().trim().removeSuffix("/")
            val i=Intent(this,QbtcMiningService::class.java).apply {
                action=QbtcMiningService.ACTION_START
                putExtra(QbtcMiningService.EXTRA_NODE_URL,url)
            }
            ContextCompat.startForegroundService(this,i)
        }
        stop.setOnClickListener {
            startService(Intent(this,QbtcMiningService::class.java).setAction(QbtcMiningService.ACTION_STOP))
            status.text="STOPPED"
        }

        root.addView(label("WALLET",22f,Color.WHITE,true))
        root.addView(label("Signature algorithm: ML-DSA-65 (NIST FIPS 204)",13f,Color.rgb(190,205,220)))
        walletStatus=label("No wallet created",13f,Color.rgb(255,205,125),true);root.addView(walletStatus)
        createWalletButton=Button(this).apply{text="CREATE QBTC TEST WALLET"}
        root.addView(createWalletButton)
        root.addView(label("QBTC TEST ADDRESS",11f,Color.LTGRAY,true))
        walletAddress=label("—",12f,Color.rgb(100,215,170));root.addView(walletAddress)
        root.addView(label("ML-DSA-65 PUBLIC KEY (X.509 encoded)",11f,Color.LTGRAY,true))
        publicKey=label("—",10f,Color.rgb(190,205,220));root.addView(publicKey)
        testSignButton=Button(this).apply{text="RUN SIGNATURE SELF-TEST";isEnabled=false}
        root.addView(testSignButton)
        root.addView(label("Security notes",18f,Color.WHITE,true))
        root.addView(label("Private key is encrypted with AES-256-GCM; the AES key is held by Android Keystore. This prototype has no recovery export, no transaction signing/broadcast, no UTXO balance, and no finalized QBTC address format. Do not uninstall the app or clear its data if you want to retain this test key.",12f,Color.rgb(255,205,125)))
        root.addView(label("Testnet only. No monetary value. Do not use for real funds.",12f,Color.LTGRAY))

        createWalletButton.setOnClickListener {
            createWalletButton.isEnabled=false
            walletStatus.text="Generating ML-DSA-65 key pair…"
            Thread {
                try {
                    val info = if (wallet.hasWallet()) wallet.loadWallet() else wallet.createWallet()
                    runOnUiThread {
                        walletAddress.text=info.address
                        publicKey.text=info.publicKeyHex
                        walletStatus.text="Wallet ready · ML-DSA-65"
                        testSignButton.isEnabled=true
                        createWalletButton.text="WALLET ALREADY CREATED"
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        walletStatus.text="Wallet error: ${e.message}"
                        createWalletButton.isEnabled=true
                    }
                }
            }.start()
        }
        testSignButton.setOnClickListener {
            testSignButton.isEnabled=false
            walletStatus.text="Signing and verifying local test message…"
            Thread {
                try {
                    val ok=wallet.signAndVerifyLocalTest("QBTC ML-DSA-65 wallet self-test".toByteArray())
                    runOnUiThread {
                        walletStatus.text=if(ok) "ML-DSA-65 signature verified" else "Signature verification FAILED"
                        testSignButton.isEnabled=true
                    }
                } catch(e:Exception) {
                    runOnUiThread {
                        walletStatus.text="Self-test error: ${e.message}"
                        testSignButton.isEnabled=true
                    }
                }
            }.start()
        }
        if(wallet.hasWallet()) {
            createWalletButton.isEnabled=false
            createWalletButton.text="LOAD EXISTING WALLET"
            Thread {
                try {
                    val info=wallet.loadWallet()
                    runOnUiThread {
                        walletAddress.text=info.address
                        publicKey.text=info.publicKeyHex
                        walletStatus.text="Existing local wallet loaded"
                        testSignButton.isEnabled=true
                    }
                } catch(e:Exception) {
                    runOnUiThread { walletStatus.text="Could not load wallet: ${e.message}" }
                }
            }.start()
        }
        scroll.addView(root);setContentView(scroll)
    }
    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter(QbtcMiningService.ACTION_STATUS),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
    override fun onStop() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        super.onStop()
    }
}
