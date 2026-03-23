package com.atlassian.export_backup.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.Executor
import org.springframework.core.task.TaskExecutor

@Configuration
class AsyncExecutorsConfig {

    @Bean("transferJobExecutor")
    fun transferJobExecutor(): TaskExecutor =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = 1
            maxPoolSize = 2
            setQueueCapacity(100)
            setThreadNamePrefix("transfer-job-")
            initialize()
        }

    @Bean("transferUploadExecutor")
    fun transferUploadExecutor(): Executor =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = 4
            maxPoolSize = 8
            setQueueCapacity(1000)
            setThreadNamePrefix("transfer-upload-")
            initialize()
        }
}

