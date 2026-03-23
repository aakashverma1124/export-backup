package com.atlassian.export_backup.model

import java.time.Instant

data class FtpConfig(
    // Optional identifiers (useful if you later store configs in a DB).
    val id: String = "",
    val tenantId: String = "",

    // FTP connection details.
    val host: String = "",
    val port: Int = 21,
    val username: String = "",

    // For now we treat this as plain text (you can replace with real decryption later).
    val encryptedPassword: String = "",
    val remotePath: String = "",

    val createdAt: Instant = Instant.EPOCH
)