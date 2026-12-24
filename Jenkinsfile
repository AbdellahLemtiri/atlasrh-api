pipeline {
    agent { label 'atlasrh' }
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }
    triggers { pollSCM('H/5 * * * *') }
    parameters {
        booleanParam(name: 'PUBLISH_IMAGE', defaultValue: false, description: 'Request Docker Hub publication on main')
    }
    environment {
        JAVA_HOME = '/opt/jdk17'
        PATH = "/opt/jdk17/bin:${env.PATH}"
    }
    stages {
        stage('Checkout') {
            steps {
                script {
                    def revision = checkout scm
                    env.SOURCE_BRANCH = revision.GIT_BRANCH
                    env.SOURCE_SHA = revision.GIT_COMMIT
                }
                sh 'test "$(git rev-parse HEAD)" = "$SOURCE_SHA"'
            }
        }
        stage('Test') {
            steps {
                dir('atlasrh-api') {
                    sh 'mvn -B clean verify'
                    sh 'test -s target/site/jacoco/jacoco.xml'
                    archiveArtifacts artifacts: 'target/site/jacoco/**'
                }
            }
            post { always { junit 'atlasrh-api/target/surefire-reports/*.xml' } }
        }
        stage('SonarQube') {
            steps {
                dir('atlasrh-api') {
                    withSonarQubeEnv(installationName: 'atlasrh', credentialsId: 'sonar-token') {
                        sh '''
                            set +x
                            export SONAR_TOKEN="${SONAR_AUTH_TOKEN:?Missing Jenkins Sonar credential}"
                            mvn -B org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.projectKey=atlasrh-api -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml
                        '''
                    }
                }
            }
        }
        stage('Quality Gate') {
            steps {
                timeout(time: 10, unit: 'MINUTES') {
                    script {
                        def gate = waitForQualityGate(credentialsId: 'sonar-token')
                        if (gate.status != 'OK') { error("Quality Gate failed: ${gate.status}") }
                    }
                }
            }
        }
        stage('Docker build') {
            steps { sh 'docker build -t "atlasrh-api:$SOURCE_SHA" atlasrh-api' }
        }
        stage('Docker Hub') {
            when {
                expression {
                    params.PUBLISH_IMAGE && env.SOURCE_BRANCH == 'origin/main' &&
                            (!env.BRANCH_NAME || env.BRANCH_NAME == 'main') && !env.CHANGE_ID
                }
            }
            steps {
                timeout(time: 10, unit: 'MINUTES') {
                    input message: "Publish main revision ${env.SOURCE_SHA} to Docker Hub?", ok: 'Publish'
                }
                withCredentials([usernamePassword(credentialsId: 'dockerhub-token',
                        usernameVariable: 'HUB_USER', passwordVariable: 'HUB_TOKEN')]) {
                    sh '''
                        set +x
                        set -eu
                        test "$(git rev-parse HEAD)" = "$SOURCE_SHA"
                        test "$(git rev-parse refs/remotes/origin/main)" = "$SOURCE_SHA"
                        DOCKER_CONFIG=$(mktemp -d)
                        export DOCKER_CONFIG
                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT
                        printf '%s' "$HUB_TOKEN" | docker login --username "$HUB_USER" --password-stdin
                        unset HUB_TOKEN
                        image="$HUB_USER/atlasrh-api"
                        for tag in "$SOURCE_SHA" latest; do
                            docker tag "atlasrh-api:$SOURCE_SHA" "$image:$tag"
                            docker push "$image:$tag"
                        done
                    '''
                }
            }
        }
    }
}
