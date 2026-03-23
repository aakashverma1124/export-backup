package com.atlassian.export_backup.controller

import com.atlassian.export_backup.model.FtpConfig
import com.atlassian.export_backup.service.TransferService
import com.atlassian.export_backup.model.TransferJob
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/transfer")
class TransferController(
    private val transferService: TransferService
) {

    data class StartBucketTransferRequest(
        val bucket: String,
        val prefix: String = "",
        val ftpConfig: FtpConfig,
        val maxParallelUploads: Int = 4
    )

    data class StartObjectTransferRequest(
        val bucket: String,
        val key: String,
        val ftpConfig: FtpConfig
    )

    data class TransferStartResponse(
        val jobId: String,
        val status: String
    )

    @PostMapping("/job")
    fun startBucketTransfer(@RequestBody req: StartBucketTransferRequest): TransferStartResponse {
        val jobId = transferService.startBucketTransfer(
            bucket = req.bucket,
            prefix = req.prefix,
            ftpConfig = req.ftpConfig,
            maxParallelUploads = req.maxParallelUploads
        )
        return TransferStartResponse(jobId = jobId, status = "STARTED")
    }

    @PostMapping("/object")
    fun startObjectTransfer(@RequestBody req: StartObjectTransferRequest): TransferStartResponse {
        val jobId = transferService.startObjectTransfer(
            bucket = req.bucket,
            key = req.key,
            ftpConfig = req.ftpConfig
        )
        return TransferStartResponse(jobId = jobId, status = "STARTED")
    }

    @GetMapping("/job/{jobId}")
    fun getJob(@PathVariable jobId: String): ResponseEntity<TransferJob> {
        val job = transferService.getJob(jobId)
        return if (job != null) ResponseEntity.ok(job) else ResponseEntity.notFound().build()
    }
}