package com.atlassian.export_backup.model

import java.time.Instant

data class TransferJob(
    val jobId: String,
    val bucket: String,
    val prefix: String,
    val ftpConfig: FtpConfig,
    val status: JobStatus,
    val totalFiles: Int = 0,
    val completedFiles: Int = 0,
    val failedFiles: Int = 0,

    // When a job fails, store the last error message so callers can diagnose.
    val errorMessage: String? = null,
    val errorAt: Instant? = null
)

enum class JobStatus {
    CREATED, IN_PROGRESS, COMPLETED, FAILED
}