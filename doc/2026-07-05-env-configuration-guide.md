# 环境变量配置指南

> 日期：2026-07-05
> 项目：multi-tenant-knowledge-base
> 说明：本项目所有敏感配置（API Key、签名密钥等）统一通过环境变量注入，避免硬编码到代码或配置文件中。

---

## 一、环境变量列表

| 变量名 | 必填 | 默认值 | 说明 |
|--------|------|--------|------|
| `DEEPSEEK_API_KEY` | ✅ | — | DeepSeek API 密钥，用于 Chat |
| `ARK_API_KEY` | ✅ | — | 火山引擎 ARK API 密钥，用于 Embedding |
| `DEEPSEEK_BASE_URL` | ❌ | `https://api.deepseek.com` | DeepSeek 服务地址 |
| `ARK_BASE_URL` | ❌ | `https://ark.cn-beijing.volces.com` | 火山引擎服务地址 |
| `JWT_SECRET` | ❌ | `please-change-this-secret-to-a-long-random-string-at-least-32-chars-long` | JWT 签名密钥 |
| `MILVUS_HOST` | ❌ | `localhost` | Milvus 服务地址 |
| `MILVUS_PORT` | ❌ | `19530` | Milvus 服务端口 |
| `SERVER_PORT` | ❌ | `8081` | 应用启动端口 |

## 二、注入方式（推荐 .env 文件）

### 1. 复制模板

```bash
cp .env.example .env
```

### 2. 编辑 .env

```bash
DEEPSEEK_API_KEY=sk-your-deepseek-api-key
ARK_API_KEY=ark-your-ark-api-key

# 可选
# JWT_SECRET=your-long-random-secret
```

### 3. 启动应用

```bash
mvn spring-boot:run
```

应用启动时会自动读取项目根目录的 `.env` 文件，并加载到 `System Property` 中供 `application.yml` 使用。

## 三、其他注入方式

### 方式 A：Shell export

```bash
export DEEPSEEK_API_KEY=sk-xxxx
export ARK_API_KEY=ark-xxxx
mvn spring-boot:run
```

### 方式 B：命令行一次性注入

```bash
DEEPSEEK_API_KEY=sk-xxxx ARK_API_KEY=ark-xxxx mvn spring-boot:run
```

### 方式 C：使用 run.sh 脚本

```bash
./run.sh
```

`run.sh` 启动时会自动读取 `.env` 文件，并完成依赖服务检查、构建、启动。

## 四、优先级

在同一变量多种注入方式并存时，当前实现遵循以下优先级：

1. 已存在的操作系统环境变量 / 命令行传入变量（不会被覆盖）
2. `.env` 文件中的变量（启动类加载时设置到 System Property）
3. `application.yml` 中的默认值

## 五、安全规范

1. **永远不要将真实密钥提交到 Git**
   - `.env` 文件已被 `.gitignore` 忽略
   - 可以提交 `.env.example` 作为模板

2. **生产环境必须修改 `JWT_SECRET`**
   - 默认值为开发便利设置，生产环境应使用至少 32 位的随机字符串

3. **定期轮换 API Key**
   - DeepSeek / 火山引擎控制台均可重新生成 Key

## 六、常见问题

### Q1：启动报错 `未设置 DEEPSEEK_API_KEY 环境变量`

A：请确认 `.env` 文件存在且包含 `DEEPSEEK_API_KEY`，或已通过 `export` 注入。

### Q2：`.env` 修改后没有生效

A：Spring Boot 启动类只在启动时加载一次 `.env`，修改后需要重启应用。

### Q3：IDEA 中运行没有读取 .env

A：IDEA 运行时的 Working Directory 默认是项目根目录，通常可以自动读取。如未生效，可在 Run Configuration 的 Environment variables 中手动配置，或使用 EnvFile 插件。

## 七、相关文件

| 文件 | 作用 |
|------|------|
| `.env.example` | 环境变量模板，可提交到 Git |
| `.env` | 真实环境变量，被 `.gitignore` 忽略 |
| `src/main/resources/application.yml` | 通过 `${VAR:default}` 引用环境变量 |
| `src/main/java/.../MultiTenantKnowledgeBaseApplication.java` | 启动时加载 `.env` |
| `run.sh` | 启动脚本，支持自动读取 `.env` |
