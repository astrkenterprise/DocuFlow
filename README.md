# DocuFlow Development Commands

This file contains the essential commands for building and running DocuFlow, created for Claude Code to understand project setup.

## Prerequisites
- Docker and Docker Compose
- OpenAI API key
- SSH key for Git repository access

## Quick Start
```bash
# Set OpenAI API key
export OPENAI_API_KEY="your-openai-api-key-here"

# Start the application
./start.sh
# OR
docker-compose up --build
```

## Development Commands

### Build and Test
```bash
# Build the project
./gradlew build

# Run tests
./gradlew test

# Run without Docker (requires PostgreSQL and Redis)
./gradlew bootRun
```

### Docker Commands
```bash
# Build and start all services
docker-compose up --build

# Start in background
docker-compose up -d

# Stop services
docker-compose down

# View logs
docker-compose logs -f docuflow-app
```

## API Testing Commands

### Create Organization
```bash
curl -X POST http://localhost:8080/api/organizations \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{"name":"Test Org","description":"Test organization"}'
```

### Add Repository
```bash
curl -X POST http://localhost:8080/api/repositories \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{
    "name":"my-project",
    "url":"git@github.com:username/my-project.git",
    "organizationId":1
  }'
```

### Scan Repository
```bash
curl -X POST http://localhost:8080/api/repositories/1/scan \
  -u admin:admin123
```

### Search Documentation
```bash
curl "http://localhost:8080/api/documentation/search?query=authentication&organizationId=1" \
  -u admin:admin123
```

### Chat with AI
```bash
curl -X POST http://localhost:8080/api/chat/message \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{
    "message":"How does the authentication system work?",
    "organizationId":1,
    "sessionId":"session-123"
  }'
```

### Generate Diagrams
```bash
# Architecture diagram
curl -X POST http://localhost:8080/api/diagrams/architecture/1 \
  -u admin:admin123

# Class diagram
curl -X POST http://localhost:8080/api/diagrams/class/1 \
  -u admin:admin123

# ER diagram
curl -X POST http://localhost:8080/api/diagrams/er/1 \
  -u admin:admin123
```

## Documentation Connectors

DocuFlow supports publishing documentation to multiple enterprise platforms:

### Available Connectors
- **Confluence** - Atlassian Confluence with native formatting
- **Notion** - Notion with rich blocks and database integration  
- **SharePoint** - Microsoft SharePoint with company styling
- **Coming Soon**: GitBook, BookStack, Outline, Slab, Coda

### List Available Connectors
```bash
curl http://localhost:8080/api/connectors/available \
  -u admin:admin123
```

### Configure Confluence Connector
```bash
curl -X POST http://localhost:8080/api/connectors/configs \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{
    "organizationId": 1,
    "connectorType": "CONFLUENCE",
    "configName": "Main Confluence",
    "description": "Primary Confluence space",
    "configData": {
      "baseUrl": "https://company.atlassian.net/wiki",
      "username": "user@company.com", 
      "apiToken": "your-confluence-api-token",
      "spaceKey": "DOCS",
      "parentPageId": "12345678"
    },
    "isDefault": true
  }'
```

### Configure Notion Connector
```bash
curl -X POST http://localhost:8080/api/connectors/configs \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{
    "organizationId": 1,
    "connectorType": "NOTION",
    "configName": "Team Notion",
    "description": "Team documentation workspace",
    "configData": {
      "apiToken": "secret_notion-integration-token",
      "databaseId": "your-notion-database-id"
    }
  }'
```

### Configure SharePoint Connector  
```bash
curl -X POST http://localhost:8080/api/connectors/configs \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{
    "organizationId": 1,
    "connectorType": "SHAREPOINT", 
    "configName": "Corporate SharePoint",
    "configData": {
      "tenantId": "your-azure-tenant-id",
      "clientId": "your-azure-client-id", 
      "clientSecret": "your-azure-client-secret",
      "siteUrl": "https://company.sharepoint.com/sites/docs",
      "libraryName": "Documents"
    }
  }'
```

### Test Connector
```bash
curl -X POST http://localhost:8080/api/connectors/test \
  -H "Content-Type: application/json" \
  -u admin:admin123 \
  -d '{
    "connectorType": "CONFLUENCE",
    "configData": {
      "baseUrl": "https://company.atlassian.net/wiki",
      "username": "user@company.com",
      "apiToken": "your-api-token"
    }
  }'
```

### Sync Documentation
```bash
# Manual sync specific documentation
curl -X POST http://localhost:8080/api/connectors/sync/documentation/1 \
  -u admin:admin123

# Sync all organization documentation  
curl -X POST http://localhost:8080/api/connectors/sync/organization/1 \
  -u admin:admin123

# View sync history
curl "http://localhost:8080/api/connectors/sync/history?organizationId=1" \
  -u admin:admin123
```

## Configuration

### Environment Variables
- `OPENAI_API_KEY`: Your OpenAI API key (required for AI features)
- `DATABASE_URL`: PostgreSQL connection string
- `REDIS_HOST`: Redis host (default: localhost)
- `SSH_KEY_PATH`: Path to SSH private key (default: ~/.ssh/id_rsa)

### Application Ports
- Application: 8080
- PostgreSQL: 5432
- Redis: 6379

## Project Structure
```
DocuFlow/
├── src/main/java/com/docuflow/
│   ├── controller/          # REST API controllers
│   ├── service/            # Business logic services
│   ├── model/              # JPA entities
│   ├── repository/         # Data access layer
│   ├── dto/                # Data transfer objects
│   └── config/             # Configuration classes
├── src/main/resources/
│   ├── static/             # Web interface
│   └── application.yml     # Configuration
├── src/test/               # Test classes
├── docker-compose.yml      # Docker services
├── Dockerfile             # Application container
└── build.gradle          # Build configuration
```

## Lint and Type Check Commands
```bash
# Run all tests (includes lint checks)
./gradlew test

# Build (includes compilation checks)
./gradlew build

# Clean and rebuild
./gradlew clean build
```