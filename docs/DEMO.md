# Comptes de démonstration

Utiliser une base PostgreSQL réservée à la démonstration. Les comptes existants reçoivent le rôle EMPLOYE et un hash nul. Ils restent sans accès par mot de passe avant attribution individuelle.

Exécuter une seule fois `python3 scripts/demo-hashes.py` avec le module Python bcrypt. Saisir trois mots de passe distincts dans le terminal privé. Le fichier hors dépôt contient uniquement des empreintes BCrypt. Ne pas activer la trace du shell.

```sh
source ~/.config/atlasrh/demo.env
export SPRING_PROFILES_ACTIVE=demo
```

Configurer DB_URL, DB_USERNAME et DB_PASSWORD pour la base de démonstration avant le démarrage. Conserver les mêmes empreintes pour les redémarrages de cette base afin de préserver le checksum Liquibase. Le profil demo sélectionne un changelog distinct avec le contexte explicite demo. Une collision de nom, matricule ou e-mail annule les insertions sans remplacer de compte.

| Compte | Rôle |
|---|---|
| rh@atlasrh.example | RH |
| manager@atlasrh.example | MANAGER |
| employe@atlasrh.example | EMPLOYE rattaché au manager |

Configurer JWT_SECRET dans l’environnement privé du serveur avec une clé aléatoire forte de 32 caractères minimum. JWT_EXPIRATION_MS vaut 3 600 000 par défaut, soit une heure. Ne pas afficher la clé ni les jetons.

Définir DB_PASSWORD dans l’environnement privé pour Docker Compose et Spring Boot. Pour une base existante, fournir sa valeur actuelle. Docker ne change pas le mot de passe d’un volume déjà initialisé. Pour le plugin Maven Liquibase, fournir le paramètre liquibase.password dans une configuration Maven privée. Aucun mot de passe par défaut dans les fichiers de cette branche.
