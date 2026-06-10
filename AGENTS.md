# Agent 工作指引

本仓库为 **JC-AI-Agent 后端**（Spring Boot 3 + Spring AI）。编码、排查、对接前请按下列顺序阅读，避免误读历史规划或重复已实现功能。

---

## 1. 文档入口（必读顺序）

| 顺序 | 文件 | 用途 |
|:---:|:---|:---|
| 1 | [docs/README.md](docs/README.md) | **主索引**：活跃文档 + 已实现能力锚点 |
| 2 | [docs/stage/08-todo.md](docs/stage/08-todo.md) | 未解决问题与 backlog |
| 3 | [docs/SRS.md](docs/SRS.md) | 需求基线（全文较长，按目录读相关章） |
| 4 | [docs/后端设计文档.md](docs/后端设计文档.md) | 稳定架构 |
| 5 | Swagger | `/api/swagger-ui.html` |

活跃 stage 列表：[docs/stage/README.md](docs/stage/README.md)。

---

## 2. 默认不要加载（除非用户 @ 指定路径）

- `docs/stage/archive/**` — 已完成规划与 TTS fix-plan 全文
- `docs/SRS.md` 全文一次性加载 — 先目录，再单章
- `docs/diagrams/*.drawio`

需要考古时，人类/Agent 可按 [docs/stage/archive/README.md](docs/stage/archive/README.md) 用 `git show` 查看；**不要**把 archive 当待办实施。

---

## 3. 代码锚点（按任务类型）

| 任务 | 包/类 |
|:---|:---|
| RAG 对话 | `app/StudyFriend.java`、`rag/` |
| 混合检索 | `rag/retrieval/HybridRetriever.java` |
| 文档上传/索引 | `rag/application/ingestion/`、`DocumentController` |
| Quiz Agent | `agent/quiz/`、`QuizController` |
| 可观测性 | `AgentObservabilityController`、`rag/observability/` |
| 多模型 | `ChatModelRegistry`、`AiModelController` |
| 多租户 | `TenantContextFilter`、`TenantContextHolder` |
| 联网搜索 | `FirecrawlMcpSearchService`、`StudyFriendController` |
| 语音 | `voice/`、[streaming-voice-architecture.md](docs/streaming-voice-architecture.md) |
| 用户/头像 | `UserAvatarController`、`storage/` |

---

## 4. Hibernate 软删除约定

本项目优先用 Hibernate/JPA 统一管理软删除，新增或改造带 `is_delete` / `is_deleted` 删除标记的实体时遵守以下规则：

1. 实体类直接标注 `@SoftDelete(strategy = SoftDeleteType.DELETED, columnName = "...", converter = NumericBooleanConverter.class)`；不要用自定义组合注解包装，Hibernate 不会稳定识别这类元注解。
2. `SMALLINT 0/1` 删除标记统一使用 `NumericBooleanConverter`。如果业务需要暴露删除字段，实体字段映射为只读：`insertable = false, updatable = false`。
3. 业务删除走 `repository.delete(...)` / `deleteById(...)`，不要手写 `setIsDelete(1)`。查询默认依赖 Hibernate 过滤已删除数据。
4. `JdbcTemplate`、native SQL、批处理 SQL 会绕过 Hibernate 软删除，必须显式处理 `is_delete = 0` / `is_deleted = 0`。能用 JPA/JPQL 时优先迁回 Repository。
5. 需要查询或恢复已删除数据时，方法名必须显式包含 `IncludingDeleted` / `restore...`，通常用 native SQL 实现，避免误把越权查询混进普通业务路径。
6. Hibernate 6.6 对软删除实体的 `LAZY` to-one 关联有限制；新增 `@ManyToOne` / `@OneToOne` 指向软删除实体时，优先用 `EAGER` 或改为保存外键 ID，避免运行期映射异常。
7. 新增带删除标记的 JPA 实体时，同步维护 `SoftDeleteMappingTest` 和相关仓储测试。测试清理历史数据时不要依赖 `deleteAll()` 硬删，必要时使用 native SQL 清理测试表。
8. 新增或改造软删除列时，同步维护 `sql/soft_delete_support.sql`，保证已有 PostgreSQL 数据库可以幂等升级。

---

## 5. 配置与环境

- `src/main/resources/application.yml`（`jc-ai-agent.*`）
- [deploy.env](deploy.env)
- 端口 `8525`，API 前缀 `/api`

---

## 6. 文档维护（改代码时）

1. 新规划写在 `docs/stage/`（活跃区），**不要**写进 archive。
2. 功能合并后：`git mv` 到 `docs/stage/archive/`，更新 `docs/README.md` §3 一行。
3. 同步瘦身 `08-todo.md`（删除已完成段落）。

---

## 7. Backlog 摘要

| 项 | 状态 |
|:---|:---:|
| 混合检索 | ✅ |
| ES chunk overlap | ⏳ |
| 模型路由 | ⏳ |
| 流式语音 | 🟡 [stage/10](docs/stage/10-流式语音模块.md) |

详见 [docs/stage/08-todo.md](docs/stage/08-todo.md)。
