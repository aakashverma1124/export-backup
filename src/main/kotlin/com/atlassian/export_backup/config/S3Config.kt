package com.atlassian.export_backup.config;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
class S3Config {

    @Value("\${aws.region:ap-south-1}")
    private val awsRegion: String = "ap-south-1";

    @Bean
    fun s3Client(): S3Client {
        return S3Client.builder()
            .region(Region.of(awsRegion))
            .build()
    }
}