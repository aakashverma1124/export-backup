package com.atlassian.export_backup

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class ExportBackupApplication

fun main(args: Array<String>) {
	runApplication<ExportBackupApplication>(*args)
}
