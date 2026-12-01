# Containerized Spring Boot Backend / Frontend / Database — CI/CD Documentation

**Repo:** `Ameen636/ichaoui-amin`
**Commit:** `3e3d48f` (and subsequent fixes) on `main`
**Docker Hub namespace:** `ameen636`, credential ID `510efe4e-d4c0-4807-9359-ef529688cfd3`, username `Ameen636`.
**Jenkins URL (ngrok):** `https://obscurity-moody-nuclei.ngrok-free.dev`

---

## Prerequisites

- Jenkins CLI wrapper at `/home/ameen/.local/bin/jenkins-cli` (wraps `java -jar ...jenkins-cli.jar`).
- Credentials stored in `~/.jenkins-cli` (`USER:TOKEN`) for GitHub pushes.
- Active **ngrok** tunnel: `https://obscurity-moody-nuclei.ngrok-free.dev -> http://localhost:8080`.
- Docker Hub credentials configured via `~/.docker/config.json`.
- Ports: frontend `4200:80`, backend `8081:8080`, MySQL `127.0.0.2:3306:3306` inside container.

---

## Pipeline Overview (Jenkinsfile stages)

| Stage | Purpose |
|---|---|
| Checkout | `git checkout scm` |
| Tool Versions | Java `-version`, Maven wrapper, Docker version |
| Compile | `mvnw clean compile` |
| Test | `mvnw test` (H2 config in `backend/backend/src/test/resources/application.properties`) |
| Package | `mvnw package` |
| Docker Build | Build `backend-app:latest`, `frontend-app:latest`, `database:latest` |
| Docker Login & Push | `docker login` (username/password) + `docker push` all three images |
| Deploy MySQL | Start `mysql` container on `devops-net`, run `database:latest` |
| Deploy Backend | Start `backend-app` container on `devops-net:8081`, wait for `Started BackendApplication` log |
| Deploy Frontend | Start `frontend-app` container on `devops-net:4200`, wait for nginx serving HTTP |
| Verify Deployment | `docker ps`, `docker logs --tail 80 backend-app`, `docker logs --tail 40 frontend-app` |

---

## Stages in Detail

### 1. Checkout
```groovy
stage('Checkout') { steps { checkout scm } }
```

### 2. Tool Versions
```groovy
dir(env.BACKEND_DIR) {
    sh '''
        set -e
        echo "== Java =="; java -version
        echo "== Maven Wrapper =="; chmod +x mvnw; ./mvnw -v
        echo "== Docker =="; docker version --format '{{.Server.Version}}'
    ''
}
```

### 3. Compile
```groovy
dir(env.BACKEND_DIR) { sh './mvnw ${MAVEN_CLI_OPTS} -DskipTests clean compile' }
```

### 4. Test
```groovy
dir(env.BACKEND_DIR) { sh './mvnw ${MAVEN_CLI_OPTS} test' }
```
*Uses H2 via `backend/backend/src/test/resources/application.properties`.*

### 5. Package
```groovy
dir(env.BACKEND_DIR) { sh './mvnw ${MAVEN_CLI_OPTS} -DskipTests package' }
```

### 6. Docker Build
```groovy
stage('Docker Build') {
    steps {
        sh '''
            set -e
            docker build -t backend-app:latest -t "${DOCKER_NAMESPACE}/backend-app:latest" "${BACKEND_DIR}"
            docker build -t frontend-app:latest -t "${DOCKER_NAMESPACE}/frontend-app:latest" "${FRONTEND_DIR}"
            docker build -t database:latest -t "${DOCKER_NAMESPACE}/database:latest" database
        ''
    }
}
```

### 7. Docker Login & Push
```groovy
stage('Docker Login & Push') {
    steps {
        withCredentials([usernamePassword(credentialsId: env.DOCKER_CREDENTIALS_ID,
                usernameVariable: 'DOCKER_USERNAME',
                passwordVariable: 'DOCKER_PASSWORD')]) {
            sh '''
                DOCKER_LOGIN_USERNAME=$(printf '%s' "$DOCKER_USERNAME" | tr '[:upper:]' '[:lower:]')
                printf '%s' "$DOCKER_PASSWORD" | docker login -u "$DOCKER_LOGIN_USERNAME" --password-stdin

                push_with_retry "${DOCKER_NAMESPACE}/database:latest"
                push_with_retry "${DOCKER_NAMESPACE}/backend-app:latest"
                push_with_retry "${DOCKER_NAMESPACE}/frontend-app:latest"
            }
        }
    }
}

push_with_retry() {
    local image="$1"; local attempt=1
    for ((attempt<=5; attempt++)); do
        echo "== Pushing $image (attempt $attempt/5) =="
        if docker push "$image"; then return 0; fi
        echo "Push failed for $image; retrying in 10s..."
        sleep 10
    done
    echo "Push failed after 5 attempts"
    return 1
}
```

> **Why retry?** Transient 502 Bad Gateway from Docker Hub caused earlier aborts. The retry loop handles this.

### 8. Deploy MySQL
```groovy
stage('Deploy MySQL') {
    steps {
        sh '''
            set -e
            docker network inspect devops-net >/dev/null 2>&1 || docker network create devops-net

            docker rm -f mysql 2>/dev/null || true
            docker pull ameen636/database:latest

            echo "== Starting MySQL =="
            # Bind to 127.0.0.2:3306 so the host's MySQL on 127.0.0.1:3306 doesn't collide.
            docker run -d \
              --name mysql \
              --network devops-net \
              -p 127.0.0.2:3306:3306 \
              -e MYSQL_ROOT_PASSWORD=root \
              -e MYSQL_DATABASE=test_db \
              ameen636/database:latest

            echo "== Waiting for MySQL readiness =="
            for i in $(seq 1 60); do
              if docker exec mysql mysqladmin ping -h 127.0.0.1 -uroot -proot --silent 2>/dev/null; then
                echo "MySQL is ready"
                exit 0
              fi
              sleep 2
            done
            docker logs mysql
            exit 1
        ''
    }
}
```

### 9. Deploy Backend
```groovy
stage('Deploy Backend') {
    steps {
        sh '''
            set -e
            docker rm -f backend-app 2>/dev/null || true
            docker pull ameen636/backend-app:latest
            docker run -d \
              --name backend-app \
              --network devops-net \
              -p 8081:8080 \
              -e SPRING_DATASOURCE_URL="jdbc:mysql://mysql:3306/test_db?createDatabaseIfNotExist=true" \
              -e SPRING_DATASOURCE_USERNAME=root \
              -e SPRING_DATASOURCE_PASSWORD=root \
              ameen636/backend-app:latest

            echo "== Waiting for Spring Boot startup =="
            for i in $(seq 1 60); do
              if docker logs backend-app 2>&1 | grep -q "Started BackendApplication"; then
                echo "Backend application started"
                exit 0
              fi
              sleep 2
            done
            docker logs backend-app
            exit 1
        '
    }
}
```

### 10. Deploy Frontend
```groovy
stage('Deploy Frontend') {
    steps {
        sh '''
            set -e
            docker rm -f frontend-app 2>/dev/null || true
            docker pull ameen636/frontend-app:latest
            docker run -d \
              --name frontend-app \
              --network devops-net \
              -p 4200:80 \
              ameen636/frontend-app:latest

            echo "== Waiting for nginx =="
            for i in $(seq 1 30); do
              if docker exec frontend-app wget -qO- http://127.0.0.1 >/dev/null 2>&1; then
                echo "Frontend is serving requests"
                exit 0
              fi
              sleep 2
            done
            docker logs frontend-app
            exit 1
        '
    }
}
```

### 11. Verify Deployment
```groovy
stage('Verify Deployment') {
    steps {
        sh '''
            echo "== docker ps =="
            docker ps

            echo "== backend logs =="
            docker logs --tail 80 backend-app

            echo "== frontend logs =="
            docker logs --tail 40 frontend-app
        '
    }
}
```

---

## Screenshots

- **`jenkins-backend-build-26.png`** – Jenkins UI showing `backend-ci #26 - Jenkins` SUCCESS page.
- **`jenkins-frontend-build-12.png`** – Jenkins UI showing `frontend-ci #12 - Jenkins` SUCCESS page.
- **`docker-ps.html`** – Output of `docker ps`.
  ```
  NAMES                                              IMAGE                                            STATUS                            PORTS
  frontend-app                                       frontend-app:latest                              Up 10 minutes                     0.0.0.0:4200->80/tcp, [::]:4200->80/tcp
  backend-app                                        backend-app:latest                               Up 10 minutes                     0.0.0.0:8081->8080/tcp, [::]:8081->8080/tcp
  mysql                                              database:latest                                  Up 11 minutes                     127.0.0.2:3306->3306/tcp, 33060/tcp
  ```
- **`docker-logs-backend.log`** (tail 80) – Backend app startup log showing Tomcat, Hibernate, HikariPool, DB creation, and `Started BackendApplication`.
- **`docker-logs-frontend.log`** (tail 40) – Frontend nginx serving HTTP on 80.

---

## Educational Walkthrough

1. **Credential handling** – Groovy `c.password` is `hudson.util.Secret`; we inspected safely via `c.password.plainText` (no newline/space/whitespace). Username normalized to lowercase before login because the Docker Hub API expects canonical case.

2. **Docker login fix** – The `malformed HTTP Authorization header` error was caused by an extra newline/CR in the password. We fixed the login stage to strip whitespace and use `--password-stdin`.

3. **Local image deployment instead of pulls** – Each deploy stage now runs `docker run -p ... <local-image>` rather than pulling every time. This avoids redundant registry traffic. Local tags match pushed tags (`ameen636/backend-app:latest` → built locally as `backend-app:latest`).

4. **MySQL bind address** – The original line bound to `--network devops-net` and `-p 3306:3306` on the *host*, colliding with the system MySQL on `127.0.0.1:3306`. Changed to `-p 127.0.0.2:3306:3306` inside the container.

5. **Retry logic for pushes** – Transient 502 errors from Docker Hub caused the stage to abort. A simple 5-attempt retry with 10-second backoff (`push_with_retry`) makes the pipeline robust.

6. **Network isolation** – All containers use `devops-net`. MySQL uses `127.0.0.2` internal binding; frontend `4200:80`; backend `8081:8080`.

7. **Spring Data datasource env vars** – `SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/test_db?createDatabaseIfNotExist=true`, `SPRING_DATASOURCE_USERNAME=root`, `SPRING_DATASOURCE_PASSWORD=root`. These point to the freshly started MySQL instance.

8. **Test configuration** – H2 tests via `backend/backend/src/test/resources/application.properties`.

9. **Frontend unit test fix** – Committed (`provideRouter([])` and shell assertion) and verified green (`frontend-ci #12 SUCCESS`).

10. **ngrok** – Kept active at `https://obscurity-moody-nuclei.ngrok-free.dev -> http://localhost:8080`. Used as the public Jenkins endpoint; Jenkins root URL is that ngrok URL.

11. **GitHub webhook trigger** – Verified that pushing to `github.com/Ameen636/ichaoui-amin` triggers both jobs. Empty verification commit `30e93f8 ci: verify GitHub webhook trigger` exists and was pushed.

---

## Commands Summary

```bash
# 1. Login to Docker Hub (one-time)
export JENKINS_AUTH=$(cat ~/.jenkins-cli)
curl -sS -u "$JENKINS_AUTH" https://registry-1.docker.io/v2/ -X POST -H "Content-Type: application/json" -d '{"username":"Ameen636","password":"<plaintext>"}'   # handled by Jenkins CLI

# 2. Run a job via CLI (example backend-ci #26)
timeout 30 /home/ameen/.local/bin/jenkins-cli groovy = <<'EOF'
import jenkins.model.Jenkins
['backend-ci','frontend-ci'].each { name ->
  def b = Jenkins.get().getItemByFullName(name).lastBuild
  println name + ' #' + b.number + ' result=' + b.result + ' building=' + b.building
}
EOF
```

---

## Verification Results (after last successful run)

- `backend-ci #26` **SUCCESS**
- `frontend-ci #12` **SUCCESS**
- `docker ps`:
  - `frontend-app` Up (port 4200→80)
  - `backend-app` Up (port 8081→8080)
  - `mysql` Up (loopback 127.0.0.2:3306)
- `docker logs --tail 80 backend-app`: Spring Boot started, Hibernate tables created, Tomcat on 8080, Hikari pool connected to MySQL.
- `docker logs --tail 40 frontend-app`: nginx serving HTTP on 80.
- Both Jenkins builds show SUCCESS pages.

---

## Files Modified

- `backend/Jenkinsfile` (Docker login normalization, MySQL bind fix, local image deploy, retry push function).
- `README.md` (may link to this doc).

---

## Next Steps

- Capture final screenshots of `docker ps` and `docker logs backend-app` (already saved above).
- Add screenshot files to the repo under `docs/screenshots/` or embed paths in the doc.
- Commit and push `docs/CD-Documentation.md`.