# AI 模型配置 DB + YAML 混合管理规划

> 规划日期：2026-05-30
> 状态：待实施
> 代码锚点：`app/AiModelCatalog.java`、`app/ChatModelRegistry.java`、`app/AiClientFactory.java`、`controller/AiModelController.java`、`model/entity/AiModelConfig.java`

---

## 1. 背景

当前已完成第一步统一：业务侧 LLM 调用收敛到 `AiClientFactory`，模型和场景可由 `jc-ai-agent.ai` YAML 配置驱动，长 prompt 模板放在 `src/main/resources/prompts/**`。

但原先项目已经有 `ai_model_config` 数据表和管理员模型管理接口。纯 YAML 方案虽然利于部署审计和环境兜底，但会削弱后台在线管理能力，尤其是：

- 管理员无法在线新增、启停、调整模型。
- 修改模型配置需要发版或重启。
- 前端模型列表不能完全由运营配置控制。
- 数据库中已有模型配置被闲置，旧后台接口语义被削弱。

因此下一阶段目标是恢复数据库配置能力，同时保留 YAML 作为兜底。

---

## 2. 已确认边界

### 2.1 范围内

- 数据库管理模型全部字段。
- YAML 作为兜底配置源。
- 恢复管理员模型 CRUD。
- 支持配置热更新。
- prompt 模板继续放文件中。
- 场景路由暂时继续由代码或 YAML 管理，不在本阶段做特殊改造。
- 禁用模型按不可用处理。
- 配置错误时明确报错。

### 2.2 暂不做

- 租户级或用户级模型权限。
- prompt 内容入库。
- 场景路由后台管理。
- API Key 密钥治理完整方案。

### 2.3 单独记录的后续议题

API Key 仍倾向加密保存，但密钥管理需要单独规划：

- `JC_API_KEY_MASTER_SECRET` 主密钥强度和保管方式。
- 主密钥轮换策略。
- 解密失败时的模型禁用或报错策略。
- 管理员更新时 `apiKeyPlain` 留空是否保留旧密钥。
- 前端仅展示脱敏字段 `apiKeyMasked`。
- 是否同时支持 `apiKeyEnv` 和 `apiKeyEnc`。

本阶段可以先保留现有 `api_key_enc` 设计，但不要把密钥轮换、审计、KMS 接入混进同一个改造。

---

## 3. 目标架构

### 3.1 配置源

```text
YAML:
  jc-ai-agent.ai.models   兜底模型配置
  jc-ai-agent.ai.scenes   场景路由配置
  prompts/**              prompt 模板文件

DB:
  ai_model_config          管理员可维护的模型配置

Runtime:
  AiModelCatalog           合并 YAML + DB
  ChatModelRegistry        按 modelId 创建/缓存 ChatModel
  AiClientFactory          按 scene 创建 ChatClient/ChatModel
```

### 3.2 调用链

```text
业务代码
  -> AiClientFactory(sceneKey, modelOverride)
  -> AiModelCatalog.resolve(...)
  -> ChatModelRegistry.resolve(modelId)
  -> Spring AI ChatModel / ChatClient
```

业务代码不直接访问 `AiModelConfigRepository`，避免再次分裂。

---

## 4. DB + YAML 合并规则

### 4.1 基本规则

运行时模型目录由 DB 和 YAML 合并得到：

```text
DB 模型配置优先
YAML 模型配置兜底
```

同一个 `modelId` 同时存在时：

```text
DB 记录覆盖 YAML 记录
```

DB 不存在某个 `modelId` 时：

```text
使用 YAML 中的模型配置
```

### 4.2 禁用规则

如果 DB 中存在同 `modelId` 且 `enabled=false`：

```text
模型视为禁用，即使 YAML 中 enabled=true
```

这可以支持“禁用 YAML 兜底模型”的场景。

### 4.3 删除规则

删除 DB 记录时：

- 如果 YAML 不存在同 `modelId`，模型从运行时目录消失。
- 如果 YAML 存在同 `modelId`，模型会回退为 YAML 兜底配置。

因此：

- 想恢复 YAML 默认行为：删除 DB 覆盖记录。
- 想禁用 YAML 模型：保留 DB 覆盖记录并设置 `enabled=false`。

### 4.4 字段级合并规则

建议不做字段级合并。

原因：

- 用户已确认 DB 管理模型全部字段。
- 字段级 fallback 容易导致线上实际配置难以解释。
- 管理后台看到的配置应当等于运行时使用的配置。

因此同 `modelId` 命中 DB 后，整条模型定义来自 DB。

---

## 5. 数据模型规划

### 5.1 现有表

现有 `ai_model_config` 已包含主要字段：

- `id`
- `provider`
- `model_id`
- `model_name`
- `display_name`
- `base_url`
- `completions_path`
- `api_key_enc`
- `max_tokens`
- `temperature`
- `description`
- `icon_url`
- `enabled`
- `sort_order`
- `created_at`
- `updated_at`

### 5.2 建议补充字段

建议新增：

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `api_key_env` | varchar(128) | 可选，允许 DB 配置引用环境变量 |

是否新增该字段取决于 API Key 专项最终结论。即便主路径采用 `api_key_enc`，保留 `api_key_env` 也有价值：

- 生产环境可继续通过密钥管理平台注入环境变量。
- 本地和测试环境不需要写入真实密钥。
- 迁移 YAML 配置到 DB 时信息不丢失。

### 5.3 运行时模型定义

建议新增内部不可变结构，例如：

```java
record AiModelDefinition(
        Long id,
        String source,
        String modelId,
        String provider,
        String modelName,
        String displayName,
        String baseUrl,
        String completionsPath,
        String apiKeyEnv,
        String apiKeyEnc,
        Double temperature,
        Integer maxTokens,
        String description,
        String iconUrl,
        boolean enabled,
        int sortOrder
) {}
```

`source` 取值：

- `DB`
- `YAML`

---

## 6. 服务设计

### 6.1 AiModelCatalog

职责调整为：

- 从 YAML 读取兜底模型。
- 从 DB 读取管理员模型。
- 合并为运行时快照。
- 提供模型列表、启用模型校验、场景模型解析。
- 支持刷新。

建议内部维护：

```java
AtomicReference<ModelCatalogSnapshot> snapshot;
```

启动时加载一次，DB 更新后刷新。

### 6.2 ModelCatalogSnapshot

快照内容建议包括：

```text
Map<String, AiModelDefinition> modelsById
List<AiModelDefinition> publicModels
List<AiModelDefinition> adminModels
Instant refreshedAt
```

好处：

- 请求路径无需每次查 DB。
- 热更新时原子替换。
- 避免并发读写导致半更新状态。

### 6.3 ChatModelRegistry

继续作为 ChatModel 缓存层。

调整点：

- 不再只读取 YAML properties。
- 改为从 `AiModelCatalog.requireEnabledModel(modelId)` 获取合并后的模型定义。
- DB 更新后需要 `evict(modelId)` 或 `evictAll()`。

缓存策略：

- 单模型更新：优先 `evict(modelId)`。
- 删除、批量导入、主密钥变化：使用 `evictAll()`。

### 6.4 AiClientFactory

保持当前职责：

- 按 scene 解析模型。
- 应用模型和 scene options。
- 渲染 system/user prompt。

本阶段不改 prompt 存储方式。

---

## 7. 热更新设计

管理员写操作完成后：

```text
1. 校验请求参数
2. 保存 DB
3. 提交事务
4. 刷新 AiModelCatalog snapshot
5. 清理 ChatModelRegistry 缓存
```

建议使用事务提交后事件：

```java
@TransactionalEventListener(phase = AFTER_COMMIT)
```

避免事务未提交时刷新读到旧数据。

### 7.1 更新类型

| 操作 | Catalog 刷新 | ChatModel 缓存 |
|:---|:---:|:---|
| 新增模型 | 是 | 无需 evict，或 evictAll 简化 |
| 更新模型 | 是 | evict(modelId) |
| 启停模型 | 是 | evict(modelId) |
| 删除模型 | 是 | evict(modelId) |
| 批量导入 | 是 | evictAll() |

---

## 8. API 规划

### 8.1 公开接口

#### GET `/ai/models`

返回合并后的启用模型。

行为：

- DB enabled=true 模型返回。
- YAML enabled=true 且未被 DB 覆盖的模型返回。
- DB enabled=false 覆盖 YAML 时不返回。

### 8.2 管理接口

#### GET `/ai/admin/models`

返回合并后的全部模型。

建议 VO 增加：

```java
private String source; // DB / YAML
```

YAML 来源模型：

- `id=null`
- `source=YAML`
- 可展示
- 不能直接用现有 `{id}` 更新

#### POST `/ai/admin/models`

创建 DB 模型。

如果 `modelId` 与 YAML 模型重名，则创建 DB 覆盖记录。

#### PUT `/ai/admin/models/{id}`

更新 DB 模型。

要求：

- `id` 必须存在于 DB。
- 不支持直接更新 YAML 来源模型。

#### PATCH `/ai/admin/models/{id}/toggle`

启用或禁用 DB 模型。

禁用后：

- 当前模型不可用于新请求。
- 旧会话如果继续指定该模型，请求时报“模型不可用或未启用”。

#### DELETE `/ai/admin/models/{id}`

删除 DB 模型。

注意：

- 如果 YAML 存在同 `modelId`，删除后会回退到 YAML。
- 如果想禁用 YAML 兜底模型，不应删除 DB 覆盖记录，而应禁用。

### 8.3 可选增强接口

后续可考虑增加：

```text
POST /ai/admin/models/{modelId}/promote-yaml
```

含义：把 YAML 兜底模型复制为 DB 记录，方便后台接管。

本阶段不强制实现。

---

## 9. 错误与禁用语义

### 9.1 模型不存在

请求指定不存在的 `modelId`：

```text
抛出 BusinessException(NOT_FOUND_ERROR, "模型不存在: {modelId}")
```

### 9.2 模型被禁用

请求指定 disabled 模型：

```text
抛出 BusinessException(NOT_FOUND_ERROR 或 PARAMS_ERROR, "模型不可用或未启用: {modelId}")
```

### 9.3 配置不完整

OpenAI 兼容模型缺少 `baseUrl`、`modelName`、API Key 来源时：

```text
请求时报错，不自动 fallback 到其他模型
```

原因：

- 自动 fallback 可能造成成本、隐私和效果不可控。
- 管理后台应暴露配置错误，便于修复。

### 9.4 Scene 默认模型被禁用

如果某 scene 默认模型被禁用：

```text
该 scene 请求时报错
```

本阶段不自动切换到全局默认模型。

---

## 10. API Key 处理规划

### 10.1 本阶段建议

先兼容现有 `api_key_enc` 字段和 `ApiKeyEncryptor`。

创建模型：

- OpenAI 兼容模型如使用 DB 密钥，`apiKeyPlain` 必填。
- `apiKeyPlain` 加密后写入 `api_key_enc`。
- 响应只返回 `apiKeyMasked`。

更新模型：

- `apiKeyPlain` 为空时保留旧 `api_key_enc`。
- `apiKeyPlain` 非空时重新加密保存。

DashScope 原生模型：

- 可继续使用 Spring Boot 自动配置的 DashScope API Key。
- 如后续要支持 DB 中配置 DashScope API Key，需要另行验证 Spring AI Alibaba 的模型创建方式。

### 10.2 后续专项

后续单独规划：

- 主密钥轮换。
- KMS 或配置中心接入。
- 密钥读取审计。
- 密钥失效检测。
- 加密算法和密文版本字段。

---

## 11. 实施步骤

### Phase 1：恢复 DB + YAML 合并目录

1. 新增或调整内部 `AiModelDefinition`。
2. 改造 `AiModelCatalog`：
   - 加载 YAML 模型。
   - 加载 DB 模型。
   - DB 覆盖 YAML。
   - 支持 disabled 覆盖。
3. 保留 scene 配置从 YAML 读取。
4. `StudyFriendChatServiceImpl`、`AiModelController` 等统一读 catalog。

### Phase 2：恢复管理员 CRUD

1. 恢复 `AiModelController` 写接口。
2. 使用 `AiModelConfigRepository` 写 DB。
3. 加回 `ApiKeyEncryptor` 加密和脱敏。
4. 管理员列表返回 `source`。
5. YAML 来源模型不支持直接按 id 更新。

### Phase 3：热更新

1. 新增 catalog refresh 机制。
2. DB 写操作提交后刷新 snapshot。
3. 调用 `ChatModelRegistry.evict(modelId)` 或 `evictAll()`。
4. 增加日志，记录刷新来源和模型数量。

### Phase 4：测试与回归

1. 单元测试覆盖合并规则。
2. Controller 测试覆盖 CRUD。
3. Registry 测试覆盖 DB 模型创建。
4. 热更新测试覆盖 evict。
5. 业务回归测试覆盖 StudyFriend、Quiz、RAG 调用路径。

---

## 12. 测试计划

### 12.1 Catalog 测试

- 仅 YAML 时返回 YAML 模型。
- 仅 DB 时返回 DB 模型。
- DB 与 YAML 同 `modelId` 时 DB 覆盖。
- DB disabled 覆盖 YAML enabled。
- 删除 DB 后回退 YAML。
- 禁用模型不可被 `requireEnabledModel` 返回。

### 12.2 Controller 测试

- 普通用户只能看到 enabled 模型。
- 管理员能看到 DB + YAML 全量模型。
- 创建 DB 模型后覆盖 YAML。
- 更新模型后列表立即变化。
- 禁用模型后 `/ai/models` 不返回。
- 删除 DB 模型后 YAML fallback 重新出现。

### 12.3 Registry 测试

- DB OpenAI 兼容模型能创建 `OpenAiChatModel`。
- 缺少 baseUrl 报错。
- 缺少 API Key 来源报错。
- 更新模型后 evict 生效。

### 12.4 业务回归

- StudyFriend 会话 modelId 仍能覆盖 scene 默认模型。
- 无 modelId 时使用 scene 默认模型。
- Quiz/RAG 不直接依赖 `dashScopeChatModel`。
- prompt 继续从 `resources/prompts/**` 加载。

---

## 13. 风险与回滚

### 13.1 风险

- DB disabled 覆盖 YAML enabled 可能导致默认 scene 不可用。
- 删除 DB 记录可能让 YAML 兜底模型重新出现，管理员可能误解。
- API Key 解密失败会导致模型不可用。
- 热更新若未在事务提交后执行，可能读取旧数据。

### 13.2 缓解

- 管理端展示 `source=DB/YAML`。
- 删除接口提示“删除后可能回退 YAML”。
- 禁用接口提示“禁用会覆盖 YAML”。
- 配置错误时记录明确日志。
- 热更新失败时保留旧 snapshot，不切换到半坏状态。

### 13.3 回滚

如 DB catalog 出现问题：

1. 临时关闭 DB source，回退到 YAML-only。
2. 清理 ChatModelRegistry 缓存。
3. 保留 DB 数据，不删除表。

可通过配置项控制：

```yaml
jc-ai-agent:
  ai:
    catalog-source: hybrid # yaml / db / hybrid
```

本配置项可作为实施时的安全开关。

---

## 14. 验收标准

- `/ai/models` 返回 DB + YAML 合并后的启用模型。
- `/ai/admin/models` 返回 DB + YAML 合并后的全量模型，并标识来源。
- DB 同 `modelId` 覆盖 YAML。
- DB disabled 能禁用 YAML 兜底模型。
- DB 删除后 YAML 兜底恢复。
- 管理员 CRUD 后无需重启即可生效。
- 业务调用仍只经过 `AiClientFactory`。
- prompt 仍从文件加载。
- 租户级权限没有引入。
- API Key 加密治理被单独记录，不作为本阶段阻塞项。
