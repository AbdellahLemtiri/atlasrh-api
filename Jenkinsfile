pipeline {
    agent { label 'atlasrh' }
    environment {
        JAVA_HOME = '/opt/jdk17'
        PATH = "/opt/jdk17/bin:${env.PATH}"
    }
    stages {
        stage('Test') {
            steps {
                dir('atlasrh-api') {
                    sh 'mvn -B clean verify'
                    sh 'test -s target/site/jacoco/jacoco.xml'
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
            steps { sh 'docker build -t atlasrh-api:$BUILD_NUMBER atlasrh-api' }
        }
    }
}
