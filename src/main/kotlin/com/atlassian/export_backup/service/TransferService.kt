package com.atlassian.export_backup.service

import com.atlassian.export_backup.model.FtpConfig
import com.atlassian.export_backup.model.JobStatus
import com.atlassian.export_backup.model.TransferJob
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Service
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.Semaphore
import org.springframework.core.task.TaskExecutor
import java.time.Instant

@Service
class TransferService(
    private val s3Client: S3Client,
    private val ftpService: FtpService,
    private val jobRepository: JobRepository,
    @Qualifier("transferJobExecutor") private val jobExecutor: TaskExecutor,
    @Qualifier("transferUploadExecutor") private val uploadExecutor: Executor
) {
    private fun remoteRelativePath(prefix: String, key: String): String {
        // Preserve folder structure relative to the requested prefix.
        return if (prefix.isBlank()) {
            key
        } else {
            if (key.startsWith(prefix)) key.removePrefix(prefix) else key
        }
    }

    private fun markInProgress(jobId: String, totalFiles: Int) {
        jobRepository.update(jobId) {
            it.copy(
                status = JobStatus.IN_PROGRESS,
                totalFiles = totalFiles,
                completedFiles = 0,
                failedFiles = 0,
                errorMessage = null,
                errorAt = null
            )
        }
    }

    private fun markCompleted(jobId: String, completedFiles: Int, failedFiles: Int) {
        jobRepository.update(jobId) {
            it.copy(
                status = if (failedFiles > 0) JobStatus.FAILED else JobStatus.COMPLETED,
                completedFiles = completedFiles,
                failedFiles = failedFiles
            )
        }
    }

    private fun markFailed(jobId: String, message: String) {
        jobRepository.update(jobId) {
            it.copy(
                status = JobStatus.FAILED,
                errorMessage = message,
                errorAt = Instant.now()
            )
        }
    }

    fun startBucketTransfer(
        bucket: String,
        prefix: String,
        ftpConfig: FtpConfig,
        maxParallelUploads: Int = 4
    ): String {
        val jobId = UUID.randomUUID().toString()
        val job = TransferJob(
            jobId = jobId,
            bucket = bucket,
            prefix = prefix,
            ftpConfig = ftpConfig,
            status = JobStatus.CREATED
        )
        jobRepository.create(job)

        jobExecutor.execute {
            runBucketTransfer(jobId, bucket, prefix, ftpConfig, maxParallelUploads)
        }

        return jobId
    }

    fun startObjectTransfer(bucket: String, key: String, ftpConfig: FtpConfig): String {
        val jobId = UUID.randomUUID().toString()
        val job = TransferJob(
            jobId = jobId,
            bucket = bucket,
            prefix = key,
            ftpConfig = ftpConfig,
            status = JobStatus.CREATED,
            totalFiles = 1
        )
        jobRepository.create(job)

        jobExecutor.execute {
            runSingleObjectTransfer(jobId, bucket, key, ftpConfig)
        }

        return jobId
    }

    fun getJob(jobId: String): TransferJob? = jobRepository.get(jobId)

    private fun runSingleObjectTransfer(jobId: String, bucket: String, key: String, ftpConfig: FtpConfig) {
        markInProgress(jobId, totalFiles = 1)
        try {
            transferSingleObject(bucket, key, ftpConfig, remoteRelativePath = key)
            jobRepository.update(jobId) { it.copy(status = JobStatus.COMPLETED, completedFiles = 1, failedFiles = 0) }
        } catch (_: Exception) {
            jobRepository.update(jobId) {
                it.copy(
                    status = JobStatus.FAILED,
                    completedFiles = 0,
                    failedFiles = 1,
                    errorMessage = "Single-object transfer failed",
                    errorAt = Instant.now()
                )
            }
        }
    }

    private fun runBucketTransfer(
        jobId: String,
        bucket: String,
        prefix: String,
        ftpConfig: FtpConfig,
        maxParallelUploads: Int
    ) {
        markInProgress(jobId, totalFiles = 0)

        val semaphore = Semaphore(maxParallelUploads.coerceAtLeast(1))
        val uploadFutures = mutableListOf<CompletableFuture<Void>>()

        var continuationToken: String? = null
        try {
            do {
                val requestBuilder = ListObjectsV2Request.builder()
                    .bucket(bucket)
                    .prefix(prefix)
                if (continuationToken != null) {
                    requestBuilder.continuationToken(continuationToken)
                }

                val response = s3Client.listObjectsV2(requestBuilder.build())

                response.contents()?.forEach { summary ->
                    val key = summary.key()
                    if (key.isNullOrBlank()) return@forEach

                    // In S3, "folders" are simulated; uploading those will usually fail.
                    if (key.endsWith("/")) return@forEach

                    val relative = remoteRelativePath(prefix, key)

                    // Track totals as we discover keys.
                    jobRepository.update(jobId) { it.copy(totalFiles = it.totalFiles + 1) }

                    val future = CompletableFuture.runAsync({
                        semaphore.acquire()
                        try {
                            transferSingleObject(bucket, key, ftpConfig, remoteRelativePath = relative)
                            jobRepository.update(jobId) { it.copy(completedFiles = it.completedFiles + 1) }
                        } catch (e: Exception) {
                            jobRepository.update(jobId) {
                                it.copy(
                                    failedFiles = it.failedFiles + 1,
                                    errorMessage = e.message ?: e.toString(),
                                    errorAt = Instant.now()
                                )
                            }
                        } finally {
                            semaphore.release()
                        }
                    }, uploadExecutor)

                    uploadFutures.add(future)
                }

                continuationToken = response.nextContinuationToken()
            } while (response.isTruncated)

            CompletableFuture.allOf(*uploadFutures.toTypedArray()).join()

            val finalJob = jobRepository.get(jobId) ?: return
            markCompleted(jobId, completedFiles = finalJob.completedFiles, failedFiles = finalJob.failedFiles)
        } catch (e: Exception) {
            markFailed(jobId, message = e.message ?: e.toString())
        }
    }

    private fun transferSingleObject(
        bucket: String,
        key: String,
        ftpConfig: FtpConfig,
        remoteRelativePath: String
    ) {
        val request = GetObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .build()

        // ResponseInputStream is closeable; ensure it's closed after the FTP upload.
        s3Client.getObject(request).use { s3Object ->
            ftpService.uploadFile(
                host = ftpConfig.host,
                port = ftpConfig.port,
                username = ftpConfig.username,
                password = ftpConfig.encryptedPassword,
                remotePath = ftpConfig.remotePath,
                remoteFilePath = remoteRelativePath,
                inputStream = s3Object
            )
        }
    }
}