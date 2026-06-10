## 从零搭建生产级 RAG 混合检索：PGVector + Elasticsearch BM25 并行检索与 RRF 融合的工程实践

当你给 RAG 系统上传了一批学习资料，然后问 AI 一个专业术语的含义时，可能会遇到这样的尴尬——语义向量检索返回的是"意思最接近"的段落，但偏偏漏掉了那个精确包含这个术语的段落。这不是 Bug，而是单一检索范式的天然盲区。本文将深入一个实际项目，拆解如何用"向量语义检索 + BM25 关键词检索"双路并行、RRF 排序融合、故障自动降级这套组合拳，把 RAG 的检索质量从"能用"提升到"生产级可靠"。

---

### 问题的起点：单一向量检索为什么不够

RAG（Retrieval-Augmented Generation，检索增强生成）的核心链路是"先检索，再生成"——先从知识库中找到与用户问题相关的文档片段，再把这些片段作为上下文喂给大模型生成回答。检索质量直接决定了回答质量，检索错了，后面再好的模型也是白搭。

大多数 RAG 入门教程使用的是纯向量检索：把文档分块后用 Embedding 模型转成向量，存入向量数据库（如 PGVector），查询时把用户问题也转成向量，通过余弦相似度找到最相近的 Top-K 个文档块。这种方式对"语义相似"的查询效果很好，比如用户问"如何提高学习效率"，它能找到讨论学习方法的段落。但它有一个根本性的弱点：**对精确关键词不敏感**。

设想知识库中有一段关于"RRF（Reciprocal Rank Fusion）算法"的详细描述，用户直接问"什么是 RRF"。向量检索可能会返回讨论"排序算法"或"信息检索"的段落，因为它们在高维向量空间中距离较近，但偏偏跳过了那个最精确匹配"RRF"这个关键词的段落——因为"RRF"作为缩写，其语义表示在向量空间中可能和全称"Reciprocal Rank Fusion"相距甚远。

反过来，传统的 BM25 关键词检索擅长精确匹配——只要文档中出现了"RRF"这个词，它就一定能命中。但 BM25 不理解语义，用户问"怎么让电脑更流畅"，它无法关联到"优化系统性能"的段落，因为字面上没有重叠词。

两种检索方式恰好互为镜像：一个懂语义不懂关键词，一个懂关键词不懂语义。那么，把两者结合起来不就行了？这正是混合检索的核心思路。

---

### 架构设计：两条路并行，最后汇合

在这个项目中，混合检索由 `HybridRetriever` 类统一编排，架构非常清晰：

```
用户查询
  │
  ├─── CompletableFuture 异步 ──→ PGVector 向量语义检索
  │                                    （1536 维 text-embedding-v2）
  │
  └─── CompletableFuture 异步 ──→ Elasticsearch BM25 关键词检索
                                       （ik_smart 中文分词器）
  │
  ▼
RRF 排序融合（k=60）
  │
  ▼
返回 Top-K 文档
```

两路检索通过 Java 的 `CompletableFuture` 并行执行，总延迟取决于较慢的那一路而非两路之和。这是一个重要的工程决策：如果把向量检索和 BM25 做成串行，每次查询的延迟就是两者相加（比如各 200ms 就变成了 400ms），而并行执行则把总延迟控制在 200ms 左右——和单路检索几乎一样快。

核心代码的结构如下：

```java
CompletableFuture<StageResult> vectorFuture = CompletableFuture.supplyAsync(() -> {
    long start = System.nanoTime();
    List<Document> docs = vectorSearch(request);
    return new StageResult(docs, (System.nanoTime() - start) / 1_000_000, null);
});

CompletableFuture<List<Document>> keywordFuture = CompletableFuture.supplyAsync(() -> {
    long start = System.nanoTime();
    try {
        List<Document> docs = esKeywordSearchService.search(request);
        ragTraceStore.recordEsDocs(trace.getTraceId(), docs, (System.nanoTime() - start) / 1_000_000);
        return docs;
    } catch (Exception e) {
        log.warn("ES 检索失败，降级为纯向量检索: {}", e.getMessage());
        ragTraceStore.markDegraded(trace.getTraceId(), e.getMessage());
        return List.of();
    }
});

StageResult vectorResult = vectorFuture.join();
List<Document> keywordResults = keywordFuture.join();
```

注意 `keywordFuture` 中的 `catch` 块——这并非普通的异常日志记录，而是整个降级策略的关键入口。后面会专门展开讲。

---

### RRF 融合：简单到不需要调参的排序算法

两路检索各自返回了一组文档，接下来面临的核心问题是：怎么把两份"排行榜"合并成一份？

一个直觉的做法是加权求和：把向量检索的相似度分数和 BM25 的 TF-IDF 分数按某个权重加起来。但这有一个棘手问题——**两种分数的量纲完全不同**。向量检索的余弦相似度在 0 到 1 之间，而 BM25 的分数可以是 0 到正无穷，两者的分布特性差异巨大。你需要精心调参来平衡两者的权重，而且每次更换数据集或模型都可能需要重新调参。

这个项目选择了 RRF（Reciprocal Rank Fusion）算法，一种极其优雅的方案。RRF 的核心思想是：**不比较分数，只比较排名**。

对于每份排行榜中的每个文档，RRF 按照它在列表中的排名位置（rank）计算一个分数：

```
RRF_score(d) = Σ  1 / (k + rank_i(d))
               i∈所有排行榜
```

其中 `k` 是一个常数（本项目取默认值 60），`rank_i(d)` 是文档 d 在第 i 份排行榜中的位置（从 1 开始）。如果一个文档在多份排行榜中都出现了，它的 RRF 分数会被叠加，从而获得更高的综合排名。

具体实现在 `RRFMerger` 类中：

```java
public static List<Document> merge(List<List<Document>> resultLists, int topK, int rrfK) {
    Map<String, Double> scoreMap = new HashMap<>();
    Map<String, Document> docMap = new HashMap<>();

    for (List<Document> results : resultLists) {
        for (int rank = 0; rank < results.size(); rank++) {
            Document document = results.get(rank);
            if (document == null || document.getId() == null) continue;
            double score = 1.0 / (rrfK + rank + 1);
            scoreMap.merge(document.getId(), score, Double::sum);
            docMap.putIfAbsent(document.getId(), document);
        }
    }

    return scoreMap.entrySet().stream()
            .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
            .limit(topK)
            .map(entry -> { /* 构建带 RRF 分数的 Document */ })
            .toList();
}
```

代码很短，但设计上有几个值得注意的细节。

第一，`scoreMap.merge(document.getId(), score, Double::sum)` 这一行是 RRF 的精髓——当一个文档同时出现在向量检索结果和 BM25 结果中时，两路的排名分数会被累加。假设文档 A 在向量检索中排第 1（RRF 分数 1/61），在 BM25 中也排第 1（RRF 分数 1/61），那它的综合分数就是 2/61 ≈ 0.0328，高于只出现在一路中的任何文档。这正是"交叉验证"的效果——两种检索方式都认为重要的文档，理应排得更靠前。

第二，`docMap.putIfAbsent` 保证了同一个文档只保留第一次出现的元数据，避免重复构建。

第三，RRF 的 k 值设为 60 是学术界经验值——原始论文 by Gordon Cormack 等人通过大量实验表明 k=60 在绝大多数检索场景下表现稳定，不需要针对特定数据集调参。这对工程落地非常友好：不用调参意味着部署即可用，运维成本低。

项目中为 RRF 融合编写了针对性的单元测试来验证核心行为：

```java
@Test
@DisplayName("相同文档在多路结果中重复出现时应提升排名")
void shouldBoostDocumentsAppearingInMultipleLists() {
    // docA 在列表1排第1，列表2排第2
    // docB 只在列表1排第2
    // docC 只在列表2排第1
    // 预期: docA 排最前（双路加分），docC 第二，docB 第三
    List<Document> merged = RRFMerger.merge(
            List.of(List.of(docA, docB), List.of(docC, docA)), 3, 60);
    assertThat(merged).extracting(Document::getId)
            .containsExactly("a", "c", "b");
}
```

这个测试用例精确验证了"双路命中提升排名"的核心预期——docA 虽然在两个列表中的排名都不是第一，但因为它同时出现在两个列表中，综合排名超过了单路第一的 docC。

---

### 优雅降级：当组件失败时系统不能崩溃

在生产环境中，Elasticsearch 可能因为网络抖动、节点重启、索引损坏等原因不可用。一个生产级系统不能因为某个组件挂了就让整个检索功能瘫痪。

这个项目实现了三层降级策略：

**第一层：配置级降级。** 通过 `@ConditionalOnProperty` 注解和构造器中的 `@Autowired(required = false)`，`EsKeywordSearchService` 在整个 ES 配置缺失时不会被加载。`HybridRetriever` 在构造时检测到 ES 服务为 null，会直接记录日志并永久退化为纯向量检索模式：

```java
@Autowired(required = false) EsKeywordSearchService esKeywordSearchService
...
if (this.esKeywordSearchService == null) {
    log.info("EsKeywordSearchService 不可用，混合检索将降级为纯向量检索");
}
```

这意味着如果你手头没有 Elasticsearch 环境，只需要在配置文件中关闭 `hybrid-search.enabled`，系统就能以纯向量检索模式正常运行——不需要改一行代码。

**第二层：运行时异常降级。** 即使 ES 服务正常启动了，运行时也可能出现偶发故障。`CompletableFuture` 中的 `catch` 块捕获所有异常，返回空列表而非抛出异常。`HybridRetriever` 在 `join()` 之后检查 ES 结果是否为空，如果为空则直接返回向量检索结果：

```java
if (keywordResults.isEmpty()) {
    ragTraceStore.markDegraded(trace.getTraceId(), "es result empty or failed");
    return vectorResults;
}
```

**第三层：对称降级。** 如果反过来，向量检索返回空结果而 BM25 有结果，系统同样不会报错，而是直接返回 BM25 结果。虽然这种场景在实践中较少见（PGVector 相对稳定），但代码层面做了对称处理，不留死角。

这三层降级策略确保了系统的鲁棒性：无论发生什么，用户总能得到一个"可用的"回答，而不是一个错误页面。降级对用户体验的影响是"回答质量可能稍差"，而非"功能完全不可用"——这是一个非常重要的工程取舍。

---

### 多租户隔离：检索层也不能漏

这个项目是一个多租户平台——每个用户可以创建个人空间和团队空间，不同空间的知识库严格隔离。多租户隔离通常在业务层做（查询时带上 `tenant_id` 条件），但在 RAG 检索这个"偏底层"的环节，隔离同样不能放松。

项目通过自研的 `TenantVectorStore` 替代了 Spring AI 默认的 `PgVectorStore`，在 SQL 层面强制带上 `tenant_id` 条件：

```sql
SELECT id, content, metadata, (embedding <=> ?) AS distance
FROM study_friends
WHERE tenant_id = ?        -- 强制租户隔离
AND metadata->>'documentId' IN (...)  -- 可选文档范围过滤
ORDER BY distance
LIMIT ?
```

租户 ID 的获取有一个优先级链：先从检索请求的过滤表达式中递归解析 `tenantId` 字段（适配 Spring AI Advisor 链式调用场景），再从 `TenantContextHolder`（基于 ThreadLocal 的请求上下文）中获取。这种设计既保证了通过标准 Spring AI Advisor 调用时租户信息不丢失，也兼容了直接调用检索服务的场景。

ES 侧的隔离同样通过 `bool.filter` 实现：

```java
b.filter(f -> f.term(t -> t.field("tenant_id").value(tenantId)));
```

这意味着即使是管理员执行全量 ES 同步操作，每个文档也会被写入其所属租户的隔离空间，检索时只能命中当前租户的数据。

---

### 可观测性：不能观测的系统就是黑盒

混合检索引入了额外的复杂性——两路并行检索、融合排序、可能的降级。如果没有可观测性，出了问题就只能靠猜。这个项目在检索层内嵌了完整的追踪能力。

每次检索请求都会创建一个 `RagRetrievalTrace` 对象，记录从开始到结束的全链路信息：

```java
RagRetrievalTrace trace = ragTraceStore.start(
    request.getQuery(), tenantId, request.getTopK(),
    hybridSearchEnabled, rrfK
);
// 分别记录向量检索结果和延迟
ragTraceStore.recordVectorDocs(trace.getTraceId(), vectorResults, vectorLatencyMs);
// 分别记录 ES 检索结果和延迟
ragTraceStore.recordEsDocs(trace.getTraceId(), keywordResults, esLatencyMs);
// 记录融合后的结果和融合耗时
ragTraceStore.recordMergedDocs(trace.getTraceId(), mergedDocs, mergeLatencyMs);
// 标记降级状态和原因
ragTraceStore.markDegraded(trace.getTraceId(), degradeReason);
// 完成追踪
ragTraceStore.finish(trace.getTraceId(), totalLatencyMs);
```

`RagTraceStore` 在内存中维护一个有上限的追踪队列（默认保留最近 300 条），通过双队列结构（`ConcurrentHashMap` + `LinkedList`）实现 O(1) 的写入和按时间排序的查询。每条追踪记录了：查询文本、租户 ID、向量检索的文档列表及延迟、ES 检索的文档列表及延迟、融合后的文档列表及延迟、是否发生了降级及降级原因。

这些追踪数据通过 REST API 暴露给前端（`/api/v1/agent/observability/rag/latest`），运维人员可以看到每一次检索的"X光片"：向量检索和 BM25 各返回了什么、融合后排序发生了什么变化、为什么某次查询的结果不太理想。

除了业务级追踪，项目还通过 Micrometer 注册了标准指标——`agent.rag.retrieval`（Timer，检索耗时分布）和 `agent.rag.degraded`（Counter，降级次数），可以直接对接 Prometheus + Grafana 做实时监控和告警。

---

### 为什么是 PGVector + Elasticsearch 而不是一个"全能"数据库

最后讨论一个架构选型层面的问题。市面上已经有不少号称"同时支持向量检索和全文检索"的数据库（如 Milvus、Weaviate），为什么这个项目选择了 PGVector + Elasticsearch 的组合？

核心原因是**关注点分离与生产可靠性**。PGVector 作为 PostgreSQL 的扩展，继承了 PostgreSQL 成熟的 ACID 事务、备份恢复、监控生态，用于存储向量数据和文档元数据天然可靠。Elasticsearch 则是全文检索领域的工业标准，其 BM25 实现经过了十多年的生产验证，分词器生态（如 ik_smart 中文分词）极其成熟。把两件事分别交给各自最擅长的系统来做，而不是押注在一个"全能但每项都不够成熟"的新兴数据库上，是一种务实的工程选择。

此外，这种架构天然支持渐进式部署——初期只需要 PostgreSQL + PGVector 就能跑起来（得益于降级策略），后续再接入 Elasticsearch 提升检索质量，零代码改动。这对于资源有限的团队来说尤其重要。

---

### 小结

回顾整个设计，这套混合检索方案的几个关键决策各有其工程考量：双路并行用 `CompletableFuture` 控制延迟不叠加；RRF 融合用排名而非分数来消除量纲差异，免去调参负担；三层降级策略确保组件故障不影响用户可用性；`TenantVectorStore` 在 SQL 层面而非应用层面做租户隔离，杜绝越权风险；`RagTraceStore` + Micrometer 提供从业务追踪到系统监控的完整可观测性。

这些设计不是来自教科书的最佳实践，而是在实际开发中遇到问题、分析问题、解决问题的工程产物。也许你正在搭建自己的 RAG 系统，希望这些经验能提供一些可参考的思路。
