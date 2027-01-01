def appDir = 'server'

pipeline {
    agent any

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
        string(name: 'APP_VERSION', defaultValue: '1.0.0', description: '与 pom.xml 中的版本一致，例如 1.0.0')
        booleanParam(name: 'DEPLOY', defaultValue: false, description: '是否发布后端 jar 到远程服务器')
        string(name: 'DEPLOY_HOST', defaultValue: '', description: '远程部署主机 IP/域名')
        string(name: 'DEPLOY_USER', defaultValue: 'yuedian', description: '远程部署 SSH 用户')
        string(name: 'DEPLOY_PATH', defaultValue: '/opt/yuedian', description: '远程部署根目录')
        string(name: 'SERVICE_NAME', defaultValue: 'yuedian', description: '远程 systemd 服务名')
        string(name: 'HEALTH_URL', defaultValue: 'http://127.0.0.1:8080/api/public/health', description: '远程健康检查地址')
    }

    environment {
        JAR_NAME = "yuedian-server-${params.APP_VERSION}.jar"
        DEPLOY_HOST = "${params.DEPLOY_HOST}"
        DEPLOY_USER = "${params.DEPLOY_USER}"
        DEPLOY_PATH = "${params.DEPLOY_PATH}"
        SERVICE_NAME = "${params.SERVICE_NAME}"
        HEALTH_URL = "${params.HEALTH_URL}"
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

        stage('Test and Package') {
            steps {
                dir(appDir) {
                    sh 'mvn -B clean package'
                    sh 'test -f "target/$JAR_NAME"'
                }
            }
        }

        stage('Deploy Server') {
            when {
                expression { params.DEPLOY && params.DEPLOY_HOST?.trim() }
            }
            steps {
                // 使用 Credentials Binding 的 sshUserPrivateKey，不依赖 SSH Agent 插件。
                withCredentials([
                    sshUserPrivateKey(
                        credentialsId: env.SSH_CREDENTIALS,
                        keyFileVariable: 'SSH_KEY'
                    )
                ]) {
                    dir(appDir) {
                        sh '''
                            scp -i "$SSH_KEY" -o IdentitiesOnly=yes -o StrictHostKeyChecking=no \
                              "target/$JAR_NAME" \
                              "$DEPLOY_USER@$DEPLOY_HOST:$DEPLOY_PATH/server/$JAR_NAME.new"

                            ssh -i "$SSH_KEY" -o IdentitiesOnly=yes -o StrictHostKeyChecking=no \
                              "$DEPLOY_USER@$DEPLOY_HOST" \
                              "cd '$DEPLOY_PATH/server' && \
                               mkdir -p backup && \
                               if [ -f '$JAR_NAME' ]; then cp '$JAR_NAME' 'backup/$JAR_NAME.$BUILD_TAG'; fi && \
                               mv '$JAR_NAME.new' '$JAR_NAME' && \
                               sudo systemctl restart '$SERVICE_NAME' && \
                               sleep 4 && \
                               sudo systemctl is-active --quiet '$SERVICE_NAME' && \
                               curl -fsS '$HEALTH_URL' >/dev/null"
                        '''
                    }
                }
            }
        }
    }

    post {
        success {
            echo "Server build succeeded. Jar: ${env.JAR_NAME}"
        }
        failure {
            echo 'Server build/deploy failed. Check Maven tests, SSH access, systemd, or health check.'
        }
    }
}
