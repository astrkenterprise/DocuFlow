FROM openjdk:21-jdk-slim

WORKDIR /app

# Install git and SSH
RUN apt-get update && \
    apt-get install -y git openssh-client && \
    rm -rf /var/lib/apt/lists/*

# Copy gradle files
COPY gradle/ ./gradle/
COPY gradlew ./
COPY build.gradle ./
COPY settings.gradle ./

# Download dependencies
RUN ./gradlew dependencies --no-daemon

# Copy source code
COPY src/ ./src/

# Build application
RUN ./gradlew build --no-daemon -x test

# Create repositories directory
RUN mkdir -p /app/repositories

# Expose port
EXPOSE 8080

# Run application
CMD ["java", "-jar", "build/libs/docuflow-1.0.0.jar"]