@echo off
REM PostgreSQL 数据库导出脚本 (Windows 版本)
REM 数据库: love_app
REM 确保编码格式为 UTF-8，保证在 Linux 系统上不会乱码

setlocal enabledelayedexpansion

REM 数据库配置
set DB_HOST=localhost
set DB_PORT=5432
set DB_NAME=love_app
set DB_USER=postgres
REM 如果需要密码，可以在这里设置或通过环境变量传递
REM set DB_PASSWORD=your_password

REM 输出文件配置
for /f "tokens=2 delims==" %%I in ('wmic os get localdatetime /value 2^>nul') do set datetime=%%I
set TIMESTAMP=%datetime:~0,8%_%datetime:~8,6%
set OUTPUT_DIR=backups
set OUTPUT_FILE=%OUTPUT_DIR%\love_app_dump_%TIMESTAMP%.sql

REM 创建备份目录
if not exist "%OUTPUT_DIR%" mkdir "%OUTPUT_DIR%"

echo 开始导出数据库: %DB_NAME%
echo 目标文件: %OUTPUT_FILE%
echo 编码格式: UTF-8

REM 使用 pg_dump 导出数据库
REM -U: 指定用户
REM -h: 指定主机
REM -p: 指定端口
REM -d: 指定数据库
REM -F: 输出格式 (plain text)
REM -C: 包含 CREATE DATABASE 语句
REM --encoding: 指定编码为 UTF-8
REM -v: 详细模式

if defined DB_PASSWORD (
    set PGPASSWORD=%DB_PASSWORD%
)

pg_dump -U %DB_USER% -h %DB_HOST% -p %DB_PORT% -d %DB_NAME% -F p -C --encoding=UTF-8 -v > "%OUTPUT_FILE%"

if %errorlevel% neq 0 (
    echo 数据库导出失败!
    pause
    exit /b 1
)

echo 数据库导出完成!
echo 文件路径: %CD%\%OUTPUT_FILE%

REM 显示文件大小
for %%A in ("%OUTPUT_FILE%") do echo 文件大小: %%~zA 字节

REM 显示文件前几行确认编码
echo.
echo 前 5 行内容预览:
more /n +1 "%OUTPUT_FILE%" | findstr /n "^" | findstr "^[1-5]:"

pause
