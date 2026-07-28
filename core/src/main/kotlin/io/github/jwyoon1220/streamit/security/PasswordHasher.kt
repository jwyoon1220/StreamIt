package io.github.jwyoon1220.streamit.security

import at.favre.lib.crypto.bcrypt.BCrypt

object PasswordHasher {
    // cost 12 ≈ ~250ms on modern hardware — balanced between security and UX
    private const val COST = 12
    private val hasher = BCrypt.withDefaults()
    private val verifier = BCrypt.verifyer()

    fun hash(password: String): String =
        hasher.hashToString(COST, password.toCharArray())

    fun verify(password: String, hash: String): Boolean =
        verifier.verify(password.toCharArray(), hash).verified
}
