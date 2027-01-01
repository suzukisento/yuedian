def appDir = 'server'

pipeline {
    agent { label 'docker' }

    options {
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 45, unit: 'MINUTES')
    }

    // GitHub 推送触发。Jenkins 需要安装 GitHub 插件。
    triggers {
        githubPush()
    }

    parameters {
        string(name: 'REGISTRY', defaultValue: 'registry.example.com', description: '镜像仓库地址，不要带末尾 /')
        string(name: 'IMAGE_TAG', defaultValue: '1.0.0', description: '后端镜像标签，例如 1.0.0')
        booleanParam(name: 'DEPLOY', defaultValue: false, description: '是否发布后端到远程 Docker 主机')
        string(name: 'DEPLOY_HOST', defaultValue: '', description: '远程部署主机 IP/域名')
        string(name: 'DEPLOY_USER', defaultValue: 'yuedian', description: '远程部署 SSH 用户')
        string(name: 'DEPLOY_PATH', defaultValue: '/opt/yuedian', description: '远程 docker-compose 目录')
    }

    environment {
        DOCKER_BUILDKIT = '1'
        REGISTRY = "${params.REGISTRY}"
        IMAGE_TAG = "${params.IMAGE_TAG}"
        DEPLOY_HOST = "${params.DEPLOY_HOST}"
        DEPLOY_USER = "${params.DEPLOY_USER}"
        DEPLOY_PATH = "${params.DEPLOY_PATH}"
        SERVER_IMAGE = "${params.REGISTRY}/yuedian-server"
        REGISTRY_CREDENTIALS = 'yuedian-registry'
        SSH_CREDENTIALS = 'yuedian-prod-ssh'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git rev-parse --short HEAD'
            }
        }

        stage('Detect Project Root') {
            steps {
                script {
                    // 独立后端仓库：pom.xml 在仓库根目录；
                    // 前后端同仓库：pom.xml 在 server 子目录。
                    appDir = fileExists('pom.xml') ? '.' : 'server'
                }
            }
        }

        stage('Backend Tests') {
            steps {
                dir(appDir) {
                    sh '''
                        docker run --rm \
                          -v "$PWD:/workspace" \
                          -v "$HOME/.m2:/root/.m2" \
                          -w /workspace \
                          maven:3.9-eclipse-temurin-17 \
                          mvn -B test
                    '''
                }
            }
        }

        stage('Build Server Image') {
            steps {
                dir(appDir) {
                    sh 'docker build --pull -t "$SERVER_IMAGE:$IMAGE_TAG" .'
                }
            }
        }

        stage('Push Server Image') {
            steps {
                withCredentials([
                    usernamePassword(
                        credentialsId: env.REGISTRY_CREDENTIALS,
                        usernameVariable: 'REGISTRY_USER',
                        passwordVariable: 'REGISTRY_PASS'
                    )
                ]) {
                    sh '''
                        echo "$REGISTRY_PASS" | docker login "$REGISTRY" -u "$REGISTRY_USER" --password-stdin
                        docker push "$SERVER_IMAGE:$IMAGE_TAG"
                    '''
                }
            }
        }

        stage('Deploy Server') {
            when {
                expression { params.DEPLOY && params.DEPLOY_HOST?.trim() }
            }
            steps {
                sshagent(credentials: [env.SSH_CREDENTIALS]) {
                    sh '''
                        ssh -o StrictHostKeyChecking=no \
                          "$DEPLOY_USER@$DEPLOY_HOST" \
                          "cd '$DEPLOY_PATH' && \
                           REGISTRY='$REGISTRY' IMAGE_TAG='$IMAGE_TAG' \
                           docker compose -f docker-compose.yml -f docker-compose.ci.yml pull server && \
                           REGISTRY='$REGISTRY' IMAGE_TAG='$IMAGE_TAG' \
                           docker compose -f docker-compose.yml -f docker-compose.ci.yml up -d --no-build server"
                    '''
                }
            }
        }
    }

    post {
        success {
            echo "Server build succeeded. Image: ${env.SERVER_IMAGE}:${env.IMAGE_TAG}"
        }
        failure {
            echo 'Server build failed. Check Maven tests, Docker build, registry login, or remote docker compose.'
        }
    }
}
