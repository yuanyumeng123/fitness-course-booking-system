# -*- coding: utf-8 -*-
"""重置数据库到种子状态：按顺序重放 schema.sql + seed.sql（会 DROP DATABASE，仅用于测试环境）

脚本目录与仓库同源：本文件位于 <repo>/e2e/，SQL 脚本位于 <repo>/gym-booking-backend/sql/，
因此换机后无需改路径即可运行。

连接参数可用环境变量覆盖：
    GYM_DB_HOST(默认 localhost) / GYM_DB_PORT(3306) / GYM_DB_USER(root) / GYM_DB_PASSWORD(123456)

用法：
    python reset_db.py
退出码：0 表示重置成功。
"""
import os
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent
SQL_DIR = REPO / 'gym-booking-backend' / 'sql'

MYSQL_USER = os.environ.get('GYM_DB_USER', 'root')
MYSQL_PWD = os.environ.get('GYM_DB_PASSWORD', '123456')
MYSQL_HOST = os.environ.get('GYM_DB_HOST', 'localhost')
MYSQL_PORT = os.environ.get('GYM_DB_PORT', '3306')
MYSQL_DB = os.environ.get('GYM_DB_NAME', 'gym_booking')

BASE = ['mysql', '-h', MYSQL_HOST, '-P', MYSQL_PORT, '-u' + MYSQL_USER, '-p' + MYSQL_PWD,
        '--default-character-set=utf8mb4']

for name in ('schema.sql', 'seed.sql'):
    f = SQL_DIR / name
    with open(f, 'rb') as fh:
        p = subprocess.run(BASE, stdin=fh, capture_output=True)
    msg = p.stderr.decode('utf-8', 'ignore').replace(
        'mysql: [Warning] Using a password on the command line interface can be insecure.\n', '')
    print(name, '->', 'OK' if p.returncode == 0 else 'FAIL')
    if msg.strip():
        print('   ', msg.strip()[:400])

p = subprocess.run(BASE + ['-N', MYSQL_DB, '-e',
                           'SELECT (SELECT COUNT(*) FROM sys_user), (SELECT COUNT(*) FROM course), '
                           '(SELECT COUNT(*) FROM course_schedule), (SELECT COUNT(*) FROM booking)'],
                   capture_output=True, text=True, encoding='utf-8', errors='ignore')
print('重置后计数（用户/课程/时段/预约）:', p.stdout.strip())
sys.exit(p.returncode)
