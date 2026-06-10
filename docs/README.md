# 文档索引

> 最后整理：2026-05-21

**Coding Agent 请先读仓库根目录 [AGENTS.md](../AGENTS.md)**，再查本页状态表。

本目录按「稳定基线 → 活跃 stage → 归档 → 架构图」分层维护。已完成规划移入 [stage/archive/](./stage/archive/)，**勿在 `stage/` 根目录堆积历史文档**。

---

## 1. 文档分层

| 层级 | 路径 | 作用 |
|:---|:---|:---|
| 需求基线 | [SRS.md](./SRS.md) | 唯一需求规格 |
| 设计基线 | [后端设计文档.md](./后端设计文档.md) | 稳定架构（不写迁移步骤） |
| 部署 | [../README.md](../README.md) | 环境、SQL、启动 |
| **活跃 stage** | [stage/](./stage/)（不含 archive） | 待办、联调、进行中 |
| **归档** | [stage/archive/](./stage/archive/) | 已完成规划；Agent 默认不读 |
| 语音架构 | [streaming-voice-architecture.md](./streaming-voice-architecture.md) | 后端 voice 契约 |
| Agent 指引 | [../AGENTS.md](../AGENTS.md) | 必读顺序与代码锚点 |
| 架构图 | [diagrams/](./diagrams/) | draw.io（Agent 不可读） |

---

## 2. 活跃文档（Agent 可能读取）

| 文件 | 主题 | 状态 |
|:---|:---|:---:|
| [stage/08-todo.md](./stage/08-todo.md) | Backlog | 🟡 |
| [stage/10-流式语音模块.md](./stage/10-流式语音模块.md) | 流式语音 | 🟡 |
| [stage/11-Spring-AI生产级可观测性调研报告.md](./stage/11-Spring-AI生产级可观测性调研报告.md) | Prometheus / Micrometer 可观测性调研 | 📋 |
| [stage/12-AI模型配置DB与YAML混合规划.md](./stage/12-AI模型配置DB与YAML混合规划.md) | AI 模型配置 DB + YAML 混合管理 | 🟡 |
| [stage/13-业务流程与代码对齐.md](./stage/13-业务流程与代码对齐.md) | 业务流程与代码对齐 | 📋 |
| [stage/07-RAG检索可观测前端对接文档.md](./stage/07-RAG检索可观测前端对接文档.md) | RAG Trace 联调 | ✅ 联调用 |
| [stage/09-StudyFriend联网搜索前端对接文档.md](./stage/09-StudyFriend联网搜索前端对接文档.md) | 联网搜索联调 | ✅ 联调用 |
| [stage/03-resume.md](./stage/03-resume.md) | 简历素材 | 参考 |
| [streaming-voice-architecture.md](./streaming-voice-architecture.md) | Voice 架构 | 🟡 Phase 1 |

---

## 3. 已实现能力索引（详情在 archive，此处仅锚点）

| # | 主题 | 代码锚点 | 归档文档 |
|:---:|:---|:---|:---|
| 01 | Quiz JPA | `model/entity/quiz/*` | [archive/01-JPA实施规划.md](./stage/archive/01-JPA实施规划.md) |
| 02 | OSS 头像 | `UserAvatarController`、`storage/oss/` | [archive/02-用户头像-OSS前端直传.md](./stage/archive/02-用户头像-OSS前端直传.md) |
| 04 | 混合检索 | `HybridRetriever`、`HybridSearchVectorStore` | [archive/04-混合检索ES迁移规划.md](./stage/archive/04-混合检索ES迁移规划.md) |
| 05 | RAG Benchmark | `RagBenchmarkService` | [archive/05-文档向量化可观测.md](./stage/archive/05-文档向量化可观测.md) |
| 06 | Agent 可观测 | `AgentObservabilityController` | [archive/06-Agent可观测性接口实现规划.md](./stage/archive/06-Agent可观测性接口实现规划.md) |
| — | TTS 双向流 | `AliyunTtsProvider`（`cc76742`） | [archive/streaming-voice-tts-streaming-fix-plan.md](./stage/archive/streaming-voice-tts-streaming-fix-plan.md) |

找回历史全文：[stage/archive/README.md](./stage/archive/README.md)。

---

## 4. 核心能力 ↔ 代码（简图）

```
SRS.md → 后端设计文档.md
              ↓
StudyFriend / rag / agent/quiz / voice / websearch
              ↓
联调: stage/07、09  |  待办: stage/08、10  |  Swagger
```

---

## 5. 文档维护约定

1. 新功能：`SRS.md` → `stage/NN-主题.md`（活跃）→ 完成后 **`git mv` 到 `stage/archive/`** → 更新本表 §3 一行。
2. 关闭待办：删改 `08-todo.md` 中对应段落，勿只打勾留全文。
3. **禁止**向 `后端设计文档.md` 粘贴长篇实施过程。
4. 归档说明与 `git show` 示例见 [stage/archive/README.md](./stage/archive/README.md)。

---

## 6. 其他

| 文件 | 说明 |
|:---|:---|
| [亮点.md](./亮点.md) | 简历索引 → `stage/03-resume.md` |
| [loveapp/README.md](./loveapp/README.md) | 历史学习代码 |
| [learning/mcp-image-search.md](./learning/mcp-image-search.md) | MCP 图搜练手（独立仓库） |
