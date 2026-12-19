# Project architecture

SkillSwap is a local peer-to-peer learning prototype. The browser communicates with a Spring Boot application, which owns authorization, transactions and persistence. Flyway controls the MySQL schema. The diagrams summarize the implemented flows.

## System

```mermaid
flowchart LR
  B[Browser] --> F[React application]
  F --> A[Spring Boot REST API]
  A --> S[Service layer]
  S --> R[Spring Data repositories]
  R --> D[(MySQL 8.4)]
  A --> M[Flyway migrations]
  M --> D
```

## Frontend and backend

```mermaid
flowchart LR
  P[React pages and hooks] --> C[Authentication context]
  P --> X[Axios API clients]
  C --> X
  X -->|JSON, bearer and CSRF headers| K[Controllers and security filters]
  K --> V[Validated DTOs]
  V --> S[Services]
  S --> R[Repositories]
  R --> D[(Database)]
```

## Authentication and refresh

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as API
  participant D as Database
  B->>A: Request CSRF cookie
  B->>A: Login with CSRF header
  A->>D: Verify account and store refresh hash
  A-->>B: Access JWT and HttpOnly refresh cookie
  B->>A: Refresh with cookie and CSRF header
  A->>D: Lock and rotate refresh token
  A-->>B: New access JWT and refresh cookie
```

## Database relationships

```mermaid
erDiagram
  ROLES ||--o{ USERS : assigns
  CATEGORIES ||--o{ SKILLS : groups
  USERS ||--o{ USER_SKILLS : owns
  SKILLS ||--o{ USER_SKILLS : identifies
  USERS ||--o{ EXCHANGE_REQUESTS : participates
  EXCHANGE_REQUESTS ||--o{ LEARNING_SESSIONS : contains
  LEARNING_SESSIONS ||--o{ REVIEWS : qualifies
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o{ REFRESH_TOKENS : owns
```

See the [verified key relationships](DATABASE_ER.md) and [Database](DATABASE.md) for the complete schema and constraints. The compact diagram above shows the principal flows.

## Skill matching

```mermaid
flowchart TD
  A[Read current skills and availability] --> B[Select eligible active candidates]
  B --> C[Load candidate facts in batches]
  C --> D[Score forward and reverse skills, availability, proficiency and reputation]
  D --> E[Rank and paginate]
  E --> F[Return explanations]
```

## Exchange lifecycle

```mermaid
stateDiagram-v2
  [*] --> PENDING
  PENDING --> ACCEPTED
  PENDING --> REJECTED
  PENDING --> CANCELLED
  ACCEPTED --> CANCELLED
  ACCEPTED --> COMPLETED
```

## Session lifecycle

```mermaid
stateDiagram-v2
  [*] --> PROPOSED
  PROPOSED --> CONFIRMED
  PROPOSED --> DECLINED
  PROPOSED --> CANCELLED
  CONFIRMED --> PROPOSED: Replacement proposed
  PROPOSED --> CONFIRMED: Replacement accepted or declined
  CONFIRMED --> CANCELLED
  CONFIRMED --> COMPLETED: Both participants confirm
```

## Reviews and reputation

```mermaid
flowchart LR
  A[Both participants complete session] --> B[Eligible review submission]
  B --> C[Published review]
  C --> D[Rating aggregates]
  C --> E[Withdrawal or moderation]
  E --> D
  D --> F[Profile and matching]
```

## Notifications

```mermaid
flowchart LR
  A[Exchange or session event] --> B[Transactional notification write]
  C[Reminder polling] --> B
  B --> D[(Recipient inbox)]
  D --> E[Read or dismiss]
```

## Administrative moderation

```mermaid
flowchart TD
  A[Confidential report] --> B[Administrator assigns and investigates]
  B --> C[Resolve or dismiss with reason]
  C --> D[Permitted moderation action]
  C --> E[Administrative audit record]
  D --> E
```

## Local Docker deployment

```mermaid
flowchart LR
  B[Loopback browser] --> N[Nginx frontend container]
  N -->|Application network| A[Backend container]
  A -->|Internal database network| M[(MySQL container)]
  M --> V[(Persistent volume)]
```

## Continuous integration

```mermaid
flowchart TD
  A[Push or pull request] --> B[H2 and coverage]
  A --> C[MySQL integration]
  A --> D[Frontend tests, build and audit]
  A --> E[Maven dependency audit]
  A --> F[Compose build and smoke checks]
  B --> G[Reports]
  C --> G
  D --> G
  E --> G
  F --> G
```

The workflow is prepared for GitHub Actions. Its remote execution and container behavior require verification in a suitable environment.
