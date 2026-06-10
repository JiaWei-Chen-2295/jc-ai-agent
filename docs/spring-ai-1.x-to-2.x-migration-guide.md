# Spring AI 1.x → 2.x 升级技术栈注意文档

> **文档版本**: 1.0 | **编写日期**: 2026-06-10
>
> **适用范围**: 基于 Spring AI 1.0.x / 1.1.x 的项目迁移至 Spring AI 2.0.x
>
> **参考来源**:
> - [Spring AI 2.0 官方升级文档](https://docs.spring.io/spring-ai/reference/2.0/upgrade-notes.html)
> - [Spring Boot 4.0 迁移指南](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
> - [Jackson 3 迁移指南](https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring)

---

## 目录

1. [升级前提条件](#1-升级前提条件)
2. [升级路线总览](#2-升级路线总览)
3. [阶段一：Spring Boot 3.x → 3.5 清理](#3-阶段一spring-boot-3x--35-清理)
4. [阶段二：Spring Boot 3.5 → 4.0 平台迁移](#4-阶段二spring-boot-35--40-平台迁移)
5. [阶段三：Spring AI 1.x → 2.0 框架迁移](#5-阶段三spring-ai-1x--20-框架迁移)
6. [配置文件变更清单](#6-配置文件变更清单)
7. [依赖变更清单](#7-依赖变更清单)
8. [代码变更清单（逐项检查）](#8-代码变更清单逐项检查)
9. [测试验证要点](#9-测试验证要点)
10. [常见问题与陷阱](#10-常见问题与陷阱)
11. [回滚策略](#11-回滚策略)

---

## 1. 升级前提条件

在开始迁移之前，确认以下前提：

| 项目 | 要求 | 当前项目状态 |
|------|------|-------------|
| JDK 版本 | **最低 Java 17，推荐 Java 21+** | ☐ 已确认 |
| 当前 Spring Boot 版本 | 建议先升级至 3.5.x | ☐ 已确认 |
| 当前 Spring AI 版本 | 1.0.x 或 1.1.x | ☐ 已确认 |
| 测试覆盖率 | 集成测试覆盖核心业务逻辑 | ☐ 已确认 |
| CI/CD 流水线 | 可独立创建迁移分支并验证 | ☐ 已确认 |

> ⚠️ **关键时间节点**: Spring Boot 3.5 / Spring Framework 6.2 将于 **2026年6月30日** 停止维护。之后不再提供安全补丁和 CVE 修复。

---

## 2. 升级路线总览

```
┌─────────────────────────────────────────────────────────────────────┐
│                      升级路线（三阶段）                              │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  阶段一                   阶段二                    阶段三            │
│  ┌──────────────┐        ┌──────────────┐        ┌──────────────┐  │
│  │ Spring Boot   │        │ Spring Boot   │        │ Spring AI     │  │
│  │ 3.x → 3.5    │───────▶│ 3.5 → 4.0    │───────▶│ 1.x → 2.0    │  │
│  │              │        │              │        │              │  │
│  │ • 废弃API清理 │        │ • Jackson 3   │        │ • Options重写│  │
│  │ • 依赖对齐    │        │ • Jakarta EE  │        │ • Tool Calling│  │
│  │ • 弃用警告修复│        │ • JSpecify    │        │ • MCP集成     │  │
│  └──────────────┘        │ • 模块化      │        │ • Chat Memory │  │
│                          └──────────────┘        └──────────────┘  │
│                                                                     │
│  ⚠️ 不可跳过阶段一！直接升级到 4.0 会在编译期暴露大量被移除的 API。   │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 3. 阶段一：Spring Boot 3.x → 3.5 清理

**目标**: 在不改变主版本的前提下，修复所有废弃警告，为 4.0 迁移铺路。

### 3.1 升级 Spring Boot 至 3.5.x

```xml
<!-- pom.xml -->
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.5.x</version> <!-- 使用最新 3.5 补丁版本 -->
</parent>
```

### 3.2 清理废弃 API

- 编译项目，**修复所有 `@Deprecated` 警告**
- 重点关注：
  - `spring.config.import` 相关属性变更
  - 被废弃的 Actuator 端点
  - 旧版 OAuth2 自动配置类

### 3.3 第三方依赖审计

```bash
# 检查依赖树中的冲突
./mvnw dependency:tree -Dverbose | grep -E "omitted|conflict"

# 或使用 Gradle
./gradlew dependencies --configuration compileClasspath
```

**需要确认兼容性的关键依赖**:

| 依赖类别 | 需要检查的库 |
|----------|-------------|
| ORM | Hibernate（4.0 升至 7.x） |
| JSON | Jackson（4.0 升至 3.x） |
| 安全 | Spring Security（4.0 对齐） |
| 缓存 | Redis / Caffeine 客户端版本 |
| 消息队列 | Kafka / RabbitMQ 客户端 |
| 数据库驱动 | JDBC 驱动版本 |

### 3.4 阶段一验收标准

- [ ] 编译零警告（特别是废弃警告）
- [ ] 所有现有测试通过
- [ ] 依赖树无冲突

---

## 4. 阶段二：Spring Boot 3.5 → 4.0 平台迁移

**目标**: 完成 Spring Boot 大版本升级，这是改动最大的一步。

### 4.1 更新 Spring Boot 版本

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.0.5</version>
</parent>
```

### 4.2 Jackson 2 → Jackson 3（高风险变更 ⚠️）

这是最容易导致**生产事故**的变更，需要格外注意。

#### 4.2.1 包名迁移

```java
// ❌ 旧（Jackson 2）
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.SerializationFeature;

// ✅ 新（Jackson 3）
import tools.jackson.databind.ObjectMapper;    // 注意：实际可能为 JsonMapper
import tools.jackson.core.JacksonException;    // JsonProcessingException 已更名
import tools.jackson.annotation.JsonProperty;   // 如仍使用注解方式
import tools.jackson.databind.SerializationFeature;
```

#### 4.2.2 需要全局搜索替换的导入

```
com.fasterxml.jackson  →  tools.jackson
```

> ⚠️ **注意**: `ObjectMapper` 在 Jackson 3 中推荐使用 `JsonMapper` 替代。

#### 4.2.3 隐性变更（不会编译报错，但会导致运行时问题）

| 变更项 | 影响 | 应对措施 |
|--------|------|---------|
| **日期序列化默认值变更** | JSON 输出格式可能变化 | 对比升级前后 JSON 输出 |
| **属性排序默认值变更** | 字段顺序可能不同 | 如下游依赖字段顺序需验证 |
| **空值处理行为变更** | null 字段的序列化行为可能不同 | 检查 `@JsonInclude` 配置 |

```bash
# 推荐做法：升级前后对比 JSON 输出
# 1. 用相同输入序列化为 JSON
# 2. diff 两个版本的输出
# 3. 重点关注日期格式、空值、属性顺序
```

#### 4.2.4 Lombok 兼容性

> ⚠️ 如果项目使用 Lombok，Jackson 3 + Lombok 存在兼容性问题。需要使用最新版本 Lombok 或考虑使用 Jackson 2 的 legacy 兼容工件。

### 4.3 Jakarta EE 命名空间迁移

Spring Boot 4 基于 Jakarta EE 11，所有 `javax.*` 命名空间需迁移至 `jakarta.*`。

```java
// ❌ 旧
import javax.servlet.http.HttpServletRequest;
import javax.persistence.Entity;
import javax.validation.Valid;

// ✅ 新
import jakarta.servlet.http.HttpServletRequest;
import jakarta.persistence.Entity;
import jakarta.validation.Valid;
```

**批量替换策略**:

```bash
# Linux/macOS
find src -name "*.java" -exec sed -i 's/javax\./jakarta./g' {} +

# Windows (PowerShell)
Get-ChildItem -Recurse -Filter "*.java" src | ForEach-Object {
    (Get-Content $_.FullName) -replace 'javax\.', 'jakarta.' |
    Set-Content $_.FullName
}
```

> ⚠️ 注意：`javax.xml.*`、`javax.crypto.*`、`javax.net.*` 等属于 Java SE 标准库，**不需要迁移**。只迁移 Jakarta EE 的包。

### 4.4 JSpecify Null Safety

Spring Boot 4 / Spring Framework 7 全面采用 JSpecify 注解：

```java
// 旧的 Spring null safety 注解（已废弃）
import org.springframework.lang.Nullable;
import org.springframework.lang.NonNull;

// 新的 JSpecify 注解
import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.NullMarked;
```

> 这是**渐进式**变更，不影响编译，但建议逐步采用 `@NullMarked` 来提升代码质量。

### 4.5 移除的特性

| 已移除 | 替代方案 |
|--------|---------|
| Undertow 支持 | 使用 Tomcat 或 Jetty |
| 旧版 Actuator 端点 | 使用 Micrometer 2 可观测性栈 |
| JMX 配置属性 | 使用 Micrometer 指标 |
| 旧版 OAuth2 自动配置 | 使用 Spring Authorization Server |

### 4.6 阶段二验收标准

- [ ] 编译通过，无 `javax.*` 残留（SE 标准库除外）
- [ ] Jackson 3 导入正确
- [ ] JSON 序列化/反序列化行为与升级前一致
- [ ] 数据库持久化正常
- [ ] 安全配置正常工作
- [ ] 所有测试通过

---

## 5. 阶段三：Spring AI 1.x → 2.0 框架迁移

**目标**: 完成 Spring AI 框架自身的迁移。

### 5.1 更新 Spring AI BOM

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.ai</groupId>
            <artifactId>spring-ai-bom</artifactId>
            <version>2.0.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

### 5.2 Options 类：Setter → Builder（必改 ⚠️）

所有模型选项类的 setter 方法已移除，必须改用 Builder 模式。

#### 全局搜索关键词

在代码库中搜索以下关键词，逐一替换：

```
.setTemperature(
.setModel(
.setMaxTokens(
.setTopP(
.setFrequencyPenalty(
.setPresencePenalty(
.setStopSequences(
.setN(
```

#### 替换模式

```java
// ═══════════════════════════════════════════════════════════════
// OpenAI
// ═══════════════════════════════════════════════════════════════

// ❌ 旧
OpenAiChatOptions options = new OpenAiChatOptions();
options.setModel("gpt-4o");
options.setTemperature(0.7);
options.setMaxTokens(2000);

// ✅ 新
OpenAiChatOptions options = OpenAiChatOptions.builder()
    .model("gpt-4o")
    .temperature(0.7)
    .maxTokens(2000)
    .build();


// ═══════════════════════════════════════════════════════════════
// Anthropic
// ═══════════════════════════════════════════════════════════════

// ❌ 旧
AnthropicChatOptions options = new AnthropicChatOptions();
options.setModel("claude-sonnet-4-20250514");
options.setMaxTokens(1024);

// ✅ 新
AnthropicChatOptions options = AnthropicChatOptions.builder()
    .model("claude-sonnet-4-20250514")
    .maxTokens(1024)
    .build();


// ═══════════════════════════════════════════════════════════════
// Ollama
// ═══════════════════════════════════════════════════════════════

// ❌ 旧
OllamaChatOptions options = new OllamaChatOptions();
options.setModel("llama3");
options.setTemperature(0.8);

// ✅ 新
OllamaChatOptions options = OllamaChatOptions.builder()
    .model("llama3")
    .temperature(0.8)
    .build();
```

#### Options 不可变性

```java
// ❌ 旧：使用 copy() 复制并修改
OllamaChatOptions modified = originalOptions.copy();
modified.setTemperature(0.9);

// ✅ 新：使用 mutate() 创建修改后的副本
OllamaChatOptions modified = originalOptions.mutate()
    .temperature(0.9)
    .build();
```

#### 默认值获取方式

```java
// ❌ 旧
ChatOptions defaults = chatModel.getDefaultOptions();

// ✅ 新
ChatOptions defaults = chatModel.getOptions();
```

### 5.3 配置属性扁平化

所有模型配置属性去掉了 `.options` 层级：

```properties
# ═══════════════════════════════════════════════════════════════
# OpenAI Chat
# ═══════════════════════════════════════════════════════════════
# ❌ 旧
spring.ai.openai.chat.options.model=gpt-4o
spring.ai.openai.chat.options.temperature=0.7
# ✅ 新
spring.ai.openai.chat.model=gpt-4o
spring.ai.openai.chat.temperature=0.7

# ═══════════════════════════════════════════════════════════════
# OpenAI Embedding
# ═══════════════════════════════════════════════════════════════
# ❌ 旧
spring.ai.openai.embedding.options.model=text-embedding-3-small
# ✅ 新
spring.ai.openai.embedding.model=text-embedding-3-small

# ═══════════════════════════════════════════════════════════════
# Ollama
# ═══════════════════════════════════════════════════════════════
# ❌ 旧
spring.ai.ollama.chat.options.model=llama3
# ✅ 新
spring.ai.ollama.chat.model=llama3

# ═══════════════════════════════════════════════════════════════
# Ollama Think 选项（属性名变更）
# ═══════════════════════════════════════════════════════════════
# ❌ 旧
spring.ai.ollama.chat.think-option=true
# ✅ 新
spring.ai.ollama.chat.think=true
```

> **全局搜索**: 在 `application.properties` / `application.yml` 中搜索 `.options.` 并替换。

### 5.4 Tool Calling 机制重构

#### 5.4.1 ToolCallingAdvisor 自动注册

`ChatClient` 现在**自动注册** `ToolCallingAdvisor`，不再需要手动添加：

```java
// ❌ 旧：手动注册
chatClient.prompt("What's the weather?")
    .tools(weatherTool)
    .advisors(ToolCallingAdvisor.builder().build())
    .call().content();

// ✅ 新：自动注册（无需手动添加 advisor）
chatClient.prompt("What's the weather?")
    .tools(weatherTool)
    .call().content();

// 如需禁用自动注册
chatClient.prompt("...")
    .advisors(AdvisorParams.toolCallingAdvisorAutoRegister(false))
    .call().content();
```

#### 5.4.2 移除 internalToolExecutionEnabled

```java
// ❌ 旧：编译失败
ChatOptions options = ToolCallingChatOptions.builder()
    .toolCallbacks(ToolCallbacks.from(new MyTools()))
    .internalToolExecutionEnabled(false)   // ← 已移除
    .build();

// ✅ 新
ChatOptions options = ToolCallingChatOptions.builder()
    .toolCallbacks(ToolCallbacks.from(new MyTools()))
    .build();
```

**全局搜索**: `internalToolExecutionEnabled` 并删除所有相关代码。

#### 5.4.3 ToolExecutionEligibilityPredicate → ToolExecutionEligibilityChecker

```java
// ❌ 旧（已移除）
public class MyPredicate implements ToolExecutionEligibilityPredicate { ... }

// ✅ 新
ToolCallingAdvisor advisor = ToolCallingAdvisor.builder()
    .toolExecutionEligibilityChecker(response ->
        response != null && response.hasToolCalls()
            && !"stop".equals(response.getResult().getMetadata().getFinishReason()))
    .build();
```

#### 5.4.4 全局禁用工具执行（新增配置项）

```properties
# 禁用 ChatClient 的自动工具执行
spring.ai.chat.client.tool-calling.enabled=false
```

### 5.5 Chat Memory 变更

#### 5.5.1 PromptChatMemoryAdvisor 已移除

```java
// ❌ 旧（已移除）
PromptChatMemoryAdvisor.builder(chatMemory).build();

// ✅ 新：使用 MessageChatMemoryAdvisor 或 VectorStoreChatMemoryAdvisor
MessageChatMemoryAdvisor.builder(chatMemory)
    .conversationId("my-conversation-id")  // 必须显式指定
    .build();
```

#### 5.5.2 conversationId 现在是必需的

所有 Chat Memory Advisor 必须显式提供 `conversationId`：

```java
// ❌ 旧：隐式 ID（可能正常工作但不再推荐）
MessageChatMemoryAdvisor.builder(chatMemory).build();

// ✅ 新：显式 ID
MessageChatMemoryAdvisor.builder(chatMemory)
    .conversationId(conversationId)
    .build();
```

#### 5.5.3 JDBC Chat Memory 新增 sequence_id 列

如果使用 `JdbcChatMemoryRepository`，需要执行数据库迁移：

```sql
-- PostgreSQL 示例
ALTER TABLE SPRING_AI_CHAT_MEMORY ADD COLUMN sequence_id BIGINT;

WITH ordered AS (
    SELECT ctid, ROW_NUMBER() OVER (PARTITION BY conversation_id ORDER BY "timestamp") - 1 AS seq
    FROM SPRING_AI_CHAT_MEMORY
)
UPDATE SPRING_AI_CHAT_MEMORY t
SET sequence_id = o.seq
FROM ordered o
WHERE t.ctid = o.ctid;

ALTER TABLE SPRING_AI_CHAT_MEMORY ALTER COLUMN sequence_id SET NOT NULL;

CREATE INDEX SPRING_AI_CHAT_MEMORY_CONVERSATION_ID_SEQUENCE_ID_IDX
ON SPRING_AI_CHAT_MEMORY(conversation_id, sequence_id);
```

其他数据库适配：
- **MySQL**: 将 `ctid` 替换为 `(@rownum := @rownum + 1)` 或主键
- **SQLite**: 使用 `INTEGER` 替代 `BIGINT`
- **Oracle**: 使用 `NUMBER(19)` 替代 `BIGINT`

#### 5.5.4 Advisor 优先级变更

`Advisor.DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER` 从 `HIGHEST_PRECEDENCE + 1000` 改为 `HIGHEST_PRECEDENCE + 200`，Memory Advisor 现在在 `ToolCallingAdvisor`（`HIGHEST_PRECEDENCE + 300`）**之外**执行。

`ToolCallingAdvisor` 现在内部管理工具调用循环中的会话历史，Memory Advisor 只存储最终交互。

### 5.6 MCP（Model Context Protocol）集成

MCP 现在是核心模块的一部分（基于 MCP Java SDK 0.18.2）。

#### 5.6.1 新增注解

```java
@Component
public class ProductTools {

    @McpTool(name = "get_product", description = "根据ID获取产品详情")
    public Product getProduct(
            @McpToolParam(description = "产品ID", required = true) String id) {
        return productRepository.findById(id).orElseThrow();
    }
}

@Component
public class ProductResources {

    @McpResource(uri = "products://catalog", description = "产品目录")
    public List<Product> getCatalog() {
        return productRepository.findAll();
    }
}
```

#### 5.6.2 启用 MCP 注解扫描

```yaml
spring:
  ai:
    mcp:
      server:
        annotation-scanner:
          enabled: true
```

#### 5.6.3 MCP Elicitation API 变更

```java
// ❌ 旧：使用 Jackson TypeReference
import tools.jackson.core.type.TypeReference;
context.elicit(e -> e.message("请填写信息"), new TypeReference<Map<String, Object>>() {});

// ✅ 新：使用 Spring ParameterizedTypeReference
import org.springframework.core.ParameterizedTypeReference;
context.elicit(e -> e.message("请填写信息"), new ParameterizedTypeReference<Map<String, Object>>() {});
```

### 5.7 JSON 工具类迁移

#### 5.7.1 JsonParser → JsonHelper

```java
// ❌ 旧
import org.springframework.ai.util.json.JsonParser;
String json = JsonParser.toJson(myObject);
MyType obj = JsonParser.fromJson(json, MyType.class);

// ✅ 新
import org.springframework.ai.util.JsonHelper;
private static final JsonHelper jsonHelper = new JsonHelper();
String json = jsonHelper.toJson(myObject);
MyType obj = jsonHelper.fromJson(json, MyType.class);
```

#### 5.7.2 ModelOptionsUtils JSON 方法已移除

| 旧方法 | 新方法 |
|--------|--------|
| `ModelOptionsUtils.JSON_MAPPER` | `JacksonUtils.getDefaultJsonMapper()` |
| `ModelOptionsUtils.jsonToMap(json)` | `jsonHelper.fromJsonToMap(json)` |
| `ModelOptionsUtils.jsonToObject(json, Class)` | `jsonHelper.fromJson(json, Class)` |
| `ModelOptionsUtils.toJsonString(obj)` | `jsonHelper.toJson(obj)` |
| `ModelOptionsUtils.getJsonSchema(type)` | `JsonSchemaUtils.getJsonSchema(type)` |

#### 5.7.3 McpJsonParser 已移除

| 旧方法 | 新方法 |
|--------|--------|
| `McpJsonParser.toMap(obj)` | `jsonHelper.convertToMap(obj)` |
| `McpJsonParser.fromMap(map, Class)` | `jsonHelper.convertFromMap(map, Class)` |

### 5.8 模块重组

| 旧模块 / 旧路径 | 新模块 / 新路径 |
|-----------------|----------------|
| `spring-ai-advisors-vector-store` | `spring-ai-vector-store-advisor` |
| `ToolSearchToolCallingAdvisor`（在 `spring-ai-tool-search-tool` 中） | 移至 `spring-ai-tool-search-advisor` |
| `org.springframework.ai.tool.toolsearch.advisor` | `org.springframework.ai.chat.client.advisor.toolsearch` |
| `GoogleGenAiEmbeddingConnectionDetails`（在 `org.springframework.ai.google.genai`） | 移至 `org.springframework.ai.google.genai.embedding` |

### 5.9 其他变更

#### 5.9.1 Builder 方法命名规范化

```java
// ❌ 旧：大写 N()
OpenAiChatOptions.builder().N(1).build();

// ✅ 新：小写 n()
OpenAiChatOptions.builder().n(1).build();
```

#### 5.9.2 Minimax 支持变更

Minimax 专用支持已移除，改为通过 Anthropic 兼容接口使用：

```java
// 使用 Anthropic 客户端连接 Minimax
spring.ai.anthropic.base-url=https://api.minimax.io/anthropic
spring.ai.anthropic.chat.model=MiniMax-Text-01
```

> 注意：Minimax Embedding 不再支持。

#### 5.9.3 移除的 API

- `SpringBeanToolCallbackResolver` — 已移除
- `toolNames()` API — 已移除
- `ChatOptions#copy()` / `*Options#fromOptions()` — 已移除，使用 `mutate()` 替代

### 5.10 阶段三验收标准

- [ ] Spring AI BOM 版本为 2.0.0
- [ ] 所有 Options 类使用 Builder 模式
- [ ] 配置属性中无 `.options.` 层级残留
- [ ] `PromptChatMemoryAdvisor` 引用已移除
- [ ] `internalToolExecutionEnabled` 引用已移除
- [ ] `JsonParser` / `McpJsonParser` / `ModelOptionsUtils` JSON 方法引用已移除
- [ ] 模块依赖和导入路径已更新
- [ ] 所有测试通过

---

## 6. 配置文件变更清单

### 6.1 application.properties / application.yml

```bash
# 全局搜索替换检查清单

# 1. 去掉 .options. 层级
#    搜索: .options.
#    替换: .

# 2. Ollama think 选项
#    搜索: think-option
#    替换: think

# 3. MCP 相关配置（如使用）
#    检查: spring.ai.mcp.* 配置项
```

### 6.2 pom.xml / build.gradle

```xml
<!-- 需要更新的依赖 -->
<!-- 1. Spring Boot Parent -->
<version>4.0.5</version>

<!-- 2. Spring AI BOM -->
<version>2.0.0</version>

<!-- 3. 模块重命名（如有直接引用） -->
<!-- spring-ai-advisors-vector-store → spring-ai-vector-store-advisor -->
<!-- spring-ai-tool-search-tool → spring-ai-tool-search-advisor -->
```

---

## 7. 依赖变更清单

| 组件 | 1.x 版本 | 2.0 版本 | 备注 |
|------|---------|---------|------|
| Spring Boot | 3.x | 4.0+ | 硬性依赖 |
| Spring Framework | 6.x | 7.0 | 跟随 Boot |
| Java | 17+ | 17+（推荐21） | 虚拟线程需21 |
| Jackson | 2.x | 3.x | 包名变更 |
| MCP Java SDK | 0.10.x | 0.18.2 | 合并进核心 |
| Jakarta EE | 9/10 | 11 | `javax.*` → `jakarta.*` |
| Hibernate | 6.x | 7.x | 跟随 Boot |
| Micrometer | 1.x | 2.x | 可观测性 |

---

## 8. 代码变更清单（逐项检查）

### 8.1 必改项（编译失败）

```
□ 搜索 "new OpenAiChatOptions()"    → 改为 builder()
□ 搜索 "new AnthropicChatOptions()"  → 改为 builder()
□ 搜索 "new OllamaChatOptions()"     → 改为 builder()
□ 搜索 ".setTemperature("           → 改为 builder 中 .temperature()
□ 搜索 ".setModel("                 → 改为 builder 中 .model()
□ 搜索 ".setMaxTokens("             → 改为 builder 中 .maxTokens()
□ 搜索 ".setTopP("                  → 改为 builder 中 .topP()
□ 搜索 ".setN("                     → 改为 builder 中 .n()
□ 搜索 "internalToolExecutionEnabled" → 删除
□ 搜索 "PromptChatMemoryAdvisor"    → 改为 MessageChatMemoryAdvisor
□ 搜索 "getDefaultOptions()"        → 改为 getOptions()
□ 搜索 "JsonParser."                → 改为 jsonHelper.
□ 搜索 "McpJsonParser."             → 改为 jsonHelper.
□ 搜索 "ModelOptionsUtils.json"     → 改为 jsonHelper / JacksonUtils
□ 搜索 "com.fasterxml.jackson"      → 改为 tools.jackson
□ 搜索 "javax."                     → 改为 jakarta.（排除 SE 标准库）
□ 搜索 ".N(" (在 Options builder 中) → 改为 .n(
□ 搜索 "copy()" (在 Options 上)     → 改为 .mutate()
□ 搜索 "fromOptions("               → 改为 .mutate()
□ 搜索 "ToolExecutionEligibilityPredicate" → 改为 ToolExecutionEligibilityChecker
```

### 8.2 建议改项（功能正常但应更新）

```
□ 搜索 "TypeReference<" (MCP 相关)  → 改为 ParameterizedTypeReference
□ 搜索 ".options." (配置文件中)      → 去掉 options 层级
□ 搜索 "think-option" (配置文件中)   → 改为 think
□ 检查手动注册的 ToolCallingAdvisor  → 移除（自动注册）
□ 检查 Chat Memory Advisor 使用      → 确保 conversationId 显式设置
```

### 8.3 可选改进项

```
□ 采用 @NullMarked 注解
□ 使用 @McpTool 等注解暴露 MCP 能力
□ 评估 spring.ai.chat.client.tool-calling.enabled 配置
□ 配置 ToolExecutionEligibilityChecker Bean（如需自定义逻辑）
```

---

## 9. 测试验证要点

### 9.1 单元测试

```bash
# 运行全部单元测试
./mvnw test

# 关注的测试类别：
# 1. JSON 序列化/反序列化测试
# 2. AI 模型调用测试
# 3. 工具调用（Tool Calling）测试
# 4. Chat Memory 测试
```

### 9.2 JSON 输出对比测试

```java
// 编写对比测试，确保 JSON 输出一致
@Test
void jsonSerializationConsistency() {
    MyDto dto = createTestDto();
    String json = jsonHelper.toJson(dto);

    // 验证关键字段
    assertThat(json).contains("\"createdAt\":");
    assertThat(json).contains("\"name\":\"test\"");

    // 反序列化验证
    MyDto deserialized = jsonHelper.fromJson(json, MyDto.class);
    assertThat(deserialized).isEqualTo(dto);
}
```

### 9.3 集成测试

```
□ AI 模型调用返回正常
□ 流式响应（Streaming）正常
□ 工具调用（Function Calling）正常
□ Chat Memory 存取正常
□ 向量存储（Vector Store）正常
□ RAG 流程正常
□ MCP 连接正常（如适用）
```

### 9.4 性能基线对比

```
□ 记录升级前的响应时间基线
□ 升级后对比 API 延迟
□ 对比内存使用
□ 对比启动时间
```

---

## 10. 常见问题与陷阱

### Q1: Jackson 3 升级后 JSON 输出格式变了

**原因**: Jackson 3 改变了日期序列化默认值和属性排序默认值。

**解决**:
```java
// 显式配置序列化行为
JsonMapper mapper = JsonMapper.builder()
    .addModule(new JavaTimeModule())
    .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
    .build();
```

### Q2: Lombok + Jackson 3 不兼容

**原因**: Lombok 生成的代码可能依赖 Jackson 2 的注解路径。

**解决**:
- 升级到最新版本 Lombok
- 或暂时使用 Jackson 2 的 legacy 兼容工件
- 或手写 getter/setter 替代 Lombok

### Q3: 编译报 "cannot find symbol" 大量错误

**原因**: 可能是模块重命名或包路径变更导致。

**解决**:
1. 检查 `pom.xml` 中的模块名称是否更新
2. 检查 import 路径是否正确
3. 使用 IDE 的 "Optimize Imports" 功能

### Q4: Tool Calling 行为变化

**原因**: `ToolCallingAdvisor` 现在自动注册，可能导致重复执行。

**解决**:
- 移除手动添加的 `ToolCallingAdvisor`
- 如需自定义行为，使用 `AdvisorParams.toolCallingAdvisorAutoRegister(false)` 禁用自动注册

### Q5: Chat Memory 存取异常

**原因**: `sequence_id` 列缺失，或 `conversationId` 未显式设置。

**解决**:
1. 执行数据库迁移脚本添加 `sequence_id` 列
2. 在所有 Chat Memory Advisor 中显式设置 `conversationId`

### Q6: 第三方库不兼容 Spring Boot 4.0

**原因**: 库作者尚未发布 Boot 4.0 兼容版本。

**解决**:
- 检查库的 GitHub Issues / Releases 是否有兼容版本
- 如无兼容版本，考虑临时使用兼容层或替换库
- 列出阻塞项，在迁移计划中预留等待时间

### Q7: Minimax 模型调用失败

**原因**: Minimax 专用支持已移除。

**解决**: 改用 Anthropic 兼容接口，配置 `spring.ai.anthropic.base-url=https://api.minimax.io/anthropic`。

---

## 11. 回滚策略

### 11.1 版本控制

```
建议采用 Git 分支策略：

main ─────────────────────────────────────────▶
  │
  └── feature/spring-ai-2-migration ◀── 迁移工作在此分支
        │
        ├── commit: "chore: upgrade Spring Boot to 3.5"
        ├── commit: "chore: fix all deprecation warnings"
        ├── commit: "chore: upgrade Spring Boot to 4.0"
        ├── commit: "refactor: Jackson 2 → 3 migration"
        ├── commit: "refactor: javax → jakarta migration"
        ├── commit: "feat: upgrade Spring AI to 2.0"
        ├── commit: "refactor: Options setter → builder"
        ├── commit: "refactor: Chat Memory migration"
        └── commit: "test: all tests passing"
```

### 11.2 分阶段回滚

每个阶段完成后合并回 main，确保每个阶段可独立回滚：

| 阶段 | 回滚操作 | 影响范围 |
|------|---------|---------|
| 阶段一（Boot 3.5） | 还原 Boot 版本 | 仅影响编译警告 |
| 阶段二（Boot 4.0） | 还原 Boot 版本 + Jackson/Jakarta 变更 | 影响全栈 |
| 阶段三（Spring AI 2.0） | 还原 Spring AI 版本 + 代码变更 | 仅影响 AI 模块 |

### 11.3 灰度发布

```
推荐发布策略：

1. 部署到 staging 环境 → 运行完整回归测试
2. 灰度 10% 流量 → 监控错误率、延迟
3. 灰度 50% → 持续监控
4. 全量发布 → 保留快速回滚能力
```

---

## 附录 A：自动化迁移工具

| 工具 | 用途 |
|------|------|
| [Spring Boot Migrator (SBM)](https://github.com/spring-projects/spring-boot-migrator) | 自动化 Boot 版本迁移 |
| OpenRewrite | 自动化代码重构（Jackson、Jakarta 等） |
| IntelliJ IDEA / Eclipse 重构 | IDE 辅助包名替换 |
| `sed` / PowerShell 批量替换 | 文本替换脚本 |

### OpenRewrite 示例

```xml
<!-- 在 pom.xml 中添加 OpenRewrite 插件 -->
<plugin>
    <groupId>org.openrewrite.maven</groupId>
    <artifactId>rewrite-maven-plugin</artifactId>
    <version>5.x</version>
    <configuration>
        <activeRecipes>
            <recipe>org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5</recipe>
        </activeRecipes>
    </configuration>
</plugin>
```

---

## 附录 B：快速搜索替换脚本

```bash
#!/bin/bash
# spring-ai-migration-scan.sh
# 用于扫描项目中需要修改的代码

PROJECT_DIR=${1:-.}

echo "========== Spring AI 1.x → 2.x 迁移扫描 =========="
echo ""

echo "【1】Options Setter 调用（需改为 Builder）:"
grep -rn "\.setTemperature\|\.setModel\|\.setMaxTokens\|\.setTopP\|\.setN(" \
    --include="*.java" "$PROJECT_DIR" | head -50
echo ""

echo "【2】internalToolExecutionEnabled（已移除）:"
grep -rn "internalToolExecutionEnabled" --include="*.java" "$PROJECT_DIR"
echo ""

echo "【3】PromptChatMemoryAdvisor（已移除）:"
grep -rn "PromptChatMemoryAdvisor" --include="*.java" "$PROJECT_DIR"
echo ""

echo "【4】JsonParser 使用（已废弃）:"
grep -rn "JsonParser\." --include="*.java" "$PROJECT_DIR" | head -30
echo ""

echo "【5】McpJsonParser 使用（已移除）:"
grep -rn "McpJsonParser" --include="*.java" "$PROJECT_DIR"
echo ""

echo "【6】ModelOptionsUtils JSON 方法（已移除）:"
grep -rn "ModelOptionsUtils\.json\|ModelOptionsUtils\.toJson\|ModelOptionsUtils\.JSON_MAPPER" \
    --include="*.java" "$PROJECT_DIR"
echo ""

echo "【7】Jackson 2 导入（需迁移至 Jackson 3）:"
grep -rn "import com\.fasterxml\.jackson" --include="*.java" "$PROJECT_DIR" | wc -l
echo "  (共找到上述数量处)"
echo ""

echo "【8】javax. 导入（需迁移至 jakarta.）:"
grep -rn "import javax\." --include="*.java" "$PROJECT_DIR" | \
    grep -v "javax\.xml\|javax\.crypto\|javax\.net\|javax\.sql\|javax\.naming" | head -30
echo ""

echo "【9】配置文件中的 .options. 层级:"
grep -rn "\.options\." --include="*.properties" --include="*.yml" --include="*.yaml" "$PROJECT_DIR"
echo ""

echo "【10】getDefaultOptions()（已废弃）:"
grep -rn "getDefaultOptions()" --include="*.java" "$PROJECT_DIR"
echo ""

echo "【11】Options copy() / fromOptions()（已移除）:"
grep -rn "\.copy()\|fromOptions(" --include="*.java" "$PROJECT_DIR" | grep -i "option"
echo ""

echo "【12】Builder .N( 大写（已改为小写 .n()）:"
grep -rn "\.N(" --include="*.java" "$PROJECT_DIR" | grep -i "builder\|option"
echo ""

echo "【13】手动注册 ToolCallingAdvisor（应移除）:"
grep -rn "ToolCallingAdvisor" --include="*.java" "$PROJECT_DIR"
echo ""

echo "【14】手动添加 ToolAdvisor（已自动注册）:"
grep -rn "advisors(ToolCallingAdvisor" --include="*.java" "$PROJECT_DIR"
echo ""

echo "========== 扫描完成 =========="
```

---

## 附录 C：迁移进度跟踪表

| 序号 | 任务 | 状态 | 负责人 | 备注 |
|------|------|------|--------|------|
| 1 | 升级 JDK 至 17+（推荐21） | ☐ | | |
| 2 | 升级 Spring Boot 至 3.5.x | ☐ | | |
| 3 | 修复所有废弃警告 | ☐ | | |
| 4 | 第三方依赖兼容性审计 | ☐ | | |
| 5 | 升级 Spring Boot 至 4.0 | ☐ | | |
| 6 | Jackson 2 → 3 迁移 | ☐ | | 高风险 |
| 7 | javax → jakarta 迁移 | ☐ | | |
| 8 | 配置属性 .options. 去除 | ☐ | | |
| 9 | 升级 Spring AI BOM 至 2.0 | ☐ | | |
| 10 | Options setter → builder | ☐ | | 工作量大 |
| 11 | Tool Calling 迁移 | ☐ | | |
| 12 | Chat Memory 迁移 | ☐ | | |
| 13 | JSON 工具类迁移 | ☐ | | |
| 14 | 模块依赖更新 | ☐ | | |
| 15 | MCP 集成（可选） | ☐ | | |
| 16 | 数据库迁移（sequence_id） | ☐ | | |
| 17 | 全量测试通过 | ☐ | | |
| 18 | Staging 环境验证 | ☐ | | |
| 19 | 灰度发布 | ☐ | | |
| 20 | 全量发布 | ☐ | | |

---

> **文档维护**: 如发现遗漏或错误，请及时更新本文档。
>
> **最后更新**: 2026-06-10
