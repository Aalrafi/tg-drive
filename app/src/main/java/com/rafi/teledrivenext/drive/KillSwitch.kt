package com.rafi.teledrivenext.drive

/**
 * Kill-switch gating (0.9.7): deleting every TG Drive file requires BOTH
 * lock authentication (fingerprint or app PIN; a PIN must be set first)
 * AND typing DELETE exactly. Pure logic so it is unit-testable and the
 * final button can never enable on one factor alone.
 */
data class KillSwitchGate(
    val hasPin: Boolean = false,
    val authenticated: Boolean = false,
    val typedText: String = "",
) {
    val typedDelete: Boolean get() = typedText == "DELETE"
    val canDelete: Boolean get() = hasPin && authenticated && typedDelete
}
