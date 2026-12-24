# Publication contrôlée

Créer un pipeline depuis le gestionnaire de sources Git, dépôt AtlasRH, branche autorisée et Jenkinsfile à la racine. Après un premier lancement, le déclencheur interroge Git toutes les cinq minutes. Comparer la révision du journal avec le SHA distant. Tester la détection avec une modification autorisée.

Le nœud atlasrh doit joindre le serveur SonarQube et un moteur Docker TLS dédié. Le jeton SonarQube est un secret texte sonar-token. Le secret dockerhub-token est de type nom et mot de passe. Utiliser le nom Docker Hub et un jeton limité à la publication du dépôt atlasrh-api. Restreindre la gestion du job et les validations aux responsables. Ne fournir les identifiants de publication qu’au job de confiance sur main.

La publication reste désactivée par défaut. Après accord explicite, sélectionner PUBLISH_IMAGE pour main et valider manuellement la révision après construction. Les étiquettes sont le SHA complet puis latest. Aucune publication pour une demande de fusion, une branche de fonctionnalité ou une Quality Gate en échec.

Avant publication, contrôler le Jenkinsfile dans le validateur déclaratif, puis exécuter une construction sans publication. Vérifier les tests JUnit, le rapport JaCoCo, la tâche SonarQube, le webhook et les étapes ignorées en cas de refus.
