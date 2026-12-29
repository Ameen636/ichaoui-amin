Start Minikube, re-apply the manifests (you cleaned them up in Part 9), then show these 4 things:

1. **Cluster + resources up** (proves deployment)
   ```bash
   minikube start --driver=docker --memory=2200 --cpus=2
   kubectl apply -f k8s-app/namespace.yaml
   kubectl apply -f k8s-app/mysql/
   kubectl apply -f k8s-app/backend/
   kubectl apply -f k8s-app/frontend/
   kubectl get all -n devops -o wide
   kubectl get pv,pvc -n devops
   ```
   Show: 5 pods `Running` (mysql 1/1, backend 2/2, frontend 2/2), 3 Services, PV/PVC `Bound`.

2. **App actually works** (proves frontend → Spring → MySQL)
   ```bash
   kubectl port-forward service/frontend 30080:4200 -n devops &
   kubectl port-forward service/spring-backend 30081:8080 -n devops &
   ```
   Open `http://localhost:30080`, add a record (e.g. Esprit/Tunis), show it in the table. Optional proof: `curl http://localhost:30081/entreprise/all`.

3. **Config/secret wiring** (proves K8s config, not hardcoded)
   ```bash
   kubectl get secret mysql-secret -n devops -o yaml
   kubectl get secret mysql-secret -n devops -o jsonpath='{.data.MYSQL_PASSWORD}' | base64 -d; echo
   kubectl exec deployment/spring-backend -n devops -- env | grep SPRING_
   ```

4. **Persistence** (the “wow” proof)
   ```bash
   kubectl exec deployment/mysql -n devops -- sh -c 'mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" appdb -e "INSERT INTO test_persist VALUES (1,\"avant\"); SELECT * FROM test_persist;"'
   kubectl delete pod -l app=mysql -n devops
   kubectl get pods -n devops -w   # wait for new mysql pod Running
   kubectl exec deployment/mysql -n devops -- sh -c 'mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" appdb -e "SELECT * FROM test_persist;"'
   ```
   Show the row still exists after the pod was recreated.

After demo: `kubectl delete namespace devops && kubectl delete pv mysql-pv && minikube stop`.

---

**Jenkinsfile refresher (what it actually does)**

`backend/Jenkinsfile` (`backend-ci`, the CD pipeline):
- `Checkout` → pulls the repo. `Tool Versions` → prints java/maven/docker versions.
- `Compile` → `./mvnw clean compile -DskipTests` in `backend/backend`.
- `Test` → `./mvnw test`, publishes JUnit XML.
- `SonarQube Analysis` → `./mvnw clean verify sonar:sonar` with Jenkins Sonar env (`sonar` server, token injected).
- `Quality Gate` → polls Sonar CE task URL until `SUCCESS`, reads `analysisId`, calls `/api/qualitygates/project_status`; fails the build if gate != `OK`.
- `Package` → builds the jar (`-DskipTests`).
- `Docker Build` → builds 3 images: `backend-app`, `frontend-app`, `database` (tagged `latest` + `ameen636/*`).
- `Docker Login & Push` → logs into Docker Hub with credential `510efe4e...` (`Ameen636`), pushes the 3 images with retry (5 tries).
- `Deploy MySQL` → creates `devops-net`, runs `database:latest` as `mysql` on `127.0.0.2:3306` (avoids host MySQL conflict), waits for `mysqladmin ping`.
- `Deploy Backend` → runs `backend-app:latest` on `8081:8080` with Spring datasource env pointing at `mysql:3306/test_db`, waits for `Started BackendApplication` in logs.
- `Deploy Frontend` → runs `frontend-app:latest` on `4200:80`, waits for nginx to answer.
- `Verify Deployment` → `docker ps` + tail logs. Post: `docker logout` + clean workspace.

`frontend/Jenkinsfile` (`frontend-ci`, CI only): checkout → node/npm/ng versions → `npm ci` → `npm run test -- --watch=false` (Vitest) → `npm run build` → archive `dist/**`. No Docker/deploy.

Next: run `minikube start --driver=docker --memory=2200 --cpus=2` now (takes ~1–2 min) so it’s ready before the instructor watches.
