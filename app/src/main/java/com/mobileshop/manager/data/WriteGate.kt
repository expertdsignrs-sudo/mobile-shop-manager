package com.mobileshop.manager.data

/**
 * Decides whether the shop's records may be changed right now. The repository asks before every write, so the rule
 * holds no matter which screen (or future code) calls it. Reading, backing up and exporting are never gated.
 */
fun interface WriteGate {
    fun canWrite(): Boolean

    companion object {
        val OPEN = WriteGate { true }
        const val MESSAGE = "Read-only: your account needs to be signed in. You can still look at your records, make a backup and export reports. Sign in to add or change records."
    }
}
