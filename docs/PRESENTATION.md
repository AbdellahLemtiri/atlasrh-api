# AtlasRH V3 – Préparation de la soutenance

## 1. Le projet en une minute

AtlasRH est une API de gestion des ressources humaines. Le service RH gère les salariés, les départements et les contrats. Un salarié demande un congé. Son responsable traite la demande. La version 3 vise à protéger chaque action et à vérifier la qualité du code avant de construire une image Docker.

Le risque principal est simple. Un salarié peut changer un numéro dans une URL. Le serveur doit vérifier son identité et le propriétaire des données avant toute modification.

## 2. Architecture

| Couche | Exemple | Responsabilité |
|---|---|---|
| Contrôleur REST | EmployeePortalController | Recevoir la requête et renvoyer un DTO |
| Service | EmployeeLeaveServiceImpl | Appliquer les règles métier dans une transaction |
| Dépôt Spring Data JPA | EmployeeRepository | Lire et enregistrer les entités |
| Base | PostgreSQL | Conserver les données et les relations |
| Sécurité | JwtFilter et SecurityConfig | Vérifier le jeton puis autoriser ou refuser l’accès |

Java 17 et Spring Boot portent l’application. MapStruct transforme les entités en DTO. Les réponses publiques ne doivent jamais contenir passwordHash.

## 3. Connexion et JWT

1. Le client envoie son e-mail et son mot de passe à `POST /api/auth/login` via HTTPS en production.
2. AuthServiceImpl recherche le salarié avec `findByEmail`. Une absence donne un Optional vide.
3. Le service compare le mot de passe au hash BCrypt. BCrypt utilise un sel et un coût de calcul. On compare les valeurs avec matches, sans déchiffrer le hash.
4. En cas de succès, le service appelle `JwtService.generateToken`. La réponse prévue contient token et type Bearer.
5. Le client transmet ensuite `Authorization: Bearer <jeton>`. Dans Swagger, cliquer sur **Authorize** et coller uniquement le jeton.

**Limite actuelle** — La branche récupérée contient le contrat JwtService. Abdellah doit fournir la signature de production et confirmer la durée de validité. Les tests utilisent une clé temporaire et simulent uniquement l’émission. La fenêtre Authorize a été vérifiée dans Firefox avec une valeur de test. Cela ne prouve pas une connexion réelle en production.

## 4. Chaîne de sécurité et droits

JwtFilter intervient avant UsernamePasswordAuthenticationFilter. Il vérifie la signature et la date d’expiration, puis lit l’e-mail dans sub, l’identifiant dans id et le rôle dans role. Un jeton sans expiration est refusé. Le filtre crée un EmployeePrincipal pour la requête. Le mode stateless oblige le client à présenter son jeton à chaque appel protégé.

| Profil | Exemple autorisé | Exemple refusé |
|---|---|---|
| RH | Lire les employés, gérer les contrats | Annuler le congé d’un salarié |
| MANAGER | Traiter les demandes de son équipe | Décider pour une autre équipe |
| EMPLOYE | Consulter son solde et ses demandes | Consulter les demandes d’un collègue |

La connexion et la documentation sont publiques. Les autres routes non déclarées sont refusées. Une erreur de sécurité contient timestamp, status et message. Un jeton absent, invalide ou expiré donne 401 sur une route protégée. Des identifiants incorrects donnent aussi 401. Un rôle ou un propriétaire incorrect donne 403.

### Exemple à expliquer au tableau

`PATCH /api/employee/{employeeId}/leave-requests/{requestId}/cancel`

Le rôle doit être EMPLOYE. L’identifiant dans le chemin doit correspondre au principal signé. Le contrôleur transmet au service l’identifiant du principal. Le service lit la demande en base et compare son propriétaire. Une demande appartenant à une autre personne reste inchangée. Une demande déjà approuvée donne 409. Une demande personnelle en attente passe à ANNULEE.

## 5. Liquibase et Docker

Liquibase mémorise les changements appliqués. BRF-8 ajoute role et password_hash. Les salariés existants reçoivent EMPLOYE et restent sans mot de passe utilisable. Les comptes de démonstration sont réservés à un profil et un contexte explicites. Leur base PostgreSQL doit être séparée. Les trois adresses sont rh@atlasrh.example, manager@atlasrh.example et employe@atlasrh.example. Le dernier compte dépend du manager. Les empreintes BCrypt sont fournies hors Git.

Docker construit une image à partir du Dockerfile. Docker Compose lance plusieurs services et gère leurs réseaux et volumes. Jenkins conserve son état dans son volume. Le serveur SonarQube utilise un PostgreSQL dédié. Le volume H2 initial reste disponible hors ligne. Utiliser le script ci/sonar-postgres.sh de BRF-12 pour conserver la configuration PostgreSQL.

## 6. Du commit à l’image

1. Jenkins récupère la révision Git et vérifie son SHA. Après le premier lancement, le job prévu interroge Git toutes les cinq minutes.
2. Sur l’agent atlasrh, Maven lance `clean verify`. JUnit exécute les tests unitaires et les tests d’intégration. Jenkins collecte les résultats.
3. JaCoCo mesure le code exécuté. SonarQube importe le XML et analyse le projet. La couverture locale et la note de la Quality Gate sont deux résultats différents.
4. Le webhook informe Jenkins de la fin du calcul. Le pipeline s’arrête en cas d’échec ou après dix minutes sans résultat. Seul le statut OK permet de construire l’image.
5. Sur main uniquement, la publication exige le paramètre PUBLISH_IMAGE et une validation humaine. Jenkins Credentials fournit le jeton Docker Hub. Le pipeline prévoit une étiquette SHA complète et une étiquette latest.

Les chemins de décision ont été simulés. Il reste à réaliser une exécution Jenkins avec les accès privés, un agent connecté, un vrai webhook et un moteur Docker. Aucune image publiée.

## 7. Démonstration

Préparer une copie réunissant les branches de travail. Vérifier la disponibilité du service JWT avant de promettre une connexion en direct. Ne jamais projeter de mot de passe ni de jeton.

| Action | Résultat attendu |
|---|---|
| Ouvrir Swagger puis Authorize | Champ Bearer disponible |
| Appeler une route protégée sans jeton | 401 avec un message JSON |
| Fournir un mauvais mot de passe | 401 sans hash ni jeton |
| Consulter sa propre liste avec un jeton valide | 200 |
| Changer l’identifiant de salarié | 403 |
| Garder son identifiant et choisir une demande étrangère | 403 et statut inchangé |
| Annuler sa demande en attente | 200 et ANNULEE |

Si la signature manque, montrer les tests de PortalSecurityTest et le rapport local. Expliquer clairement la simulation. Ouvrir Jenkins sur le port 8090 et SonarQube sur le port 9000. Montrer uniquement les étapes réellement exécutées.

## 8. Questions possibles

**Pourquoi vérifier le propriétaire si le rôle est correct ?** Deux salariés ont le même rôle. Un seul possède la demande.

**Un JWT cache-t-il son contenu ?** La signature protège l’intégrité. Les informations restent lisibles. Aucun mot de passe dans les claims.

**Pourquoi 401 puis 403 ?** Avec 401, il manque une identité valide. Avec 403, le serveur connaît l’identité et refuse l’action.

**Pourquoi PostgreSQL et H2 ?** H2 isole les tests rapides. PostgreSQL permet de vérifier les migrations sur le moteur utilisé par le projet.

**Pourquoi un SHA en plus de latest ?** Le SHA identifie la révision exacte. latest peut changer.

**Une couverture élevée garantit-elle la qualité ?** Elle indique le code exécuté. Il faut aussi vérifier les résultats, les erreurs et les cas limites.

## 9. Préparation au live coding

Dans atlasrh-api, ouvrir PortalSecurityTest et repérer la méthode cancel. Ajouter un test qui place la demande au statut REFUSEE, tente une annulation par son propriétaire et vérifie 409 puis REFUSEE en base. Expliquer pourquoi le test vide le contexte JPA avant de relire la demande.

```sh
bash mvnw -Dtest=PortalSecurityTest test
bash mvnw clean verify
```

Consulter target/surefire-reports et target/site/jacoco/index.html. Savoir retrouver la ligne de contrôle du propriétaire dans EmployeeLeaveServiceImpl et la règle correspondante dans SecurityConfig.

## 10. Résultats locaux du 24 décembre 2026

Sur une copie de vérification réunissant les modifications des branches, Maven a exécuté 61 tests, dont 16 tests de PortalSecurityTest. Aucun échec, aucune erreur et aucun test ignoré.

| Mesure JaCoCo | Résultat |
|---|---|
| Lignes | 325 sur 357, soit 91,04 % |
| Instructions | 1 804 sur 2 070, soit 87,15 % |
| Branches | 91 sur 132, soit 68,94 % |

Les migrations ont été rejouées sur une base neuve puis sur une base avec un ancien salarié. Le profil demo a chargé trois comptes et les vérifications BCrypt ont réussi. Après redémarrage de PostgreSQL et de SonarQube, Jenkins a retrouvé le même serveur au statut UP. Cinq simulations locales ont vérifié les décisions du pipeline. Ces mesures ne constituent pas un résultat de Quality Gate.
