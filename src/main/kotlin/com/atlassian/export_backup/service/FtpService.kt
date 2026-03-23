package com.atlassian.export_backup.service

import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.springframework.stereotype.Service
import java.io.InputStream

@Service
class FtpService {

    fun uploadFile(
        host: String,
        port: Int,
        username: String,
        password: String,
        remotePath: String,
        remoteFilePath: String,
        inputStream: InputStream
    ) {
        val ftpClient = FTPClient()

        try {
            val normalizedHost = host
                .trim()
                .removePrefix("ftp://")
                .removePrefix("FTPS://")
                .removePrefix("http://")
                .removePrefix("https://")
                .trimEnd('/')

            ftpClient.connect(normalizedHost, port)
            ftpClient.login(username, password)

            ftpClient.enterLocalPassiveMode()
            ftpClient.setFileType(FTP.BINARY_FILE_TYPE)

            // remotePath + remoteFilePath preserves the S3 key structure.
            val normalizedRemotePath = remotePath.trim('/')
            val normalizedRemoteFilePath = remoteFilePath.trim('/')
            val combined = listOf(normalizedRemotePath, normalizedRemoteFilePath)
                .filter { it.isNotBlank() }
                .joinToString("/")

            val dirPath = combined.substringBeforeLast("/", missingDelimiterValue = "")
            val fileName = combined.substringAfterLast("/")

            if (dirPath.isNotBlank()) {
                ensureRemoteDirectories(ftpClient, dirPath)
            }

            val success = ftpClient.storeFile(fileName, inputStream)

            if (!success) {
                throw RuntimeException("FTP upload failed: ${ftpClient.replyString}")
            }

        } finally {
            if (ftpClient.isConnected) {
                ftpClient.logout()
                ftpClient.disconnect()
            }
        }
    }

    private fun ensureRemoteDirectories(ftpClient: FTPClient, dirPath: String) {
        // Ensure each segment exists, creating it if needed.
        val parts = dirPath.split('/').filter { it.isNotBlank() }
        for (part in parts) {
            val changed = ftpClient.changeWorkingDirectory(part)
            if (changed) continue

            val made = ftpClient.makeDirectory(part)
            if (!made) {
                // Sometimes mkdir fails if it already exists; try to change again.
                val changedAfter = ftpClient.changeWorkingDirectory(part)
                if (!changedAfter) {
                    throw RuntimeException(
                        "Failed to create/change FTP directory: $part (from $dirPath)"
                    )
                }
            }

            ftpClient.changeWorkingDirectory(part)
        }
    }
}