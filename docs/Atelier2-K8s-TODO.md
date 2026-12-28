---
title: Atelier 2 Kubernetes - TODO
date: 2026-12-22
tags:
  - devops
  - kubernetes
  - atelier
  - todo
status: done
---

# Atelier 2 — Déployer Spring Boot + Angular + MySQL sur Kubernetes

> [!success] Terminé — livrables dans `docs/` : `ichaoui-ameen-atelier2.zip`, `ichaoui-ameen-atelier2.pdf`, captures `docs/atelier2-captures/`, observations `docs/atelier2-observations.md`.
>
> [!important] Rendu (Blackboard, tentative unique)
> 2 fichiers : `nom-prenom-atelier2.zip` (dossier `k8s-app/` + 2 Dockerfiles) et `nom-prenom-atelier2.pdf` (6 captures + 5 observations). Garder manifestes/captures jusqu'à la remise des notes.

## 0) Prérequis / Préparation
- [x] Vérifier cluster + Docker : `kubectl get nodes` (Ready) et `docker version`
- [x] Confirmer hypothèses app : API sous `/api/...`, frontend appelle `http://localhost:30081/api`, CORS autorise `http://localhost:30080` (sinon adapter + rebuild images)
- [x] Créer la structure : `mkdir -p k8s-app/mysql k8s-app/backend k8s-app/frontend && cd k8s-app`

## 1) Images Docker (Partie 1)
- [x] Créer `Dockerfile` backend Spring (build Maven + JRE 17, expose 8080)
- [x] Créer `Dockerfile` frontend Angular (`ng serve --host 0.0.0.0 --port 4200`, expose 4200)
- [x] Build : `docker build -t spring-backend:1.0 <chemin-spring>` et `docker build -t angular-frontend:1.0 <chemin-angular>`
- [x] Rendre images visibles au cluster :
  - Minikube: `minikube image load spring-backend:1.0` + `angular-frontend:1.0`
  - kind: `kind load docker-image ...`
  - Docker Desktop: rien (images locales OK)

## 2) Namespace (Partie 2)
- [x] Créer `namespace.yaml` (`devops`) puis `kubectl apply -f namespace.yaml`
- [x] Vérifier : `kubectl get namespaces` → `devops` Active

## 3) MySQL — manifests + vérification (Partie 3)
- [x] Créer `mysql/secret.yaml` (`mysql-secret`, Opaque, stringData: `MYSQL_ROOT_PASSWORD`, `MYSQL_USER`, `MYSQL_PASSWORD`)
- [x] Créer `mysql/configmap.yaml` (`mysql-config`, `MYSQL_DATABASE: "appdb"`)
- [x] Créer `mysql/pv.yaml` (`mysql-pv`, 1Gi, ReadWriteOnce, manual, hostPath `/mnt/data/mysql`, Retain)
- [x] Créer `mysql/pvc.yaml` (`mysql-pvc` ns `devops`, 1Gi, ReadWriteOnce, manual)
- [x] Appliquer : `kubectl apply -f mysql/secret.yaml -f mysql/configmap.yaml -f mysql/pv.yaml -f mysql/pvc.yaml`
- [x] Vérifier PV/PVC Bound : `kubectl get pv,pvc -n devops` → **📸 Capture n°1**
- [x] Créer `mysql/deployment.yaml` (image `mysql:8.0`, replicas 1, strategy Recreate, envFrom config+secret, readinessProbe tcp 3306, volume `/var/lib/mysql` via `mysql-pvc`)
- [x] Créer `mysql/service.yaml` (`mysql`, ClusterIP, port 3306)
- [x] Appliquer + attendre : `kubectl apply -f mysql/deployment.yaml -f mysql/service.yaml` puis `kubectl rollout status deployment/mysql -n devops`
- [x] Vérifier Pod/Service/endpoint : `kubectl get pods,svc,endpoints -n devops` (Pod `1/1 Running`)
- [x] Vérifier MySQL : logs + `mysql ... -e "SHOW DATABASES;"` montre `appdb`

## 4) Backend Spring Boot (Partie 4)
- [x] Créer `backend/configmap.yaml` (`backend-config`: `SPRING_DATASOURCE_URL` jdbc vers `mysql:3306/appdb`, `SPRING_JPA_HIBERNATE_DDL_AUTO=update`)
- [x] Créer `backend/deployment.yaml` (`spring-backend`, 2 replicas, initContainer busybox attend mysql:3306, image `spring-backend:1.0` `IfNotPresent`, envFrom backend-config + secret refs user/pass, readinessProbe tcp 8080)
- [x] Créer `backend/service.yaml` (`spring-backend`, NodePort 30081 -> 8080)
- [x] Appliquer + suivre : `kubectl apply -f backend/` puis `kubectl rollout status deployment/spring-backend -n devops` (observer `kubectl get pods -w -n devops`)
- [x] Vérifier : 2 Pods `1/1 Running`, 2 endpoints, logs montrent `Started ... Application`
- [x] Tester API : `curl http://localhost:30081/api/<endpoint>` (ou port-forward si Minikube/kind)

## 5) Frontend Angular (Partie 5)
- [x] Créer `frontend/deployment.yaml` (`frontend`, 2 replicas, image `angular-frontend:1.0` `IfNotPresent`, port 4200, readinessProbe http `/` port 4200)
- [x] Créer `frontend/service.yaml` (`frontend`, NodePort 30080 -> 4200)
- [x] Appliquer + attendre : `kubectl apply -f frontend/` puis `kubectl rollout status deployment/frontend -n devops`
- [x] Vérifier tout : `kubectl get all -n devops` → tous Pods Running + 3 Services (mysql ClusterIP, spring-backend 8080:30081, frontend 4200:30080) → **📸 Capture n°2**
- [x] Tester app complète : ouvrir `http://localhost:30080`, données API/MySQL affichées, créer/modifier un enregistrement → **📸 Capture n°3** (adresse visible)
- [x] (Si Minikube/kind) port-forward frontend 30080:4200 et backend 30081:8080 dans 2 terminaux

## 6) Observation / preuves (Partie 6)
- [x] Vue d'ensemble : `kubectl get all,configmap,secret,pvc -n devops` + `kubectl get pv`
- [x] Voir config injectée : `kubectl exec deployment/spring-backend -n devops -- env | grep SPRING_`
- [x] Secret encodé (pas chiffré) : afficher secret YAML puis décoder `MYSQL_PASSWORD` avec `base64 -d` → **📸 Capture n°4**
- [x] DNS interne : `kubectl exec deployment/spring-backend -n devops -- getent hosts mysql` (résout vers ClusterIP)
- [x] Lien PVC/PV : `kubectl describe pvc mysql-pvc -n devops` + mounts du deployment mysql

## 7) Persistance (Partie 7)
- [x] Créer table + ligne test dans MySQL (`CREATE TABLE test_persist ... INSERT ...`)
- [x] Supprimer Pod MySQL : `kubectl delete pod -l app=mysql -n devops` puis `kubectl rollout status deployment/mysql -n devops`
- [x] Vérifier données survivent : `SELECT * FROM test_persist;` + Pod recréé (nom différent, AGE récent) → **📸 Capture n°5**
- [x] Recharger Angular pour confirmer données app survivent

## 8) Rechargement config (Partie 8)
- [x] Ajouter `SPRING_JPA_SHOW_SQL: "true"` dans `backend/configmap.yaml` puis `kubectl apply -f backend/configmap.yaml`
- [x] Constater non-appliqué : `kubectl exec deployment/spring-backend -n devops -- env | grep SHOW_SQL` (vide) → **📸 Capture n°6 (avant)**
- [x] Redémarrer rollout : `kubectl rollout restart deployment/spring-backend -n devops` puis `kubectl rollout status ...`
- [x] Vérifier appliqué : `env | grep SHOW_SQL` → `true` → **📸 Capture n°6 (après)**; logs montrent requêtes SQL après appel API

## 9) Nettoyage (Partie 9)
- [x] `kubectl delete namespace devops` (efface tout sauf PV)
- [x] Confirmer PV `Released` : `kubectl get pv` puis `kubectl delete pv mysql-pv`
- [x] (Optionnel) supprimer données nœud : Minikube `minikube ssh "sudo rm -rf /mnt/data/mysql"`

## 10) Livrables (Partie 10) — à déposer avant date limite
- [x] Archive `nom-prenom-atelier2.zip` contenant `k8s-app/` complet (`namespace.yaml`, `mysql/`, `backend/`, `frontend/`) + copie des 2 Dockerfiles
- [x] PDF `nom-prenom-atelier2.pdf` : 6 captures (légende 1 ligne chacune, **nom visible** sur chaque capture) + réponses aux 5 observations (3-5 lignes chacune)
- [x] Vérifier correspondance captures/parties :
  - n°1 PV/PVC Bound (P3) | n°2 `get all` Pods+Services (P5) | n°3 Angular + données (P5)
  - n°4 Secret décodé base64 (P6) | n°5 données après suppression Pod MySQL (P7) | n°6 SHOW_SQL avant/après restart (P8)

> [!note] Observations à rédiger (3-5 lignes chacune)
> 1. ConfigMap vs Secret; pourquoi identifiants en Secret; pourquoi pas suffisant.
> 2. Rôle PV/PVC; pourquoi PVC namespacé et PV non.
> 3. Pourquoi Spring utilise `mysql` comme hôte JDBC; qui résout le nom.
> 4. Suppression Pod MySQL: ce qui s'est passé; pourquoi données survivent; pourquoi stratégie `Recreate`.
> 5. Pourquoi `rollout restart` après modif ConfigMap; pourquoi pas arrêt simultané des Pods.

## Référence rapide
- Appliquer: `kubectl apply -f <fichier|dossier>` | Vue: `kubectl get all,cm,secret,pvc -n devops` | PV: `kubectl get pv`
- Debug: `kubectl describe ...` / `kubectl logs deployment/<nom> -n devops` / `kubectl exec ... -- <cmd>`
- Rollout: `kubectl rollout status|restart deployment/<nom> -n devops` | Port-forward: `kubectl port-forward service/<nom> <local>:<port>`
- Watch: `kubectl get pods -w -n devops` | Nettoyage: `kubectl delete namespace devops`
