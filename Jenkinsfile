pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '15'))
    }

    environment {
        MAVEN_OPTS      = '-Dmaven.repo.local=.m2/repository'
        PG_IMAGE        = 'postgres:16-alpine'
        PG_CONTAINER    = "finlogix-ci-pg-${env.BUILD_NUMBER}"
        CI_DB_NAME      = 'finlogix_ci_db'
        CI_DB_USER      = 'finlogix_ci'
        CI_DB_PASSWORD  = 'finlogix_ci_pass'
        IMAGE_TAG       = "finlogix-backend:ci-${env.BUILD_NUMBER}"
    }

    stages {
        stage('1. Checkout & Compile') {
            steps {
                checkout scm
                sh 'java -version'
                sh 'mvn -f backend/pom.xml -B clean test-compile'
            }
        }

        stage('2. Fast Unit Tests (In-Memory Stubs)') {
            steps {
                sh '''
                    mvn -f backend/pom.xml -B test \
                      -Dtest="*ServiceTest,*UtilsTest,CodeGeneratorTest,TransactionManagerTest"
                '''
            }
        }

        stage('3. Start PostgreSQL & Load setup.sql') {
            steps {
                script {
                    // Launch an isolated PostgreSQL container on a free host port
                    sh """
                        docker run -d \
                          --name ${PG_CONTAINER} \
                          -e POSTGRES_DB=${CI_DB_NAME} \
                          -e POSTGRES_USER=${CI_DB_USER} \
                          -e POSTGRES_PASSWORD=${CI_DB_PASSWORD} \
                          -p 127.0.0.1::5432 \
                          ${PG_IMAGE}
                    """

                    // Wait until PostgreSQL accepts connections
                    sh """
                        for i in \$(seq 1 30); do
                          if docker exec ${PG_CONTAINER} pg_isready -U ${CI_DB_USER} -d ${CI_DB_NAME} >/dev/null 2>&1; then
                            echo "PostgreSQL is ready."
                            break
                          fi
                          echo "Waiting for PostgreSQL (\$i/30)..."
                          sleep 1
                        done
                    """

                    // Bootstrap schema, constraints, views, and seed data from setup.sql
                    sh """
                        docker exec -i ${PG_CONTAINER} \
                          psql -v ON_ERROR_STOP=1 -U ${CI_DB_USER} -d ${CI_DB_NAME} \
                          < backend/src/main/resources/sql/setup.sql
                    """

                    // Capture the dynamically assigned host port
                    def hostPort = sh(
                        script: "docker port ${PG_CONTAINER} 5432/tcp | awk -F: '{print \$2}'",
                        returnStdout: true
                    ).trim()

                    env.FINLOGIX_DB_URL      = "jdbc:postgresql://127.0.0.1:${hostPort}/${CI_DB_NAME}"
                    env.FINLOGIX_DB_USER     = env.CI_DB_USER
                    env.FINLOGIX_DB_PASSWORD = env.CI_DB_PASSWORD
                }
            }
        }

        stage('4. Full Suite (DAO, Services & E2E)') {
            steps {
                // DatabaseConfig automatically picks up FINLOGIX_DB_URL / USER / PASSWORD
                sh 'mvn -f backend/pom.xml -B test -Dtest=FinLogixMasterTestSuite'
            }
        }

        stage('5. Package JAR & Verify Containerfile') {
            steps {
                sh 'mvn -f backend/pom.xml -B package -DskipTests'
                sh """
                    if command -v docker >/dev/null 2>&1; then
                        docker build -f Containerfile -t ${IMAGE_TAG} .
                        docker run --rm ${IMAGE_TAG}
                    elif command -v podman >/dev/null 2>&1; then
                        podman build -f Containerfile -t ${IMAGE_TAG} .
                        podman run --rm ${IMAGE_TAG}
                    else
                        echo "Neither docker nor podman found on agent; skipping image verification."
                    fi
                """
            }
        }
    }

    post {
        always {
            // Always destroy the ephemeral DB container and temporary CI image
            sh """
                docker rm -f ${PG_CONTAINER} >/dev/null 2>&1 || true
                docker rmi -f ${IMAGE_TAG} >/dev/null 2>&1 || true
            """
            // Publish JUnit test results in Jenkins UI
            junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
        }
        success {
            archiveArtifacts artifacts: 'backend/target/*.jar', fingerprint: true, allowEmptyArchive: true
        }
    }
}