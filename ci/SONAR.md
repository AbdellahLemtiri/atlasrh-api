# SonarQube avec PostgreSQL

Depuis ci, utiliser `./sonar-postgres.sh up -d sonarqube` pour lancer ou mettre à jour le serveur. L’extension compose.postgres.yaml réutilise le service, le port 9000 et les extensions existantes. Garder ces deux fichiers Compose pour tous les redémarrages. La commande de base seule peut réactiver H2.

Le script crée une seule fois un secret aléatoire dans ~/.config/atlasrh/sonar.env (ou XDG_CONFIG_HOME). Sauvegarder ce fichier en privé avec la base. Ne pas afficher la configuration développée. Vérifier avec `./sonar-postgres.sh config -q`.

Le serveur utilise le service privé sonar-db, la base sonar et le volume sonar_postgres. Les index et journaux utilisent sonar_pg_data et sonar_logs. L’ancien volume sonar_data conserve H2 hors ligne. PostgreSQL est une nouvelle base, sans transfert automatique des utilisateurs, projets, jetons ou paramètres H2. Configurer les accès et le webhook sur le nouveau serveur. Pour revenir à H2 sans supprimer PostgreSQL, arrêter sonarqube avec le script puis exécuter `docker compose --profile analysis up -d sonarqube` avec la configuration de base. Ne jamais utiliser down -v.

Contrôles après démarrage et après redémarrage

```sh
./sonar-postgres.sh ps
./sonar-postgres.sh exec -T jenkins curl -fsS http://sonarqube:9000/api/system/status
./sonar-postgres.sh exec -T sonar-db pg_isready -U sonar -d sonar
```

Attendre le statut UP. Dans Jenkins, utiliser http://sonarqube:9000 et le secret sonar-token. Configurer le webhook vers http://jenkins:8080/sonarqube-webhook/ avec la barre finale. Le port 9000 est réservé à la machine locale.
