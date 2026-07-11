#!/bin/bash
# ============================================================================
# Multi-Tenant Knowledge Base — 启动脚本
# ============================================================================
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

# ---------- 颜色输出 ----------
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

log_info()  { echo -e "${GREEN}[INFO]${NC}  $*"; }
log_warn()  { echo -e "${YELLOW}[WARN]${NC}  $*"; }
log_error() { echo -e "${RED}[ERROR]${NC} $*"; }

# ---------- 环境变量 ----------
# 如存在 .env 文件，先加载其中的变量（不覆盖已 export 的变量）
if [ -f "$SCRIPT_DIR/.env" ]; then
    log_info "从 .env 文件加载环境变量..."
    # shellcheck source=/dev/null
    set -a
    # shellcheck source=/dev/null
    . "$SCRIPT_DIR/.env"
    set +a
fi

export DEEPSEEK_API_KEY="${DEEPSEEK_API_KEY:-}"
export DEEPSEEK_BASE_URL="${DEEPSEEK_BASE_URL:-https://api.deepseek.com}"
export ARK_API_KEY="${ARK_API_KEY:-}"
export ARK_BASE_URL="${ARK_BASE_URL:-https://ark.cn-beijing.volces.com}"
export MILVUS_HOST="${MILVUS_HOST:-localhost}"
export MILVUS_PORT="${MILVUS_PORT:-19530}"
export JWT_SECRET="${JWT_SECRET:-please-change-this-secret-to-a-long-random-string-at-least-32-chars-long}"
export SERVER_PORT="${SERVER_PORT:-8081}"

# JVM 参数
# -Xms512m -Xmx1024m: 堆内存 512M~1G
# -XX:+UseG1GC: G1 垃圾回收器
# -XX:+HeapDumpOnOutOfMemoryError: OOM 时自动生成 heap dump（输出到 logs/）
# -XX:HeapDumpPath: heap dump 输出路径
JVM_OPTS="${JVM_OPTS:--Xms512m -Xmx1024m -XX:+UseG1GC \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=logs/heapdump.hprof \
  -Dfile.encoding=UTF-8}"

# ---------- 前置检查 ----------
check_java() {
    if ! command -v java &>/dev/null; then
        log_error "未找到 java 命令，请安装 JDK 21+"
        exit 1
    fi

    local java_version
    java_version=$(java -version 2>&1 | head -1 | grep -oP '\d+' | head -1)
    if [ "$java_version" -lt 21 ]; then
        log_error "需要 JDK 21+，当前版本: $(java -version 2>&1 | head -1)"
        exit 1
    fi
    log_info "Java 版本: $(java -version 2>&1 | head -1)"
}

check_maven() {
    if ! command -v mvn &>/dev/null; then
        if [ -f "$SCRIPT_DIR/mvnw" ]; then
            MVN_CMD="$SCRIPT_DIR/mvnw"
            log_info "使用 Maven Wrapper"
        else
            log_error "未找到 mvn 命令，且无 mvnw，请安装 Maven 3.9+"
            exit 1
        fi
    else
        MVN_CMD="mvn"
        log_info "Maven: $(mvn --version 2>&1 | head -1)"
    fi
}

check_docker() {
    if ! command -v docker &>/dev/null; then
        log_error "未找到 docker 命令，请安装 Docker"
        exit 1
    fi
    log_info "Docker: $(docker --version)"
}

check_env() {
    local missing=0
    if [ -z "$DEEPSEEK_API_KEY" ]; then
        log_error "未设置 DEEPSEEK_API_KEY 环境变量"
        missing=1
    fi
    if [ -z "$ARK_API_KEY" ]; then
        log_error "未设置 ARK_API_KEY 环境变量"
        missing=1
    fi
    if [ "$missing" -eq 1 ]; then
        log_error "请先配置上述环境变量后再启动"
        exit 1
    fi
}

# ---------- 启动 Docker 依赖服务 ----------
start_docker_services() {
    log_info "启动 Docker 依赖服务（前台模式，可观察日志）..."
    log_info "提示: 按 Ctrl+C 停止所有服务，或在另一个终端执行 docker compose down"

    # 先确保没有残留容器
    docker compose down 2>/dev/null || true

    # 前台启动 docker compose（不 detach，方便查看启动日志）
    # 使用后台子进程启动，让脚本可以等待健康检查
    docker compose up &
    COMPOSE_PID=$!

    log_info "等待依赖服务健康检查通过..."
    wait_for_mysql
    wait_for_milvus

    log_info "所有依赖服务已就绪"
}

wait_for_mysql() {
    local max_wait=60
    local waited=0
    log_info "等待 MySQL 就绪（最多 ${max_wait}s）..."
    while [ $waited -lt $max_wait ]; do
        if docker exec knowledge-mysql mysqladmin ping -h localhost -u test -ptest --silent 2>/dev/null; then
            log_info "MySQL 已就绪 (耗时 ${waited}s)"
            return 0
        fi
        sleep 3
        waited=$((waited + 3))
    done
    log_error "MySQL 启动超时"
    exit 1
}

wait_for_milvus() {
    local max_wait=120
    local waited=0
    log_info "等待 Milvus 就绪（最多 ${max_wait}s）..."
    while [ $waited -lt $max_wait ]; do
        if curl -sf http://localhost:9091/healthz >/dev/null 2>&1; then
            log_info "Milvus 已就绪 (耗时 ${waited}s)"
            return 0
        fi
        sleep 5
        waited=$((waited + 5))
    done
    log_error "Milvus 启动超时"
    exit 1
}

# ---------- 构建 ----------
build() {
    log_info "开始构建项目..."
    $MVN_CMD clean package -DskipTests -q
    if [ $? -ne 0 ]; then
        log_error "构建失败"
        exit 1
    fi
    log_info "构建成功"
}

# ---------- 启动应用 ----------
run() {
    local jar_file
    jar_file=$(find target -maxdepth 1 -name "*.jar" ! -name "*sources*" | head -1)

    if [ -z "$jar_file" ]; then
        log_error "未找到可执行 JAR 文件，请先构建"
        exit 1
    fi

    # 创建日志目录
    mkdir -p logs

    log_info "============================================"
    log_info "启动应用: $jar_file"
    log_info "端口: $SERVER_PORT"
    log_info "MySQL: localhost:3306"
    log_info "Milvus: $MILVUS_HOST:$MILVUS_PORT"
    log_info "DEEPSEEK_API_KEY: ${DEEPSEEK_API_KEY:0:20}..."
    log_info "ARK_API_KEY: ${ARK_API_KEY:0:20}..."
    log_info "============================================"

    java $JVM_OPTS -jar "$jar_file"
}

# ---------- 帮助 ----------
usage() {
    cat <<EOF
用法: $0 [选项]

选项:
  -s, --skip-build       跳过构建，直接启动已有 JAR
  -b, --build-only       仅构建，不启动
  --skip-docker           跳过 Docker 依赖服务启动
  -h, --help             显示帮助

环境变量:
  支持以下任一方式注入：
  1. 项目根目录 .env 文件（推荐，默认加载）
  2. 当前 shell export 的环境变量
  3. 命令行一次性传入 KEY=VALUE ./run.sh

  DEEPSEEK_API_KEY       DeepSeek API 密钥（必填）
  ARK_API_KEY            火山引擎 ARK API 密钥（doubao embedding，必填）
  DEEPSEEK_BASE_URL      DeepSeek base-url (默认: https://api.deepseek.com)
  ARK_BASE_URL           火山引擎 base-url (默认: https://ark.cn-beijing.volces.com)
  MILVUS_HOST            Milvus 服务地址 (默认: localhost)
  MILVUS_PORT            Milvus 服务端口 (默认: 19530)
  JWT_SECRET             JWT 签名密钥
  SERVER_PORT            应用端口 (默认: 8081)
  JVM_OPTS               JVM 参数

示例:
  # 方式一（推荐）：使用 .env 文件
  cp .env.example .env
  # 编辑 .env 填入真实 key
  ./run.sh

  # 方式二：export 后启动
  export DEEPSEEK_API_KEY=sk-xxxx
  export ARK_API_KEY=ark-xxxx
  ./run.sh

  # 方式三：一次性注入
  DEEPSEEK_API_KEY=sk-xxxx ARK_API_KEY=ark-xxxx ./run.sh

  # 跳过构建直接启动
  ./run.sh -s

  # 跳过 Docker（已手动启动依赖服务）
  ./run.sh --skip-docker

  # 仅构建
  ./run.sh -b
EOF
}

# ---------- 主流程 ----------
SKIP_BUILD=false
BUILD_ONLY=false
SKIP_DOCKER=false

while [[ $# -gt 0 ]]; do
    case "$1" in
        -s|--skip-build) SKIP_BUILD=true; shift ;;
        -b|--build-only) BUILD_ONLY=true; shift ;;
        --skip-docker)   SKIP_DOCKER=true; shift ;;
        -h|--help)       usage; exit 0 ;;
        *)               log_error "未知参数: $1"; usage; exit 1 ;;
    esac
done

check_java
check_maven

check_env

if [ "$SKIP_DOCKER" = false ]; then
    check_docker
    start_docker_services
fi

if [ "$SKIP_BUILD" = false ]; then
    build
fi

if [ "$BUILD_ONLY" = true ]; then
    log_info "构建完成，跳过启动"
    exit 0
fi

run
