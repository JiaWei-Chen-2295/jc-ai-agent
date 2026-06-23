---
name: spring-ai-migration
description: "Spring AI 1.x → 2.x 版本迁移：依赖升级、代码适配、配置变更"
---

# Spring AI 1.x → 2.x 迁移技能

## 适用场景

当用户要求升级 Spring AI 版本（1.x → 2.x）或 Spring Boot 版本（3.x → 4.x）时使用此技能。

## 前置检查

1. 确认当前项目 Spring AI 版本（检查 `pom.xml` 中 `spring-ai.version` 或相关 BOM）
2. 确认 JDK 版本 ≥ 17（推荐 21+）
3. 阅读 `docs/spring-ai-1.x-to-2.x-migration-guide.md` 获取详细变更清单

## 迁移流程（三阶段）

### 阶段一：Spring Boot 3.x → 3.5 清理
- 移除已废弃 API
- 更新 Jakarta EE 命名空间
- 验证编译通过

### 阶段二：Spring Boot 3.5 → 4.0 平台迁移
- 升级 Spring Boot BOM 至 4.0.x
- 适配 Spring Framework 6.2+ 变更
- 处理 Jackson 3.x 迁移（如有）

### 阶段三：Spring AI 1.x → 2.0 框架迁移
- 升级 Spring AI BOM 至 2.0.x
- 更新 `ChatModel` / `EmbeddingModel` API 变更
- 检查 Advisor 链 API 变更
- 更新配置属性前缀（如有变更）

## 关键文件

- `pom.xml` — 依赖版本管理
- `src/main/resources/application.yml` — Spring AI 配置
- `src/**/ChatModelRegistry.java` — 多模型注册
- `src/**/AiClientFactory.java` — AI 客户端工厂
- `docs/spring-ai-1.x-to-2.x-migration-guide.md` — 详细迁移指南（1068 行）

## 验证清单

- [ ] `mvn clean compile -DskipTests` 通过
- [ ] 所有 `@Bean` 定义的 AI 组件正常注入
- [ ] 聊天接口端点响应正常
- [ ] RAG 检索功能正常
- [ ] 可观测性指标正常暴露

## 常见陷阱

- DashScope 等第三方 starter 可能尚未适配 Spring AI 2.0，需检查版本兼容性
- `DashScopeMultimodalEmbeddingAutoConfiguration` 等自动配置类可能在新版本中移除
- 部分 `spring-ai-*` 模块已重命名或合并
