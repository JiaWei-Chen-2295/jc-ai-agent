# Stage 文档归档

> 已完成或仅作考古的规划/方案。**Coding Agent 默认不要读取本目录**（见根目录 [AGENTS.md](../../../AGENTS.md)）。

活跃文档见 [../README.md](../README.md)（若存在）或 [docs/README.md](../../README.md) §2。

---

## 归档清单

| 文件 | 主题 | 实施 commit / 说明 |
|:---|:---|:---|
| [01-JPA实施规划.md](./01-JPA实施规划.md) | Quiz JPA | 已完成 |
| [02-用户头像-OSS前端直传.md](./02-用户头像-OSS前端直传.md) | OSS 头像直传 | 已完成 |
| [04-混合检索ES迁移规划.md](./04-混合检索ES迁移规划.md) | PGVector + ES RRF | 已完成 |
| [05-文档向量化可观测.md](./05-文档向量化可观测.md) | RAG Benchmark 指标 | 已完成 |
| [06-Agent可观测性接口实现规划.md](./06-Agent可观测性接口实现规划.md) | Agent 可观测 API | 已完成 |
| [streaming-voice-tts-streaming-fix-plan.md](./streaming-voice-tts-streaming-fix-plan.md) | TTS ttsv2 双向流 | `cc76742` |

---

## 从历史提交找回

```bash
# 查看某文件在归档前的最后一次修改
git log --oneline -- docs/stage/04-混合检索ES迁移规划.md

# 查看归档移动前的完整内容（将 <commit> 换为 git log 中「archive」提交的父提交）
git show <commit>^:docs/stage/04-混合检索ES迁移规划.md

# 仅检出到工作区（不切换分支）
git checkout <commit>^ -- docs/stage/04-混合检索ES迁移规划.md
```

归档移动提交后，也可：

```bash
git show HEAD:docs/stage/archive/04-混合检索ES迁移规划.md
```
