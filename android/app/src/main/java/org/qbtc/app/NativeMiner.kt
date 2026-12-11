package org.qbtc.app

object NativeMiner {
    init { System.loadLibrary("qbtcminer") }
    external fun nativeMine(
        height: Long, previousHash: String, timestamp: Long,
        difficultyBits: Int, coinbaseValue: Long,
        startNonce: Long, maxHashes: Long
    ): String
}
