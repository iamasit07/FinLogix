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
        CI_DB_NAME      = 'finlogix_test'
        CI_DB_USER      = 'finlogix_ci'
        CI_DB_PASSWORD  = 'finlogix_ci_pass'
        CI_IMAGE_PREFIX = 'finlogix'
    }

    stages {
        stage('1. Checkout & Compile Reactor') {
            steps {
                checkout scm
                sh 'java -version'
                sh 'mvn -f backend/pom.xml -B clean test-compile'
            }
        }

        stage('2. Fast Unit & Web Tests (No DB)') {
            steps {
                sh '''
                    mvn -f backend/pom.xml -B test \
                      -Dtest="*UtilsTest,CodeGeneratorTest,*TokenProviderTest,*InterceptorTest,*ExceptionHandlerTest,*ServiceTest,*RestClientsTest,*WebMvcTest,*ControllerTest"
                '''
            }
        }

        stage('3. Start Ephemeral PostgreSQL & Load setup.sql') {
            steps {
                script {
                    sh """
                        docker run -d \
                          --name ${PG_CONTAINER} \
                          -e POSTGRES_DB=${CI_DB_NAME} \
                          -e POSTGRES_USER=${CI_DB_USER} \
                          -e POSTGRES_PASSWORD=${CI_DB_PASSWORD} \
                          -p 127.0.0.1::5432 \
                          ${PG_IMAGE}
                    """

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

                    sh """
                        docker exec -i ${PG_CONTAINER} \
                          psql -v ON_ERROR_STOP=1 -U ${CI_DB_USER} -d ${CI_DB_NAME} \
                          < backend/sql/setup.sql
                    """

                    def hostPort = sh(
                        script: "docker port ${PG_CONTAINER} 5432/tcp | awk -F: '{print \$2}'",
                        returnStdout: true
                    ).trim()

                    def jdbcUrl = "jdbc:postgresql://127.0.0.1:${hostPort}/${CI_DB_NAME}"
                    env.FINLOGIX_DB_URL      = jdbcUrl
                    env.FINLOGIX_TEST_DB_URL = jdbcUrl
                    env.FINLOGIX_DB_USER     = env.CI_DB_USER
                    env.FINLOGIX_DB_PASSWORD = env.CI_DB_PASSWORD
                }
            }
        }

        stage('4. Full Multi-Module Reactor Test Suite') {
            steps {
                sh 'mvn -f backend/pom.xml -B test'
            }
        }

        stage('5. Package All 6 JARs & Verify Containerfile') {
            steps {
                sh 'mvn -f backend/pom.xml -B package -DskipTests'
                sh """
                    RUNTIME=""
                    if command -v docker >/dev/null 2>&1; then
                        RUNTIME=docker
                    elif command -v podman >/dev/null 2>&1; then
                        RUNTIME=podman
                    else
                        echo "Neither docker nor podman found on agent; skipping image verification."
                    fi

                    if [ -n "\${RUNTIME}" ]; then
                        for spec in \
                            "auth-policy-service:8021" \
                            "inventory-service:8022" \
                            "procurement-service:8023" \
                            "sales-service:8024" \
                            "governance-service:8025" \
                            "analytics-service:8026"
                        do
                            SVC="\${spec%%:*}"
                            PORT="\${spec##*:}"
                            TAG="${CI_IMAGE_PREFIX}-\${SVC}:ci-${BUILD_NUMBER}"
                            echo "Building \${TAG} (port \${PORT})..."
                            \${RUNTIME} build -f Containerfile \
                                --build-arg SERVICE_MODULE="\${SVC}" \
                                --build-arg SERVICE_PORT="\${PORT}" \
                                -t "\${TAG}" .
                            \${RUNTIME} run --rm --entrypoint sh "\${TAG}" -c "test -s /app/app.jar && test -s /app/sql/setup.sql"
                        done
                    fi
                """
            }
        }
    }

    post {
        always {
            sh """
                docker rm -f ${PG_CONTAINER} >/dev/null 2>&1 || true
                for svc in auth-policy-service inventory-service procurement-service sales-service governance-service analytics-service; do
                    docker rmi -f "${CI_IMAGE_PREFIX}-\${svc}:ci-${BUILD_NUMBER}" >/dev/null 2>&1 || true
                    podman rmi -f "${CI_IMAGE_PREFIX}-\${svc}:ci-${BUILD_NUMBER}" >/dev/null 2>&1 || true
                done
            """
            junit allowEmptyResults: true, testResults: 'backend/*/target/surefire-reports/*.xml'
        }
        success {
            archiveArtifacts artifacts: 'backend/*-service/target/*.jar', excludes: 'backend/*-service/target/original-*.jar,backend/*-service/target/*.jar.original', fingerprint: true, allowEmptyArchive: true
        }
    }
}
