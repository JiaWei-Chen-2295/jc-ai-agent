# PostgreSQL 数据库导出指南

## 概述

本指南介绍如何将 PostgreSQL 数据库 `love_app` 导出到本地，确保编码格式为 UTF-8，保证在 Linux 系统上不会出现乱码。

## 快速开始

### 方法 1: 使用快速导出脚本 (推荐)

1. 双击运行 `scripts/dump_love_app_quick.bat`
2. 等待导出完成
3. 导出文件保存在 `backups/` 目录下

### 方法 2: 手动命令行导出

打开命令行或 PowerShell，运行以下命令：

```bash
pg_dump -U postgres -h localhost -p 5432 -d love_app -F p -C --encoding=UTF-8 -v > backups/love_app_dump.sql
```

### 方法 3: 使用 Bash 脚本 (Linux/Mac)

```bash
chmod +x scripts/dump_love_app.sh
./scripts/dump_love_app.sh
```

## 参数说明

| 参数 | 说明 |
|------|------|
| `-U postgres` | 数据库用户名 |
| `-h localhost` | 数据库主机地址 |
| `-p 5432` | 数据库端口 |
| `-d love_app` | 数据库名称 |
| `-F p` | 输出格式为纯文本 (plain text) |
| `-C` | 在导出文件开头包含 CREATE DATABASE 语句 |
| `--encoding=UTF-8` | 指定导出文件编码为 UTF-8 |
| `-v` | 详细模式，显示导出进度 |

## 编码保证

### 为什么选择 UTF-8？

1. **跨平台兼容性**: UTF-8 是 Linux、Mac、Windows 都支持的通用编码
2. **中文支持**: 完美支持中文字符，不会出现乱码
3. **PostgreSQL 默认编码**: PostgreSQL 默认使用 UTF-8 编码

### 验证编码

导出完成后，可以验证文件编码：

**Windows (PowerShell):**
```powershell
Get-Content backups/love_app_dump.sql -Encoding UTF8 | Select-Object -First 5
```

**Linux/Mac:**
```bash
file -i backups/love_app_dump.sql
head -5 backups/love_app_dump.sql
```

**使用 Notepad++ (Windows):**
1. 打开导出的 SQL 文件
2. 点击菜单 "编码" -> "字符集"
3. 查看当前编码，确保为 "UTF-8"

## 导入到 Linux 系统

### 方法 1: 直接导入

```bash
# 在 Linux 系统上执行
psql -U postgres -h localhost -d love_app -f backups/love_app_dump.sql
```

### 方法 2: 使用压缩文件

```bash
# 压缩导出文件
gzip backups/love_app_dump.sql

# 传输到 Linux 系统后解压并导入
gunzip -c backups/love_app_dump.sql.gz | psql -U postgres -h localhost -d love_app
```

## 常见问题

### Q1: 导出失败，提示 "pg_dump: command not found"

**原因**: PostgreSQL 客户端工具未安装或未添加到系统路径

**解决方案**:
1. 确保已安装 PostgreSQL
2. 将 PostgreSQL 的 bin 目录添加到系统 PATH
   - 默认路径: `C:\Program Files\PostgreSQL\<版本号>\bin`

### Q2: 连接失败，提示 "FATAL: password authentication failed"

**原因**: 密码错误或未设置密码

**解决方案**:
1. 方法 1: 设置环境变量
   ```bash
   set PGPASSWORD=your_password
   pg_dump ...
   ```

2. 方法 2: 修改 pg_hba.conf 文件，临时使用 trust 认证

### Q3: 导出文件在 Linux 上仍然乱码

**原因**: 文件编码不是 UTF-8

**解决方案**:
1. 使用 `iconv` 转换编码:
   ```bash
   iconv -f GBK -t UTF-8 input.sql > output.sql
   ```

2. 重新导出，确保使用 `--encoding=UTF-8` 参数

### Q4: 导出的文件太大

**解决方案**:
1. 使用自定义格式导出 (压缩):
   ```bash
   pg_dump -U postgres -h localhost -p 5432 -d love_app -F c -C --encoding=UTF-8 -v > backups/love_app_dump.dump
   ```

2. 使用 tar 格式导出:
   ```bash
   pg_dump -U postgres -h localhost -p 5432 -d love_app -F t -C --encoding=UTF-8 -v > backups/love_app_dump.tar
   ```

## 文件说明

| 文件 | 说明 |
|------|------|
| `dump_love_app_quick.bat` | Windows 快速导出脚本 (推荐) |
| `dump_love_app.bat` | Windows 完整导出脚本 |
| `dump_love_app.sh` | Linux/Mac 导出脚本 |
| `README_DUMP.md` | 本文档 |

## 注意事项

1. **备份重要数据**: 导出前请确保已备份重要数据
2. **权限要求**: 需要数据库用户的导出权限 (通常是 superuser 或 pg_dump 角色)
3. **磁盘空间**: 确保有足够的磁盘空间存储导出文件
4. **网络连接**: 如果数据库在远程服务器，请确保网络连接正常

## 技术支持

如果遇到问题，请检查：
1. PostgreSQL 服务是否正在运行
2. 数据库连接信息是否正确
3. 用户权限是否足够
4. 防火墙是否阻止了连接
