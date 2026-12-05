# JobTracker

A full-stack Job Application Management System built with **Java 21**, **Spring Boot 3**, **MySQL**, **Flyway**, **React 18**, **TypeScript**, and **Tailwind CSS**.

## Project Structure

```text
jobtracker/
├── backend/                  # Spring Boot REST API
│   └── src/
│       ├── main/
│       │   ├── java/com/jobtracker/
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   ├── dto/
│       │   │   ├── entity/
│       │   │   ├── exception/
│       │   │   ├── mapper/
│       │   │   ├── repository/
│       │   │   ├── security/
│       │   │   ├── service/
│       │   │   └── util/
│       │   └── resources/
│       │       └── db/migration/
│       └── test/
│           └── java/com/jobtracker/
├── frontend/                 # React + TypeScript + Vite SPA
│   ├── public/
│   └── src/
│       ├── components/
│       ├── context/
│       ├── hooks/
│       ├── pages/
│       ├── services/
│       ├── types/
│       └── utils/
├── docs/                     # Architecture & ER diagrams
├── .env.example              # Environment variable template
└── .gitignore
```

## Development Status

- **Phase 1**: Project structure and environment setup (Complete)
- **Phase 2+**: Backend configuration, database schema, authentication, frontend, testing, and deployment (Upcoming)
