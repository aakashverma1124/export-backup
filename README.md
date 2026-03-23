### Create Export Job

```
curl --location 'http://localhost:8080/transfer/job' \
--header 'Content-Type: application/json' \
--data-raw '{
    "bucket": "backup-475005409535-us-east-1-an",
    "prefix": "",
    "maxParallelUploads": 4,
    "ftpConfig": {
      "host": "217.21.84.235",
      "port": 21,
      "username": "u225066021",
      "encryptedPassword": "some-password",
      "remotePath": "/export-backup",
      "id": "",
      "tenantId": "",
      "createdAt": "1970-01-01T00:00:00Z"
    }
  }'
```

**Response**

```json
{
  "jobId": "a226c7e4-ce2f-457a-ad1d-f16894effd91",
  "status": "STARTED"
}
```

### Get Job Status

```
curl --location 'http://localhost:8080/transfer/job/a226c7e4-ce2f-457a-ad1d-f16894effd91' \
--header 'Content-Type: application/json'
```

**Response**

```json
{
  "jobId": "a226c7e4-ce2f-457a-ad1d-f16894effd91",
  "bucket": "backup-475005409535-us-east-1-an",
  "prefix": "",
  "ftpConfig": {
    "id": "",
    "tenantId": "",
    "host": "217.21.84.235",
    "port": 21,
    "username": "u225066021",
    "encryptedPassword": "some-password",
    "remotePath": "/export-backup",
    "createdAt": "1970-01-01T00:00:00Z"
  },
  "status": "COMPLETED",
  "totalFiles": 2,
  "completedFiles": 2,
  "failedFiles": 0,
  "errorMessage": null,
  "errorAt": null
}
```
