#!/bin/bash

# DocuFlow Startup Script
echo "🤖 Starting DocuFlow - AI-Powered Documentation Tool"
echo "================================================"

# Check if OpenAI API key is set
if [ -z "$OPENAI_API_KEY" ]; then
    echo "⚠️  WARNING: OPENAI_API_KEY environment variable not set!"
    echo "   AI features will not work without a valid OpenAI API key."
    echo "   Set it with: export OPENAI_API_KEY='your-key-here'"
    echo ""
fi

# Check if SSH key exists
if [ ! -f ~/.ssh/id_rsa ]; then
    echo "⚠️  WARNING: SSH key not found at ~/.ssh/id_rsa"
    echo "   Git repository access may not work without SSH keys."
    echo "   Generate SSH keys with: ssh-keygen -t rsa -b 4096"
    echo ""
fi

# Create repositories directory if it doesn't exist
mkdir -p ./repositories

echo "📦 Building and starting DocuFlow with Docker Compose..."
echo ""

# Start the application
docker-compose up --build

echo ""
echo "🎉 DocuFlow is now running!"
echo ""
echo "📍 Access the application:"
echo "   Web Interface: http://localhost:8080"
echo "   API Base URL:  http://localhost:8080/api"
echo "   Username:      admin"
echo "   Password:      admin123"
echo ""
echo "📚 Quick Start Commands:"
echo "   1. Create an organization:"
echo "      curl -X POST http://localhost:8080/api/organizations \\"
echo "        -H 'Content-Type: application/json' \\"
echo "        -u admin:admin123 \\"
echo "        -d '{\"name\":\"My Company\",\"description\":\"My organization\"}'"
echo ""
echo "   2. Add a repository:"
echo "      curl -X POST http://localhost:8080/api/repositories \\"
echo "        -H 'Content-Type: application/json' \\"
echo "        -u admin:admin123 \\"
echo "        -d '{\"name\":\"my-repo\",\"url\":\"git@github.com:user/repo.git\",\"organizationId\":1}'"
echo ""
echo "   3. Start chatting:"
echo "      curl -X POST http://localhost:8080/api/chat/message \\"
echo "        -H 'Content-Type: application/json' \\"
echo "        -u admin:admin123 \\"
echo "        -d '{\"message\":\"How does the authentication work?\",\"organizationId\":1,\"sessionId\":\"test-session\"}'"
echo ""
echo "🔍 For more information, visit: http://localhost:8080"