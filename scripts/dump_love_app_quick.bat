@echo off
REM 快速导出 love_app 数据库到本地
REM 使用 UTF-8 编码，确保 Linux 系统不乱码

echo ========================================
echo PostgreSQL 数据库快速导出工具
echo ========================================
echo 数据库: love_app
echo 编码: UTF-8
echo ========================================

REM 创建备份目录
if not exist "backups" mkdir backups

REM 生成带时间戳的文件名
for /f "tokens=2 delims==" %%I in ('wmic os get localdatetime /value 2^>nul') do set datetime=%%I
set TIMESTAMP=%datetime:~0,8%_%datetime:~8,6%
set OUTPUT_FILE=backups\love_app_dump_%TIMESTAMP%.sql

echo.
echo 正在导出数据库到: %OUTPUT_FILE%
echo 请稍候...

REM 执行导出
pg_dump -U postgres -h localhost -p 5432 -d love_app -F p -C --encoding=UTF-8 -v > "%OUTPUT_FILE%"

if %errorlevel% equ 0 (
    echo.
    echo ✅ 导出成功!
    echo 文件路径: %CD%\%OUTPUT_FILE%
    echo.
    echo 文件信息:
    dir "%OUTPUT_FILE%"
    echo.
    echo 前 3 行预览:
    type "%OUTPUT_FILE%" | findstr /n "^" | findstr "^[1-3]:"
) else (
    echo.
    echo ❌ 导出失败!
    echo 请检查:
    echo 1. PostgreSQL 是否正在运行
    echo 2. 数据库连接信息是否正确
    echo 3. 用户权限是否足够
)

echo.
pause
