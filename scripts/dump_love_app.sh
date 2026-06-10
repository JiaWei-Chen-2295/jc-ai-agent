#!/bin/bash
# PostgreSQL 数据库导出脚本
# 数据库: love_app
# 确保编码格式为 UTF-8，保证在 Linux 系统上不会乱码

set -e

# 数据库配置
DB_HOST="localhost"
DB_PORT="5432"
DB_NAME="love_app"
DB_USER="postgres"
# 如果需要密码，可以在这里设置或通过环境变量传递
# DB_PASSWORD="your_password"

# 输出文件配置
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
OUTPUT_DIR="./backups"
OUTPUT_FILE="${OUTPUT_DIR}/love_app_dump_${TIMESTAMP}.sql"

# 创建备份目录
mkdir -p "$OUTPUT_DIR"

echo "开始导出数据库: ${DB_NAME}"
echo "目标文件: ${OUTPUT_FILE}"
echo "编码格式: UTF-8"

# 使用 pg_dump 导出数据库
# -U: 指定用户
# -h: 指定主机
# -p: 指定端口
# -d: 指定数据库
# -F: 输出格式 (plain text)
# -C: 包含 CREATE DATABASE 语句
# --encoding: 指定编码为 UTF-8
# -v: 详细模式

if [ -n "$DB_PASSWORD" ]; then
    export PGPASSWORD="$DB_PASSWORD"
fi

pg_dump -U "$DB_USER" -h "$DB_HOST" -p "$DB_PORT" -d "$DB_NAME" -F p -C --encoding=UTF-8 -v > "$OUTPUT_FILE"

echo "数据库导出完成!"
echo "文件大小: $(du -h "$OUTPUT_FILE" | cut -f1)"
echo "文件路径: $(realpath "$OUTPUT_FILE")"

# 显示文件前几行确认编码
echo ""
echo "前 5 行内容预览:"
head -n 5 "$OUTPUT_FILE"
