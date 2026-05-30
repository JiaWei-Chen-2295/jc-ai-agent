# 问题与待办（Backlog）

> 规划日期：2026-03-30 | 最后同步：2026-05-21
>
> **Agent**：任务入口见根目录 [AGENTS.md](../../AGENTS.md)；全局状态见 [docs/README.md](../README.md)。勿重复已实现项。

---

## 已解决

- [x] **1.** 系统的 fallback decision 不会告知大模型，仅给前端 → 见 `DecisionEngine`、`QuizReActAgent`
- [x] **2.** 前端返回的用户回答无法影响模型输出 → 会话/答题上下文已修复
- [x] **3.** 向量检索失败返回空集合导致无效出题 → `QuizGeneratorTool` 多层降级
- [x] **4.** 新增混合检索（RAG + 关键词）→ [archive/04-混合检索ES迁移规划.md](./archive/04-混合检索ES迁移规划.md)（✅ 已归档）

### 历史问题记录（召回过少导致偏题）

> 例：题目涉及「边缘部分」，召回资料来自计算机网络而非当前知识点。  
> 根因：有效召回过少，Agent 自行生成概念题。

```bash
# 2026-03-09 日志摘录
QuizGeneratorTool : 生成题目: topic=边缘部分
QuizGeneratorTool : 向量检索失败: 租户未选择
QuizGeneratorTool : 向量检索无结果，尝试基于文档元信息生成题目
```

---

## 待办

### [ ] ES 分块 + overlap 策略

规划示例（字符级，待与现有 Token 分块对齐）：

```
chunk1: 0-300
chunk2: 250-550   # overlap = 50
chunk3: 500-800
```

**当前实现**：`TikaDocumentParser` / `PdfDocumentParser` 使用 `TokenTextSplitter`，`chunkSize=800`、`minChunkSizeChars=350`，**无 overlap**。

**代码锚点**：`rag/infrastructure/parser/TikaDocumentParser.java`

---

### [ ] 模型路由

按场景/成本/延迟自动选择模型（非会话级手动切换）。

**已有**：`ChatModelRegistry`、会话 `modelId` 选择、`AiClientFactory` 场景入口。
**进行中规划**：[12-AI模型配置DB与YAML混合规划.md](./12-AI模型配置DB与YAML混合规划.md)。
**缺失**：DB + YAML 混合 catalog 恢复、热更新、后续路由策略与规则引擎。

**代码锚点**：`app/AiModelCatalog.java`、`app/ChatModelRegistry.java`、`controller/AiModelController.java`

---

### [ ] 流式语音（后端 + 前端 SDK）

详情见 **[10-流式语音模块.md](./10-流式语音模块.md)**（含前端 MSE/SSE/WS 需求与后端 Phase 1 状态）。

- 后端：`voice/`、`docs/streaming-voice-architecture.md`
- TTS 修复：✅ 已实施（`cc76742`，考古见 [archive/streaming-voice-tts-streaming-fix-plan.md](./archive/streaming-voice-tts-streaming-fix-plan.md)）
- 前端 SDK：⏳ 未在本仓库
