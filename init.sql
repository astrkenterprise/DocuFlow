-- Enable pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- Create enum types
CREATE TYPE repository_status AS ENUM ('ACTIVE', 'INACTIVE', 'SCANNING', 'ERROR');
CREATE TYPE documentation_status AS ENUM ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED');
CREATE TYPE diagram_type AS ENUM ('ARCHITECTURE', 'CLASS', 'ER', 'SEQUENCE', 'COMPONENT');

-- Organizations table
CREATE TABLE organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Repositories table
CREATE TABLE repositories (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    url VARCHAR(500) NOT NULL,
    default_branch VARCHAR(100) DEFAULT 'main',
    status repository_status DEFAULT 'ACTIVE',
    last_scan_at TIMESTAMP,
    last_commit_hash VARCHAR(40),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(organization_id, name)
);

-- Branches table
CREATE TABLE branches (
    id BIGSERIAL PRIMARY KEY,
    repository_id BIGINT REFERENCES repositories(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    commit_hash VARCHAR(40) NOT NULL,
    last_analyzed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(repository_id, name)
);

-- Code files table
CREATE TABLE code_files (
    id BIGSERIAL PRIMARY KEY,
    branch_id BIGINT REFERENCES branches(id) ON DELETE CASCADE,
    file_path VARCHAR(1000) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    language VARCHAR(50) NOT NULL,
    content TEXT,
    file_hash VARCHAR(64),
    lines_of_code INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(branch_id, file_path)
);

-- Documentation table
CREATE TABLE documentation (
    id BIGSERIAL PRIMARY KEY,
    code_file_id BIGINT REFERENCES code_files(id) ON DELETE CASCADE,
    title VARCHAR(500),
    content TEXT,
    summary TEXT,
    status documentation_status DEFAULT 'PENDING',
    ai_generated_at TIMESTAMP,
    embedding vector(1536), -- OpenAI embeddings dimension
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Diagrams table
CREATE TABLE diagrams (
    id BIGSERIAL PRIMARY KEY,
    repository_id BIGINT REFERENCES repositories(id) ON DELETE CASCADE,
    branch_id BIGINT REFERENCES branches(id) ON DELETE CASCADE,
    type diagram_type NOT NULL,
    title VARCHAR(500),
    mermaid_content TEXT,
    svg_content TEXT,
    metadata JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Chat sessions table
CREATE TABLE chat_sessions (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE,
    session_id VARCHAR(100) UNIQUE NOT NULL,
    user_identifier VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Chat messages table
CREATE TABLE chat_messages (
    id BIGSERIAL PRIMARY KEY,
    chat_session_id BIGINT REFERENCES chat_sessions(id) ON DELETE CASCADE,
    message TEXT NOT NULL,
    response TEXT,
    context_used JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Webhook configurations table
CREATE TABLE webhook_configs (
    id BIGSERIAL PRIMARY KEY,
    repository_id BIGINT REFERENCES repositories(id) ON DELETE CASCADE,
    webhook_url VARCHAR(500),
    secret_token VARCHAR(255),
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for better performance
CREATE INDEX idx_repositories_org_id ON repositories(organization_id);
CREATE INDEX idx_branches_repo_id ON branches(repository_id);
CREATE INDEX idx_code_files_branch_id ON code_files(branch_id);
CREATE INDEX idx_code_files_language ON code_files(language);
CREATE INDEX idx_documentation_file_id ON documentation(code_file_id);
CREATE INDEX idx_documentation_embedding ON documentation USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
CREATE INDEX idx_diagrams_repo_id ON diagrams(repository_id);
CREATE INDEX idx_diagrams_branch_id ON diagrams(branch_id);
CREATE INDEX idx_chat_sessions_org_id ON chat_sessions(organization_id);
CREATE INDEX idx_chat_messages_session_id ON chat_messages(chat_session_id);

-- Connector configurations table
CREATE TABLE connector_configs (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE,
    connector_type VARCHAR(50) NOT NULL,
    config_name VARCHAR(255) NOT NULL,
    description TEXT,
    config_data JSONB,
    is_active BOOLEAN DEFAULT true,
    is_default BOOLEAN DEFAULT false,
    last_sync_at TIMESTAMP,
    sync_status VARCHAR(20) DEFAULT 'PENDING',
    error_message TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(organization_id, config_name)
);

-- Documentation sync tracking table
CREATE TABLE documentation_syncs (
    id BIGSERIAL PRIMARY KEY,
    documentation_id BIGINT REFERENCES documentation(id) ON DELETE CASCADE,
    diagram_id BIGINT REFERENCES diagrams(id) ON DELETE CASCADE,
    connector_config_id BIGINT REFERENCES connector_configs(id) ON DELETE CASCADE,
    external_id VARCHAR(500),
    external_url VARCHAR(1000),
    sync_status VARCHAR(20) DEFAULT 'PENDING',
    sync_type VARCHAR(20) DEFAULT 'CREATE',
    error_message TEXT,
    retry_count INTEGER DEFAULT 0,
    last_sync_attempt TIMESTAMP,
    next_retry_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for connector tables
CREATE INDEX idx_connector_configs_org_id ON connector_configs(organization_id);
CREATE INDEX idx_connector_configs_type ON connector_configs(connector_type);
CREATE INDEX idx_connector_configs_active ON connector_configs(is_active);
CREATE INDEX idx_documentation_syncs_config_id ON documentation_syncs(connector_config_id);
CREATE INDEX idx_documentation_syncs_status ON documentation_syncs(sync_status);
CREATE INDEX idx_documentation_syncs_retry ON documentation_syncs(next_retry_at);

-- Insert sample organization
INSERT INTO organizations (name, description) VALUES 
('Default Organization', 'Default organization for DocuFlow');