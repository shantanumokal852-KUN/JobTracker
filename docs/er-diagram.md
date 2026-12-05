# JobTracker Database ER Diagram

```mermaid
erDiagram
    users {
        BIGINT id PK
        VARCHAR full_name
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
        BOOLEAN enabled
        DATETIME created_at
        DATETIME updated_at
    }

    refresh_tokens {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR token UK
        DATETIME expires_at
        BOOLEAN revoked
        DATETIME created_at
    }

    applications {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR company_name
        VARCHAR job_title
        TEXT job_description
        VARCHAR location
        VARCHAR job_type
        VARCHAR work_mode
        VARCHAR salary_range
        VARCHAR job_url
        DATE application_date
        VARCHAR status
        VARCHAR source
        TEXT notes
        DATETIME created_at
        DATETIME updated_at
    }

    interviews {
        BIGINT id PK
        BIGINT application_id FK
        DATETIME interview_date
        VARCHAR interview_type
        INT interview_round
        VARCHAR interviewer_name
        VARCHAR meeting_link
        TEXT notes
        VARCHAR outcome
        DATETIME created_at
        DATETIME updated_at
    }

    goals {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR period_type
        INT target_count
        DATE start_date
        DATE end_date
        VARCHAR title
        DATETIME created_at
        DATETIME updated_at
    }

    follow_ups {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT application_id FK
        DATE follow_up_date
        TEXT notes
        BOOLEAN completed
        DATETIME completed_at
        DATETIME created_at
        DATETIME updated_at
    }

    activity_logs {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT application_id FK
        VARCHAR action_type
        VARCHAR entity_type
        BIGINT entity_id
        VARCHAR description
        DATETIME created_at
    }

    users ||--o{ refresh_tokens : "owns"
    users ||--o{ applications : "submits"
    users ||--o{ goals : "sets"
    users ||--o{ follow_ups : "tracks"
    users ||--o{ activity_logs : "generates"
    applications ||--o{ interviews : "schedules"
    applications ||--o{ follow_ups : "requires"
    applications ||--o{ activity_logs : "logs"
```
