package fun.javierchen.jcaiagentbackend.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Agent 业务自定义指标
 * <p>
 * 指标清单：
 * <ul>
 *   <li>{@code agent.execution}          — Agent 单次执行耗时 (Timer)</li>
 *   <li>{@code agent.session.tool.count}  — 每会话工具调用/迭代次数 (DistributionSummary)</li>
 *   <li>{@code agent.loop.fallback}       — 降级/死循环触发次数 (Counter + reason tag)</li>
 *   <li>{@code agent.stream.request}      — 流式请求计数 (Counter + type tag)</li>
 *   <li>{@code agent.rag.retrieval}       — RAG 检索耗时 (Timer)</li>
 *   <li>{@code agent.rag.degraded}        — RAG ES 降级次数 (Counter)</li>
 * </ul>
 */
@Component
public class AgentMetrics {

    private final MeterRegistry registry;
    private final Timer agentExecutionTimer;
    private final DistributionSummary sessionToolCount;
    private final Counter loopFallbackCounter;
    private final Counter deadlockCounter;
    private final Counter streamRequestCounter;
    private final Counter fallbackRequestCounter;
    private final Timer ragRetrievalTimer;
    private final Counter ragDegradedCounter;

    public AgentMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.agentExecutionTimer = Timer.builder("agent.execution")
                .description("Agent 执行耗时")
                .publishPercentileHistogram()
                .register(registry);

        this.sessionToolCount = DistributionSummary.builder("agent.session.tool.count")
                .description("每会话迭代/工具调用次数")
                .baseUnit("calls")
                .publishPercentileHistogram()
                .register(registry);

        this.loopFallbackCounter = Counter.builder("agent.loop.fallback")
                .description("Agent 降级触发次数")
                .tag("component", "agent")
                .register(registry);

        this.deadlockCounter = Counter.builder("agent.loop.fallback")
                .description("Agent 死循环触发次数")
                .tag("component", "agent")
                .tag("reason", "deadlock")
                .register(registry);

        this.streamRequestCounter = Counter.builder("agent.stream.request")
                .description("Agent 流式请求次数")
                .register(registry);

        this.fallbackRequestCounter = Counter.builder("agent.stream.fallback")
                .description("Agent 流式降级次数")
                .register(registry);

        this.ragRetrievalTimer = Timer.builder("agent.rag.retrieval")
                .description("RAG 检索耗时")
                .publishPercentileHistogram()
                .register(registry);

        this.ragDegradedCounter = Counter.builder("agent.rag.degraded")
                .description("RAG ES 降级次数")
                .register(registry);
    }

    /**
     * 记录 Agent 执行耗时
     */
    public <T> T timeExecution(Supplier<T> task) {
        return agentExecutionTimer.record(task);
    }

    /**
     * 记录 Agent 执行耗时（Runnable）
     */
    public void timeExecution(Runnable task) {
        agentExecutionTimer.record(task);
    }

    /**
     * 记录执行耗时（毫秒）
     */
    public void recordExecution(long durationMs) {
        agentExecutionTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 记录会话迭代次数（近似工具调用次数）
     */
    public void recordSessionIterations(int iterations) {
        sessionToolCount.record(iterations);
    }

    /**
     * 记录降级触发
     */
    public void recordFallback(String reason) {
        Counter.builder("agent.loop.fallback")
                .description("Agent 降级触发次数")
                .tag("component", "agent")
                .tag("reason", reason)
                .register(registry)
                .increment();
    }

    /**
     * 记录死循环触发
     */
    public void recordDeadlock() {
        deadlockCounter.increment();
    }

    /**
     * 记录流式请求
     */
    public void recordStreamRequest() {
        streamRequestCounter.increment();
    }

    /**
     * 记录流式降级
     */
    public void recordStreamFallback() {
        fallbackRequestCounter.increment();
    }

    /**
     * 记录 RAG 检索耗时
     */
    public <T> T timeRagRetrieval(Supplier<T> task) {
        return ragRetrievalTimer.record(task);
    }

    /**
     * 记录 RAG 检索耗时（毫秒）
     */
    public void recordRagRetrieval(long durationMs) {
        ragRetrievalTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 记录 RAG ES 降级
     */
    public void recordRagDegraded() {
        ragDegradedCounter.increment();
    }
}
