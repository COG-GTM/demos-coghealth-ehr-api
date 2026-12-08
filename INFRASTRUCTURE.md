# CogHealth EHR Infrastructure

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                                 CLIENTS                                          │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐                  │
│  │  Web Browser    │  │  Mobile App     │  │  HL7 Interface  │                  │
│  │  (React)        │  │  (Future)       │  │  (Mirth)        │                  │
│  └────────┬────────┘  └────────┬────────┘  └────────┬────────┘                  │
└───────────┼─────────────────────┼─────────────────────┼──────────────────────────┘
            │                     │                     │
            ▼                     ▼                     ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              API GATEWAY                                         │
│                         (Spring Boot :8080)                                      │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │  Authentication │ Rate Limiting │ Request Logging │ CORS │ Routing     │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────────────────────────────┘
            │
            ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           IDENTITY & ACCESS                                      │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                    Keycloak (:8180)                                      │    │
│  │  • OAuth 2.0 / OpenID Connect                                           │    │
│  │  • Role-Based Access Control (RBAC)                                     │    │
│  │  • Multi-Factor Authentication                                          │    │
│  │  • Session Management                                                   │    │
│  │  • Audit Logging                                                        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                  │
│  Roles: physician | nurse | medical_assistant | front_desk | billing | admin    │
└─────────────────────────────────────────────────────────────────────────────────┘
            │
            ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          APPLICATION SERVICES                                    │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌──────────────┐           │
│  │   Patient    │ │   Clinical   │ │  Medication  │ │   Billing    │           │
│  │   Service    │ │   Service    │ │   Service    │ │   Service    │           │
│  └──────────────┘ └──────────────┘ └──────────────┘ └──────────────┘           │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌──────────────┐           │
│  │  Scheduling  │ │   Chronic    │ │   Audit      │ │  Reporting   │           │
│  │   Service    │ │   Care Svc   │ │   Service    │ │   Service    │           │
│  └──────────────┘ └──────────────┘ └──────────────┘ └──────────────┘           │
└─────────────────────────────────────────────────────────────────────────────────┘
            │
            ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                            DATA LAYER                                            │
│                                                                                  │
│  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐              │
│  │   PostgreSQL     │  │     Redis        │  │  Elasticsearch   │              │
│  │   (:5432)        │  │    (:6379)       │  │    (:9200)       │              │
│  │                  │  │                  │  │                  │              │
│  │  • Patient data  │  │  • Session cache │  │  • Audit logs    │              │
│  │  • Clinical data │  │  • API cache     │  │  • Search index  │              │
│  │  • Orders        │  │  • Rate limiting │  │  • Analytics     │              │
│  │  • Audit trail   │  │                  │  │                  │              │
│  └──────────────────┘  └──────────────────┘  └──────────────────┘              │
└─────────────────────────────────────────────────────────────────────────────────┘
            │
            ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                         INTEGRATION LAYER                                        │
│                                                                                  │
│  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐              │
│  │    RabbitMQ      │  │    HAPI FHIR     │  │    Kibana        │              │
│  │   (:5672/15672)  │  │    (:8090)       │  │    (:5601)       │              │
│  │                  │  │                  │  │                  │              │
│  │  • HL7 messages  │  │  • FHIR R4 API   │  │  • Log viewer    │              │
│  │  • Async tasks   │  │  • Interop       │  │  • Dashboards    │              │
│  │  • Notifications │  │  • Data exchange │  │  • Audit review  │              │
│  └──────────────────┘  └──────────────────┘  └──────────────────┘              │
└─────────────────────────────────────────────────────────────────────────────────┘
```

## Quick Start

Requires Docker with Compose v2 (`docker compose`) and the JDK/Maven from the README. Keycloak creates its tables in the same `coghealth` database, so on an empty database (first run, or after `down -v`) run the API's migrations before starting Keycloak; otherwise Flyway skips the first migration and the API fails to start.

```bash
# Empty database only: start PostgreSQL and Redis, then run the API (stop any other API run on :8080 first)
docker compose up -d --wait postgres redis
DB_URL=jdbc:postgresql://localhost:5432/coghealth DB_USERNAME=coghealth \
  DB_PASSWORD=coghealth_dev_2024 mvn spring-boot:run
# Once it logs "Started MedchartEhrApplication", leave it running and use another terminal.
# Compose has no API service; start the API later with this same command.

# Start all infrastructure
docker compose up -d

# Stop everything (Ctrl+C the API first)
docker compose down

# Stop and remove all data (Ctrl+C the API first)
docker compose down -v
```

`docker compose up -d` returns before Keycloak, RabbitMQ and Kibana answer HTTP; give them a minute or two before using the URLs below.

`./start-infrastructure.sh` replaces `docker compose up -d` (not the empty-database step, which you still run first; it runs `down` before `up`, so stop the API first) but calls the v1 `docker-compose` command, which a Compose v2 install (for example Ubuntu's `docker-compose-v2` package) does not provide, so it stops with `docker-compose: command not found`. Where `docker-compose` exists, the script also waits for HAPI FHIR, which is commented out in `docker-compose.yml`, so it never finishes: press Ctrl+C once Elasticsearch shows ✅.

## Service URLs

| Service | URL | Credentials |
|---------|-----|-------------|
| PostgreSQL | `localhost:5432` | `coghealth` / `coghealth_dev_2024` |
| Redis | `localhost:6379` | No auth (dev mode) |
| Keycloak Admin | http://localhost:8180 | `admin` / `admin` |
| RabbitMQ Management | http://localhost:15672 | `coghealth` / `coghealth_dev_2024` |
| Elasticsearch | http://localhost:9200 | No auth (dev mode) |
| Kibana | http://localhost:5601 | No auth (dev mode) |
| HAPI FHIR | http://localhost:8090/fhir | Not started: commented out in `docker-compose.yml` (needs Docker Hub authentication) |

## Demo Users

All users have password: `demo123` (except admin: `admin123`)

| Username | Role | Access Level |
|----------|------|--------------|
| `dr.anderson` | Physician | Full clinical access, prescribing |
| `nurse.johnson` | Nurse | Clinical access, limited prescribing |
| `ma.smith` | Medical Assistant | Vitals, scheduling, limited charts |
| `frontdesk.wilson` | Front Desk | Scheduling, demographics only |
| `billing.garcia` | Billing | Claims, payments, limited PHI |
| `compliance.lee` | Compliance Officer | Audit logs, reports, read-only |
| `admin` | System Admin | Full system access |

## Role-Based Access Control (RBAC)

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        ACCESS MATRIX                                         │
├─────────────────┬──────┬───────┬─────┬───────┬─────────┬───────┬───────────┤
│ Resource        │ Phys │ Nurse │ MA  │ Front │ Billing │ Compl │ Admin     │
├─────────────────┼──────┼───────┼─────┼───────┼─────────┼───────┼───────────┤
│ Patient Demo    │  RW  │  RW   │  R  │   RW  │    R    │   R   │    RW     │
│ Clinical Notes  │  RW  │  RW   │  -  │   -   │    -    │   R   │    RW     │
│ Medications     │  RW  │  R    │  R  │   -   │    R    │   R   │    RW     │
│ Prescribe       │  ✓   │  ✗    │  ✗  │   ✗   │    ✗    │   ✗   │    ✗      │
│ Controlled Rx   │  ✓*  │  ✗    │  ✗  │   ✗   │    ✗    │   ✗   │    ✗      │
│ Lab Orders      │  RW  │  RW   │  R  │   -   │    R    │   R   │    RW     │
│ Scheduling      │  RW  │  RW   │  RW │   RW  │    R    │   R   │    RW     │
│ Billing/Claims  │  R   │  -    │  -  │   -   │    RW   │   R   │    RW     │
│ Audit Logs      │  -   │  -    │  -  │   -   │    -    │   R   │    RW     │
│ System Config   │  -   │  -    │  -  │   -   │    -    │   -   │    RW     │
├─────────────────┴──────┴───────┴─────┴───────┴─────────┴───────┴───────────┤
│ R = Read, W = Write, RW = Read/Write, - = No Access, * = Requires DEA      │
└─────────────────────────────────────────────────────────────────────────────┘
```

## Data Flow

### Authentication Flow
```
User → Frontend → Keycloak → JWT Token → API → Validate Token → Process Request
```

### PHI Access Flow
```
Request → Auth Check → RBAC Check → Audit Log → Data Access → Response → Audit Log
```

### HL7/FHIR Integration Flow
```
External System → RabbitMQ → Message Processor → Validate → Transform → Store → Acknowledge
```

## Environment Variables

The API expects these environment variables (set in application.yml or docker-compose):

```yaml
# Database
SPRING_DATASOURCE_URL: jdbc:postgresql://localhost:5432/coghealth
SPRING_DATASOURCE_USERNAME: coghealth
SPRING_DATASOURCE_PASSWORD: coghealth_dev_2024

# Redis
SPRING_REDIS_HOST: localhost
SPRING_REDIS_PORT: 6379

# Keycloak
KEYCLOAK_AUTH_SERVER_URL: http://localhost:8180
KEYCLOAK_REALM: coghealth
KEYCLOAK_RESOURCE: coghealth-api
KEYCLOAK_CREDENTIALS_SECRET: coghealth-api-secret-2024

# RabbitMQ
SPRING_RABBITMQ_HOST: localhost
SPRING_RABBITMQ_PORT: 5672
SPRING_RABBITMQ_USERNAME: coghealth
SPRING_RABBITMQ_PASSWORD: coghealth_dev_2024

# Elasticsearch
ELASTICSEARCH_HOST: localhost
ELASTICSEARCH_PORT: 9200

# FHIR (not started: hapi-fhir is commented out in docker-compose.yml)
HAPI_FHIR_URL: http://localhost:8090/fhir
```

## Troubleshooting

### Services won't start
```bash
# Check Docker is running
docker info

# Check for port conflicts
lsof -i :5432  # PostgreSQL
lsof -i :6379  # Redis
lsof -i :8180  # Keycloak

# View logs
docker compose logs -f [service_name]
```

### Reset everything
Stop the API (Ctrl+C) first, then:
```bash
docker compose down -v
docker system prune -f
```

Then follow [Quick Start](#quick-start) from the top: the database is empty again.

### Memory issues
Elasticsearch needs at least 512MB. If Docker is constrained:
1. Open Docker Desktop → Settings → Resources
2. Increase Memory to at least 4GB
