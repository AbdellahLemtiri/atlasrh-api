# Local Jenkins and SonarQube

Run these commands from the ci directory. The web ports bind to loopback. The named volumes retain the controller and analysis data across restarts.

```sh
docker compose --profile analysis up -d jenkins sonarqube
docker compose --profile build build agent
docker compose exec -T jenkins curl -fsS http://sonarqube:9000/api/system/status
```

## First launch

1. Open http://localhost:8090 and complete the Jenkins setup wizard privately. The initial unlock file is /var/jenkins_home/secrets/initialAdminPassword inside the controller. Create an administrator account, set controller executors to zero and install workflow-aggregator, git, junit and sonar.
2. Register a permanent inbound WebSocket agent named and labelled `atlasrh` with one executor and remote root `/home/jenkins/agent`. Supply JENKINS_SECRET privately in the Compose environment. The agent runs remoting on Java 21 and Maven builds on Java 17.
3. Set BUILDER_URL to a dedicated TLS Docker daemon reachable from the agent. Set BUILDER_CERTS to a directory outside Git containing readable ca.pem, cert.pem and key.pem. Only trusted jobs should control this builder. Start the agent with `docker compose --profile build up -d agent`.
4. Complete SonarQube setup at http://localhost:9000. The embedded database is for local evaluation only. Create project `atlasrh-api`, assign its Quality Gate and configure a webhook to `http://jenkins:8080/sonarqube-webhook/` including the trailing slash.
5. Store the project analysis token as Jenkins Secret Text with ID `sonar-token`. Under Manage Jenkins → System configure the SonarQube server named `atlasrh` with URL `http://sonarqube:9000` and that credential.
6. Create a Pipeline from SCM using the repository URL, approved branch and root Jenkinsfile. Use a Jenkins SCM credential if needed. Confirm the checkout revision in the build log.

## Verification

Check the JUnit results and SonarQube import of target/site/jacoco/jacoco.xml. A scanner error, a ten-minute webhook timeout or any non-OK gate must stop the build before Docker. Exercise both passing and failing gates on a disposable project before relying on enforcement. Back up the Jenkins home volume privately.
