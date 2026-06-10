Spring AI Agent 生产级可观测性调研报告
环境基线：Spring Boot 3.4.4 + Spring AI 1.1.2 + spring-ai-alibaba-dashscope 1.1.2.2
调研来源：Spring AI / Spring Boot 3.4 官方文档（Firecrawl 抓取）、Context7、Spring AI Alibaba 官方实践文档、Micrometer 官方文档

1. Spring AI 1.1.x 内置 Observability
1.1 架构与依赖
Spring AI 基于 Spring 生态的 Micrometer Observation 提供 metrics + tracing；metrics 必需 spring-boot-starter-actuator。

用途	Maven 坐标	版本管理
Metrics + Actuator（必需）
org.springframework.boot:spring-boot-starter-actuator
Boot 3.4.4 BOM
Prometheus 导出（必需）
io.micrometer:micrometer-registry-prometheus
Boot BOM → 1.14.14
Distributed Tracing（可选）
io.micrometer:micrometer-tracing-bridge-otel
Boot BOM → 1.4.13
OTLP 导出（可选）
io.opentelemetry:opentelemetry-exporter-otlp
Boot BOM
Zipkin + Brave（可选）
micrometer-tracing-bridge-brave + zipkin-reporter-brave
Boot BOM
结论：Actuator、Micrometer、Prometheus registry 均由 Spring Boot BOM 管理，无需写 version；只有 spring-ai-alibaba-starter-dashscope:1.1.2.2 需单独声明。

<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
  <groupId>io.micrometer</groupId>
  <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
<!-- 可选：分布式追踪 -->
<dependency>
  <groupId>io.micrometer</groupId>
  <artifactId>micrometer-tracing-bridge-otel</artifactId>
</dependency>
<dependency>
  <groupId>io.opentelemetry</groupId>
  <artifactId>opentelemetry-exporter-otlp</artifactId>
</dependency>
来源：

Spring AI Observability
Spring Boot 3.4 Tracing
1.2 自动暴露的 Metrics（Prometheus 名称）
Spring AI 使用 点号 base name（如 gen_ai.client.operation），Prometheus 导出为 下划线 + 后缀。

ChatClient（框架层）
Micrometer Base Name	Prometheus 时序	类型
gen_ai.chat.client.operation
gen_ai_chat_client_operation_seconds_{count,sum,max} + gen_ai_chat_client_operation_active_count
Timer
ChatModel（模型 provider 执行）
Micrometer Base Name	Prometheus 时序	类型
gen_ai.client.operation
gen_ai_client_operation_seconds_{count,sum,max} + gen_ai_client_operation_active_count
Timer
gen_ai.client.token.usage
gen_ai_client_token_usage_total
Counter
Token 标签（gen_ai_client_token_usage_total）：

Label	含义
gen_ai_token_type=input
Prompt tokens
gen_ai_token_type=output
Completion tokens
gen_ai_token_type=total
合计
VectorStore
Base Name	Prometheus
db.vector.client.operation
db_vector_client_operation_seconds_*
Tool / Advisor
文档定义了 Observation/Span（spring.ai.tool、spring.ai.advisor），但 More Metrics Reference 章节仅列出 ChatClient、ChatModel、VectorStore 三类 Prometheus 指标表。Tool/Advisor 的 Timer 由 DefaultMeterObservationHandler 自动从 observation name 生成（命名规则同上）。

来源：Spring AI Observability — More Metrics Reference

1.3 Spans / Observation 属性（Tracing）
组件	Observation 名	低基数 Keys（进 metrics+traces）	高基数 Keys（仅 traces）
ChatClient
spring.ai.chat.client
gen_ai.operation.name=framework, gen_ai.system=spring_ai, spring.ai.kind=chat_client, spring.ai.chat.client.stream
gen_ai.prompt, spring.ai.chat.client.tool.names, spring.ai.chat.client.conversation.id 等
Advisor
spring.ai.advisor
gen_ai.operation.name=framework, spring.ai.kind=advisor
spring.ai.advisor.name, spring.ai.advisor.order
ChatModel
gen_ai.client.operation
gen_ai.operation.name, gen_ai.system, gen_ai.request.model, gen_ai.response.model
gen_ai.usage.input_tokens, gen_ai.usage.output_tokens, gen_ai.usage.total_tokens, gen_ai.prompt, gen_ai.completion 等
Tool Call
spring.ai.tool
gen_ai.operation.name=framework, spring.ai.kind=tool_call, spring.ai.tool.definition.name
spring.ai.tool.call.arguments, spring.ai.tool.call.result（需开启）
VectorStore
db.vector.client.operation
db.operation.name, db.system, spring.ai.kind=vector_store
db.vector.query.content, db.vector.query.response.documents 等
规则：低基数 keys → metrics + traces；高基数 keys → 仅 traces。

来源：Spring AI Observability

1.4 配置项（1.1.x，含 1.0.0-RC1 重命名）
配置项	默认	作用
spring.ai.chat.client.observations.log-prompt
false
ChatClient prompt 写日志（非 metric）
spring.ai.chat.client.observations.log-completion
false
ChatClient completion 写日志
spring.ai.chat.observations.log-prompt
false
ChatModel prompt 写日志
spring.ai.chat.observations.log-completion
false
ChatModel completion 写日志
spring.ai.chat.observations.include-error-logging
false
错误日志
spring.ai.tools.observations.include-content
false
Tool 参数/结果写入 span 属性
spring.ai.vectorstore.observations.log-query-response
false
Vector 查询响应写日志
spring.ai.image.observations.log-prompt
false
Image prompt 写日志
重要：1.0.0-RC1 起 include-prompt → log-prompt，include-completion → log-completion；prompt/completion 默认不进 metric/span，仅可通过 log 或（Tool）span attribute 开启。

来源：

Spring AI Observability
Spring AI Upgrade Notes — Observability
1.5 ChatModel Token Usage 是否默认作为 Metric 暴露？
是，但有前提：

存在 gen_ai.client.token.usage Counter → Prometheus gen_ai_client_token_usage_total
Provider 必须在 ChatResponse.getMetadata().getUsage() 中返回 token 数据，Observation 才会 record
Token 数值同时作为 span 高基数 key（gen_ai.usage.*），但 聚合用量应查 Counter metric
官方文档列出的 ChatModel Observability 内置支持 provider：

Anthropic, Azure OpenAI, Mistral AI, Ollama, OpenAI, Vertex AI, MiniMax, Moonshot, QianFan, Zhipu AI

DashScope 不在此列表（见第 5 节 Alibaba 兼容性）。

来源：Spring AI Observability — Chat Model

2. Spring Boot 3.4 Actuator + Prometheus 标准接入
2.1 依赖
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
  <groupId>io.micrometer</groupId>
  <artifactId>micrometer-registry-prometheus</artifactId>
  <!-- 版本由 Boot 3.4.4 BOM 管理，无需写 version -->
</dependency>
classpath 存在 micrometer-registry-prometheus 时 Boot 自动配置 PrometheusMeterRegistry 和 /actuator/prometheus 端点。

来源：

Spring Boot 3.4 Metrics — Getting Started
Spring Boot 3.4 Endpoints — prometheus
2.2 application.yml 完整示例
spring:
  application:
    name: jc-ai-agent-backend
  ai:
    chat:
      client:
        observations:
          log-prompt: false        # 生产建议 false
          log-completion: false
      observations:
        log-prompt: false
        log-completion: false
    tools:
      observations:
        include-content: false     # 注意：属性前缀是 spring.ai.tools（复数）
    dashscope:
      observations:                # Alibaba 扩展（见第 5 节）
        log-prompt: false
        log-completion: false
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics  # 默认仅 health
      base-path: /actuator
  endpoint:
    health:
      show-details: when_authorized
    prometheus:
      enabled: true
  prometheus:
    metrics:
      export:
        enabled: true              # 默认 true（有依赖时）
  metrics:
    tags:
      application: ${spring.application.name}
    distribution:
      percentiles-histogram:
        agent.execution: true      # 自定义 Timer 开启 histogram
      percentiles:
        agent.execution: 0.5,0.95,0.99
  tracing:
    sampling:
      probability: 1.0             # 生产建议调低，如 0.1
你的项目 API 前缀为 /api，Actuator 默认在 根路径 /actuator/prometheus（非 /api/actuator），除非配置 management.endpoints.web.base-path 或独立 management.server.port。

Prometheus scrape 配置：

scrape_configs:
  - job_name: jc-ai-agent
    metrics_path: "/actuator/prometheus"
    static_configs:
      - targets: ["localhost:8525"]
来源：

Spring Boot 3.4 Metrics — Prometheus
Spring Boot 3.4 Endpoints — Exposing
3. Micrometer 自定义 Agent 业务指标
3.1 推荐指标命名
业务场景	指标名	类型	说明
Agent 执行耗时
agent.execution
Timer
单次 Agent run
会话工具调用次数
agent.session.tool.count
DistributionSummary
每会话结束时 record 一次
死循环/兜底触发
agent.loop.fallback
Counter + tag
reason=max_iterations 等
活跃 Agent 会话
agent.sessions.active
Gauge
可选
3.2 代码示例
@Component
public class AgentMetrics {
    private final Counter loopFallbackCounter;
    private final DistributionSummary sessionToolCount;
    private final Timer agentExecutionTimer;
    public AgentMetrics(MeterRegistry registry) {
        this.loopFallbackCounter = Counter.builder("agent.loop.fallback")
            .description("Agent loop fallback triggers")
            .tag("component", "quiz-agent")
            .register(registry);
        this.sessionToolCount = DistributionSummary.builder("agent.session.tool.count")
            .description("Tool invocations per agent session")
            .baseUnit("calls")
            .publishPercentileHistogram()   // Prometheus histogram buckets
            .register(registry);
        this.agentExecutionTimer = Timer.builder("agent.execution")
            .description("Agent execution latency")
            .publishPercentileHistogram()
            .register(registry);
    }
    public void recordSession(int toolCalls) {
        sessionToolCount.record(toolCalls);
    }
    public void recordFallback(String reason) {
        loopFallbackCounter.increment(Tags.of("reason", reason));
    }
    public <T> T timeExecution(Supplier<T> task) {
        return agentExecutionTimer.record(task);
    }
}
3.3 指标类型选型
场景	推荐	理由
工具调用次数分布
DistributionSummary + publishPercentileHistogram()
记录每个会话一个数值的幅度分布；Micrometer 明确说测时间用 Timer，测非时间幅度用 DistributionSummary
死循环/兜底触发率
Counter + reason tag
单调递增，适合 rate() 算比例
执行时间分布
Timer + publishPercentileHistogram()
Timer 是时间的专用 DistributionSummary
若需固定 SLO 分桶（如 ≤1s/≤5s/≤30s），可用 .serviceLevelObjectives(Duration.ofSeconds(1), ...)。

3.4 @Timed + TimedAspect
@Configuration
public class MetricsAspectConfig {
    @Bean
    public TimedAspect timedAspect(MeterRegistry registry) {
        return new TimedAspect(registry);
    }
}
@Service
public class QuizAgentService {
    @Timed(value = "agent.quiz.run", description = "Quiz agent run",
           percentiles = {0.5, 0.95, 0.99})
    public AgentResult run(AgentRequest request) {
        // ...
    }
}
或通过 YAML 配置 histogram（无需改代码）：

management:
  metrics:
    distribution:
      percentiles-histogram:
        agent.quiz.run: true
      percentiles:
        agent.quiz.run: 0.5,0.95,0.99
来源：

Spring Boot 3.4 — Registering Custom Metrics
Micrometer — TimedAspect
Micrometer — Histograms and Percentiles
4. Grafana + Prometheus 告警示例
4.1 通用比率告警模板
# prometheus-rules.yml
groups:
  - name: agent-alerts
    rules:
      - alert: HighFallbackRate
        expr: |
          (
            sum(rate(agent_loop_fallback_total[5m]))
            /
            sum(rate(agent_session_tool_count_count[5m]))
          ) > 0.05
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Agent 兜底触发率超过 5%"
4.2 三类业务告警 PromQL
① 工具调用次数 > 10 的会话占比 > 5%
前提：使用 DistributionSummary agent.session.tool.count 且 publishPercentileHistogram()。

# 工具调用 > 10 的会话占比
1 - (
  sum(rate(agent_session_tool_count_bucket{le="10.0"}[5m]))
  /
  sum(rate(agent_session_tool_count_count[5m]))
) > 0.05
备选（显式 Counter 方案，更直观）：

sum(rate(agent_session_high_tool_calls_total[5m]))
/
sum(rate(agent_sessions_completed_total[5m])) > 0.05
② 死循环率 > 5%
sum(rate(agent_loop_fallback_total{reason="max_iterations"}[5m]))
/
sum(rate(agent_sessions_completed_total[5m])) > 0.05
③ 平均执行时间突增（对比 1 小时前基线 ×1.5）
(
  sum(rate(agent_execution_seconds_sum[5m]))
  /
  sum(rate(agent_execution_seconds_count[5m]))
)
>
1.5 * (
  sum(rate(agent_execution_seconds_sum[5m] offset 1h))
  /
  sum(rate(agent_execution_seconds_count[5m] offset 1h))
)
④（附）Spring AI Token 消耗异常
sum(rate(gen_ai_client_token_usage_total{gen_ai_token_type="total"}[5m])) by (gen_ai_system)
来源：Prometheus Alerting Rules

5. Spring AI Alibaba (DashScope) 兼容性
5.1 结论：兼容，但有文档/版本差异
维度	状态	说明
Observation 框架
✅
DashScope 走 gen_ai.client.operation，gen_ai.system=dashscope
Token usage 进 span
✅
官方示例 onStop 含 gen_ai.usage.input_tokens/output_tokens/total_tokens
Token usage 进 metric
⚠️ 需验证
取决于 ChatResponse.metadata.usage 是否正确填充；stream 场景可能延迟/缺失
Spring AI 官方内置 provider 列表
❌ 未列 DashScope
列表含 QianFan/MiniMax/Moonshot 等，不含 dashscope
Alibaba 专属配置
✅
spring.ai.dashscope.observations.log-prompt/log-completion
Alibaba 官方示例输出（DashScope qwen-plus）：

gen_ai.system='dashscope'
gen_ai.usage.input_tokens='9'
gen_ai.usage.output_tokens='7'
gen_ai.usage.total_tokens='16'
5.2 已知坑 / 注意事项
官方 Spring AI 文档未将 DashScope 列入 ChatModel observability 内置支持 — 实际由 spring-ai-alibaba 自行实现 ObservationConvention，应以其源码/示例为准。
Provider 级 vs 通用配置：Alibaba 文档用 spring.ai.dashscope.observations.*，Spring AI 通用为 spring.ai.chat.observations.*；两者可能并存，建议以 1.1.2.2 实际 @ConfigurationProperties 为准。
Stream 响应：ChatClient.stream() 的 token metric 可能在最后一个 chunk 才完整；告警/计费需考虑 aggregation 延迟。
Alibaba 官方 observability 文档基于 1.0.0.2，你用的 1.1.2.2 配置路径可能已变 — 建议对照 spring-ai-alibaba-examples/observability-example。
Tracing 示例用 Brave + Zipkin（micrometer-tracing-bridge-brave），生产可换 OTel + OTLP/Jaeger。
Prompt/Completion 安全：生产环境不要开启 log-prompt/log-completion。
来源：

Spring AI Alibaba Observability Best Practices
Spring AI Observability — Chat Model supported providers
6. 针对你项目的最小落地清单
<!-- pom.xml 新增 -->
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
  <groupId>io.micrometer</groupId>
  <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
暴露 /actuator/prometheus（端口 8525）
开箱即用 Spring AI 指标：gen_ai_client_operation_seconds_*、gen_ai_client_token_usage_total、gen_ai_chat_client_operation_seconds_*
自定义 Agent 指标：agent.session.tool.count（DistributionSummary）、agent.loop.fallback（Counter）、agent.execution（Timer）
Grafana 大盘：Spring AI 内置 + 自定义 Agent 指标
上线前在 DashScope 实际上线环境 curl /actuator/prometheus | grep gen_ai_client_token_usage 验证 token metric 是否有值
参考链接汇总
主题	URL
Spring AI Observability（主文档）
https://docs.spring.io/spring-ai/reference/observability/index.html
Spring AI Upgrade Notes
https://docs.spring.io/spring-ai/reference/upgrade-notes.html
Spring AI Usage Handling
https://docs.spring.io/spring-ai/reference/api/usage-handling.html
Spring Boot 3.4 Metrics
https://docs.spring.io/spring-boot/3.4/reference/actuator/metrics.html
Spring Boot 3.4 Endpoints
https://docs.spring.io/spring-boot/3.4/reference/actuator/endpoints.html
Spring Boot 3.4 Tracing
https://docs.spring.io/spring-boot/3.4/reference/actuator/tracing.html
Spring Boot 3.4 Prometheus API
https://docs.spring.io/spring-boot/3.4/api/rest/actuator/prometheus.html
Micrometer Timers / Histograms
https://docs.micrometer.io/micrometer/reference/1.14/concepts/timers.html
Micrometer Aspects (@Timed)
https://docs.micrometer.io/micrometer/reference/1.14/reference/aspects.html
Spring AI Alibaba Observability
https://java2ai.com/en/docs/1.0.0.2/practices/observability/observability/
OpenTelemetry Gen-AI SemConv
https://opentelemetry.io/docs/specs/semconv/gen-ai/
Prometheus Alerting Rules
https://prometheus.io/docs/prometheus/latest/configuration/alerting_rules/
