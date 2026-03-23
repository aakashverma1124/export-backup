package com.atlassian.export_backup.service

import com.atlassian.export_backup.model.TransferJob
import java.util.concurrent.ConcurrentHashMap
import org.springframework.stereotype.Repository

interface JobRepository {
    fun create(job: TransferJob): TransferJob
    fun get(jobId: String): TransferJob?
    fun update(jobId: String, transform: (TransferJob) -> TransferJob): TransferJob
}

@Repository
class InMemoryJobRepository : JobRepository {
    private val jobs = ConcurrentHashMap<String, TransferJob>()

    override fun create(job: TransferJob): TransferJob {
        val existing = jobs.putIfAbsent(job.jobId, job)
        require(existing == null) { "Job already exists: ${job.jobId}" }
        return job
    }

    override fun get(jobId: String): TransferJob? = jobs[jobId]

    override fun update(jobId: String, transform: (TransferJob) -> TransferJob): TransferJob {
        return jobs.compute(jobId) { _, existing ->
            existing?.let(transform)
                ?: throw IllegalArgumentException("Job not found: $jobId")
        }!!
    }
}

