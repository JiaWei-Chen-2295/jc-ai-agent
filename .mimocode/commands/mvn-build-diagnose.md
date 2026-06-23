---
description: "Maven 构建 + 诊断循环：编译、依赖分析、ClassNotFoundException 排查"
---

# Maven 构建诊断

当用户报告编译错误、依赖冲突或 ClassNotFoundException 时，按以下流程诊断。

## 步骤

1. **首次编译**（跳过测试）：
   ```
   mvn clean compile -DskipTests -Dfile.encoding=UTF-8 2>&1 | iconv -f GBK -t UTF-8
   ```

2. **如果报 ClassNotFoundException**：
   - 定位缺失类所属的 Maven 坐标（groupId:artifactId）
   - 检查 `pom.xml` 中是否已声明该依赖
   - 检查版本是否冲突：`mvn dependency:tree -Dincludes=<groupId>`
   - 检查本地仓库 JAR 是否存在：`ls ~/.m2/repository/<path>/`

3. **如果报版本冲突**：
   - 使用 `mvn dependency:tree` 查看完整依赖树
   - 用 `<exclusions>` 排除冲突版本
   - 确认 Spring AI / Spring Boot 版本对齐

4. **如果报自动配置类找不到**：
   - 检查 `spring-autoconfigure-metadata.properties` 或 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
   - 可能是第三方库版本与 Spring Boot 版本不兼容

5. **修复后重新编译**，确认 BUILD SUCCESS。

## 常见项目特定问题

- **DashScope 依赖**：`com.alibaba.cloud.ai:spring-ai-alibaba-dashscope` 版本需与 Spring AI 版本对齐
- **ES 客户端**：`co.elastic.clients:elasticsearch-java` 版本需匹配 ES 服务器版本
- **iconv 编码**：Windows 环境下 Maven 输出为 GBK，需用 `iconv -f GBK -t UTF-8` 转码
