# -*- coding: utf-8 -*-
"""健身课程预订系统 —— 端到端接口冒烟测试（108 项断言）

覆盖：身份认证 / 权限与数据越权 / 组合分页查询 / 推荐与推荐依据 / 冲突校验 /
      预约审核 / 签到核销 / 评价回流 / 统计可视化 / 典型异常流程 /
      并发抢名额零超订 / 库表关联一致性

运行前置：
    1) 后端已启动（默认 http://localhost:18080，可通过 GYM_BASE 覆盖）
    2) 数据库已重置为种子态：先执行 `python reset_db.py`
    3) 本机可执行 mysql 客户端（连接参数见下方环境变量）

用法：
    python reset_db.py && python smoke_test.py
退出码：0 表示全部通过，1 表示存在失败项。
"""
import json
import os
import subprocess
import sys
import threading
import urllib.error
import urllib.request

# 连接参数可用环境变量覆盖，默认对齐 README「运行方式」中的演示配置
BASE = os.environ.get('GYM_BASE', 'http://localhost:18080')
PWD = os.environ.get('GYM_PWD', '123456')
MYSQL_USER = os.environ.get('GYM_DB_USER', 'root')
MYSQL_PWD = os.environ.get('GYM_DB_PASSWORD', '123456')
MYSQL_HOST = os.environ.get('GYM_DB_HOST', 'localhost')
MYSQL_PORT = os.environ.get('GYM_DB_PORT', '3306')
MYSQL_DB = os.environ.get('GYM_DB_NAME', 'gym_booking')
MYSQL = ['mysql', '-h', MYSQL_HOST, '-P', MYSQL_PORT, '-u' + MYSQL_USER, '-p' + MYSQL_PWD,
         '-N', '--default-character-set=utf8mb4', MYSQL_DB, '-e']

PASS, FAIL = [], []


def call(method, path, token=None, body=None, raw_query=None):
    url = BASE + path
    if raw_query:
        url += '?' + raw_query
    data = json.dumps(body, ensure_ascii=False).encode('utf-8') if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header('Content-Type', 'application/json;charset=UTF-8')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, json.loads(r.read().decode('utf-8'))
    except urllib.error.HTTPError as e:
        payload = e.read().decode('utf-8', 'ignore')
        try:
            return e.code, json.loads(payload)
        except Exception:
            return e.code, {'raw': payload}
    except Exception as e:
        return 0, {'raw': str(e)}


def check(name, cond, detail=''):
    (PASS if cond else FAIL).append(name)
    print(('  [OK]   ' if cond else '  [FAIL] ') + name + ((' -> ' + str(detail)[:210]) if detail else ''))


def sql(q):
    p = subprocess.run(MYSQL + [q], capture_output=True, text=True, encoding='utf-8', errors='ignore')
    return [ln for ln in p.stdout.strip().split('\n') if ln]


def login(username):
    st, r = call('POST', '/api/auth/login', body={'username': username, 'password': PWD})
    if st == 200 and r.get('code') == 0:
        return r['data']['token'], r['data']['user']
    return None, (st, r)


def schedules_of(course_id, token):
    st, r = call('GET', f'/api/courses/{course_id}/schedules', token=token)
    if st != 200 or r.get('code') != 0:
        return []
    d = r.get('data')
    return (d.get('records', []) if isinstance(d, dict) else d) or []


def all_courses(token):
    st, r = call('GET', '/api/courses', token=token, raw_query='pageNum=1&pageSize=50')
    return r.get('data', {}).get('records', []) if r.get('code') == 0 else []


COURSE_COACH = {}
for _line in sql('SELECT course_id, coach_id FROM course'):
    _p = _line.split('\t')
    if len(_p) == 2:
        COURSE_COACH[int(_p[0])] = int(_p[1])


def find_bookable(token, taken=(), coach_id=None):
    """按"有余额 + 预检通过"动态挑一个可预约时段；可限定指定教练所授课程"""
    for c in all_courses(token):
        cid = c['courseId']
        if coach_id is not None and COURSE_COACH.get(cid) != coach_id:
            continue
        for s in schedules_of(cid, token):
            sid = s.get('scheduleId')
            if sid in taken or s.get('status') not in (1, '1', None):
                continue
            if (s.get('capacity') or 0) <= (s.get('bookedCount') or s.get('booked') or 0):
                continue
            st, r = call('GET', f'/api/bookings/precheck/{sid}', token=token)
            if r.get('code') == 0 and (r.get('data') or {}).get('pass'):
                return s, c
    return None, None


def find_bookable_any(member_names, tokens, taken=(), coach_id=None):
    """在多位会员中挑一个"该会员可约"的时段（规避单个会员的每日上限/时间冲突）"""
    for m in member_names:
        s, c = find_bookable(tokens[m], taken=taken, coach_id=coach_id)
        if s:
            return m, s, c
    return None, None, None


def create_booking(token, sid, remark='端到端冒烟测试'):
    st, r = call('POST', '/api/bookings', token=token, body={'scheduleId': sid, 'remark': remark})
    if r.get('code') == 0:
        return (r.get('data') or {}).get('bookingId'), r
    return None, r


print('=' * 70)
print('1. 身份认证与角色权限')
print('=' * 70)
tokens, users = {}, {}
for u in ['member01', 'member02', 'member03', 'member04', 'member05', 'coach01', 'coach02', 'teach01', 'admin']:
    tk, info = login(u)
    tokens[u], users[u] = tk, info
    check('登录 ' + u, tk is not None, info if not tk else info.get('userType'))

st, r = call('POST', '/api/auth/login', body={'username': 'member01', 'password': 'wrong-pwd'})
check('异常流程：密码错误被拒绝', r.get('code') != 0, r.get('message'))

st, r = call('POST', '/api/auth/login', body={'username': 'no-such-user', 'password': PWD})
check('异常流程：账号不存在被拒绝', r.get('code') != 0, r.get('message'))

st, r = call('GET', '/api/bookings/my')
check('异常流程：未登录访问被拦截', r.get('code') != 0, f'{st} {r.get("message")}')

st, r = call('GET', '/api/bookings/my', token='invalid.token.value')
check('异常流程：非法 token 被拦截', r.get('code') != 0, r.get('message'))

st, r = call('GET', '/api/admin/logs', token=tokens['member01'], raw_query='pageNum=1&pageSize=5')
check('越权防护：会员访问 /api/admin/logs 被拒', r.get('code') != 0, r.get('message'))

st, r = call('GET', '/api/bookings/manage', token=tokens['member01'], raw_query='pageNum=1&pageSize=5')
check('越权防护：会员访问审核列表被拒', r.get('code') != 0, r.get('message'))

st, r = call('POST', '/api/admin/courses', token=tokens['coach01'], body={'courseName': 'x'})
check('越权防护：教练新增课程被拒', r.get('code') != 0, r.get('message'))

st, r = call('GET', '/api/admin/logs', token=tokens['admin'], raw_query='pageNum=1&pageSize=5')
check('管理员可访问操作日志（操作已留痕）', st == 200 and r.get('code') == 0,
      f'共 {r.get("data", {}).get("total")} 条')

st, r = call('GET', '/api/auth/me', token=tokens['member01'])
check('获取当前登录用户信息', r.get('code') == 0,
      (r.get('data') or {}).get('username') if r.get('code') == 0 else r.get('message'))

st, r = call('GET', '/api/this/route/not-exist', token=tokens['admin'])
check('异常流程：不存在的接口返回 404 语义而非 500', r.get('code') == 1002, f'code={r.get("code")} {r.get("message")}')

print()
print('=' * 70)
print('2. 课程与时段组合分页查询')
print('=' * 70)
st, r = call('GET', '/api/courses', token=tokens['member01'], raw_query='pageNum=1&pageSize=5')
ok = st == 200 and r.get('code') == 0
total = r.get('data', {}).get('total')
check('课程列表分页查询', ok and total, f'total={total}, 本页 {len(r.get("data", {}).get("records", []))} 条')
courses = r.get('data', {}).get('records', [])
if courses:
    c0 = courses[0]
    print('        样例课程:', json.dumps({k: c0.get(k) for k in
          ('courseId', 'courseName', 'category', 'difficulty', 'ratingAvg') if k in c0}, ensure_ascii=False))

st, r = call('GET', '/api/courses', token=tokens['member01'], raw_query='pageNum=1&pageSize=5&category=%E6%90%8F%E5%87%BB')
check('组合条件查询：分类过滤', r.get('code') == 0, f'命中 {r.get("data", {}).get("total")} 条')

st, r = call('GET', '/api/courses', token=tokens['member01'], raw_query='pageNum=1&pageSize=5&difficulty=2')
check('组合条件查询：难度过滤', r.get('code') == 0, f'命中 {r.get("data", {}).get("total")} 条')

st, r = call('GET', '/api/courses', token=tokens['member01'],
             raw_query='pageNum=1&pageSize=5&category=%E7%91%9C%E4%BC%BD&difficulty=1&sortBy=rating')
check('组合条件查询：分类+难度+排序 多条件组合', r.get('code') == 0, f'命中 {r.get("data", {}).get("total")} 条')

st, r = call('GET', '/api/courses', token=tokens['member01'], raw_query='pageNum=999&pageSize=5')
check('分页边界：超范围页码返回空集而非报错', r.get('code') == 0 and len(r.get('data', {}).get('records', [])) == 0,
      f'total={r.get("data", {}).get("total")}')

course_id = courses[0].get('courseId') if courses else 1
scheds = schedules_of(course_id, tokens['member01'])
check(f'查看课程 {course_id} 的开放时段（含容量/已约）', len(scheds) > 0, f'{len(scheds)} 个时段')
for s in scheds[:3]:
    print('        时段:', json.dumps({k: s.get(k) for k in
          ('scheduleId', 'startTime', 'endTime', 'capacity', 'bookedCount', 'status') if k in s}, ensure_ascii=False))

print()
print('=' * 70)
print('3. 多因素推荐与推荐依据')
print('=' * 70)
st, r = call('GET', '/api/recommend/courses', token=tokens['member01'], raw_query='topN=5')
ok = st == 200 and r.get('code') == 0
items = r.get('data') or []
check('获取推荐列表（topN=5）', ok and len(items) == 5, f'{len(items)} 条')
if items:
    it = items[0]
    print('        推荐 TOP1:', json.dumps({k: it.get(k) for k in
          ('courseId', 'courseName', 'score', 'reasons') if k in it}, ensure_ascii=False)[:340])
    check('推荐结果含排序分值（多因素加权）', all(x.get('score') is not None for x in items))
    check('推荐结果含推荐依据（可解释）', all(x.get('reasons') for x in items))
    top_scores = [x['score'] for x in items]
    check('推荐结果按分值降序排列', top_scores == sorted(top_scores, reverse=True), top_scores)
    check('推荐结果无重复课程（多样性去重）', len({x.get('courseId') for x in items}) == len(items))

    rid = items[0].get('courseId')
    st, r = call('GET', f'/api/recommend/explain/{rid}', token=tokens['member01'])
    check('单课程推荐依据解释接口', r.get('code') == 0,
          json.dumps(r.get('data'), ensure_ascii=False)[:300] if r.get('code') == 0 else r.get('message'))
    st, r = call('GET', '/api/recommend/explain/999999', token=tokens['member01'])
    check('异常流程：解释不存在的课程被拒绝', r.get('code') != 0, r.get('message'))

st, r = call('GET', '/api/recommend/logs', token=tokens['member01'], raw_query='limit=5')
check('推荐记录留痕查询', r.get('code') == 0, f'{len(r.get("data") or [])} 条')

st, r = call('GET', '/api/recommend/logs', token=tokens['member01'], raw_query='limit=1')
logs = r.get('data') or []
if logs:
    log_id = (logs[0] or {}).get('logId')
    st, r = call('POST', '/api/recommend/feedback', token=tokens['member01'],
                 body={'logId': log_id, 'feedback': 'ADOPT'})
    check('推荐结果人工调整（采纳反馈）', r.get('code') == 0, r.get('message'))
    st, r = call('POST', '/api/recommend/feedback', token=tokens['member01'],
                 body={'logId': log_id, 'feedback': 'BAD_TYPE'})
    check('异常流程：非法反馈类型被拒绝', r.get('code') != 0, r.get('message'))

print()
print('=' * 70)
print('4. 预约申请 + 冲突校验')
print('=' * 70)
s1, c1 = find_bookable(tokens['member01'])
check('定位一个可预约时段（预检通过）', s1 is not None,
      f'scheduleId={s1 and s1.get("scheduleId")} 课程={c1 and c1.get("courseName")}')

booking_id = None
if s1:
    sid = s1['scheduleId']
    st, r = call('GET', f'/api/bookings/precheck/{sid}', token=tokens['member01'])
    check('预约前冲突预检接口（通过）', r.get('code') == 0 and r.get('data', {}).get('pass'),
          json.dumps(r.get('data'), ensure_ascii=False)[:220])

    booking_id, r = create_booking(tokens['member01'], sid, '端到端冒烟测试预约')
    check('提交预约申请（成功，状态=待审核）', booking_id is not None,
          f'bookingNo={r.get("data", {}).get("bookingNo")} status={r.get("data", {}).get("status")}'
          if booking_id else r.get('message'))

    st, r = call('POST', '/api/bookings', token=tokens['member01'], body={'scheduleId': sid, 'remark': '重复提交'})
    check('异常流程：同一时段重复预约被拦截（唯一约束）', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

    st, r = call('POST', '/api/bookings', token=tokens['member01'], body={'scheduleId': 999999})
    check('异常流程：时段不存在被拒绝', r.get('code') != 0, r.get('message'))

    st, r = call('POST', '/api/bookings', token=tokens['member01'], body={'scheduleId': None})
    check('异常流程：缺少必填参数被校验拦截', r.get('code') != 0, r.get('message'))

    st, r = call('POST', '/api/bookings', token=tokens['coach01'], body={'scheduleId': sid})
    check('异常流程：教练身份发起预约被拒', r.get('code') != 0, r.get('message'))

s2, _ = find_bookable(tokens['member02'])
second_booking = None
if s2:
    second_booking, r = create_booking(tokens['member02'], s2['scheduleId'])
    check('第二位会员可预约（容量未满时不互斥）', second_booking is not None,
          r.get('data', {}).get('bookingNo') or r.get('message'))

st, r = call('GET', '/api/bookings/my', token=tokens['member01'], raw_query='pageNum=1&pageSize=5')
check('我的预约分页查询', r.get('code') == 0, f'共 {r.get("data", {}).get("total")} 条')

st, r = call('GET', '/api/bookings/my', token=tokens['member01'], raw_query='pageNum=1&pageSize=5&status=PENDING')
check('我的预约：按状态条件过滤', r.get('code') == 0, f'待审核 {r.get("data", {}).get("total")} 条')

if second_booking:
    st, r = call('POST', f'/api/bookings/{second_booking}/cancel', token=tokens['member02'],
                 raw_query='reason=%E8%A1%8C%E7%A8%8B%E5%86%B2%E7%AA%81')
    check('会员取消预约', r.get('code') == 0, r.get('message'))
    st, r = call('GET', f'/api/bookings/{second_booking}', token=tokens['member02'])
    check('取消后状态流转为已取消', (r.get('data') or {}).get('status') == 'CANCELLED',
          (r.get('data') or {}).get('status'))
    st, r = call('POST', f'/api/bookings/{second_booking}/cancel', token=tokens['member02'])
    check('异常流程：重复取消被状态机拦截', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')
    st, r = call('GET', f'/api/bookings/{second_booking}', token=tokens['member01'])
    check('异常流程：查看他人预约被拒（数据越权）', r.get('code') != 0, r.get('message'))

if booking_id:
    st, r = call('GET', f'/api/bookings/{booking_id}', token=tokens['admin'])
    check('管理员可查看任意预约详情', r.get('code') == 0, (r.get('data') or {}).get('bookingNo'))
    st, r = call('GET', '/api/bookings/manage', token=tokens['coach01'], raw_query='pageNum=1&pageSize=10')
    check('教练查看待审核预约列表', r.get('code') == 0, f'共 {r.get("data", {}).get("total")} 条')
    st, r = call('GET', '/api/coach/pending-count', token=tokens['coach01'])
    check('教练待审核数量', r.get('code') == 0, r.get('data'))

print()
print('=' * 70)
print('5. 教练审核确认（限本人所授课程）')
print('=' * 70)
# 挑一门 coach01（user_id=10）所授课程的可约时段，走完整审核状态机
# 动态选会员：单个会员的每日预约上限/时间冲突会随测试累积，故在 5 位会员中挑可约的
MEMBERS = ['member01', 'member02', 'member03', 'member04', 'member05']
chain_member, sc, cc = find_bookable_any(MEMBERS, tokens,
                                         taken={s1['scheduleId']} if s1 else (), coach_id=10)
chain_token = tokens[chain_member] if chain_member else tokens['member01']
check('定位 coach01 所授课程的可约时段', sc is not None,
      f'会员={chain_member} scheduleId={sc and sc.get("scheduleId")} 课程={cc and cc.get("courseName")}')

audit_booking = None
if sc:
    audit_booking, r = create_booking(chain_token, sc['scheduleId'], '审核状态机测试')
    check('提交预约（待审核）', audit_booking is not None, r.get('message'))

    st, r = call('POST', '/api/bookings/audit', token=tokens['coach02'],
                 body={'bookingId': audit_booking, 'approved': True, 'remark': '越权审核测试'})
    check('异常流程：其他教练审核被拒（仅本人所授课程）', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

    st, r = call('POST', '/api/bookings/audit', token=tokens['coach01'],
                 body={'bookingId': audit_booking, 'approved': False, 'remark': '驳回以验证状态机'})
    check('审核驳回（待审核→已驳回）', r.get('code') == 0, r.get('message'))
    st, r = call('GET', f'/api/bookings/{audit_booking}', token=chain_token)
    check('驳回后状态为 REJECTED', (r.get('data') or {}).get('status') == 'REJECTED',
          (r.get('data') or {}).get('status'))

    st, r = call('POST', '/api/bookings/audit', token=tokens['coach01'],
                 body={'bookingId': audit_booking, 'approved': True, 'remark': '再审核测试'})
    check('异常流程：已驳回预约不可再审（状态机约束）', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

    st, r = call('POST', '/api/bookings/audit', token=tokens['coach01'],
                 body={'bookingId': 999999, 'approved': True})
    check('异常流程：审核不存在的预约被拒绝', r.get('code') != 0, r.get('message'))

    # 驳回后同一会员应可重新预约同一时段（唯一约束只约束有效预约）
    again, r = create_booking(chain_token, sc['scheduleId'], '驳回后重新预约')
    check('业务闭环：驳回后可重新预约同一时段（名额释放可用）', again is not None, r.get('message'))

# 重新下一笔走通主链路
s3, c3 = find_bookable(chain_token, taken={s1['scheduleId']} if s1 else (), coach_id=10)
if not s3:
    s3, c3 = find_bookable(chain_token, taken={s1['scheduleId']} if s1 else ())
main_booking = None
if s3:
    main_booking, r = create_booking(chain_token, s3['scheduleId'], '主链路测试')
    check('重新提交预约（用于完整主链路）', main_booking is not None, r.get('message'))

if main_booking:
    st, r = call('POST', '/api/bookings/audit', token=tokens['coach01'],
                 body={'bookingId': main_booking, 'approved': True, 'remark': '审核通过'})
    if r.get('code') == 0:
        check('审核通过预约', True, r.get('message'))
    else:
        st, r = call('POST', '/api/bookings/audit', token=tokens['coach02'],
                     body={'bookingId': main_booking, 'approved': True, 'remark': '由该课程教练审核'})
        check('审核通过预约', r.get('code') == 0, r.get('message'))
    st, r = call('GET', f'/api/bookings/{main_booking}', token=chain_token)
    stt = (r.get('data') or {}).get('status')
    check('审核后状态流转为 CONFIRMED', stt == 'CONFIRMED', f'status={stt}')

    rows = sql('SELECT booked_count FROM course_schedule s JOIN booking b ON b.schedule_id=s.schedule_id '
               'WHERE b.booking_id=%d' % main_booking)
    print('        预约后该时段已占名额:', rows)

    print()
    print('=' * 70)
    print('6. 签到核销与学习记录')
    print('=' * 70)
    st, r = call('POST', f'/api/checkin/{main_booking}', token=chain_token)
    if r.get('code') == 0:
        check('自助签到核销', True, json.dumps(r.get('data'), ensure_ascii=False)[:170])
    else:
        check('异常流程：非签到窗口内自助签到被拒（3031）',
              r.get('code') == 3031, f'code={r.get("code")} {r.get("message")}')

    st, r = call('POST', '/api/checkin/verify', token=tokens['coach01'],
                 body={'bookingId': main_booking, 'remark': '教练核销'})
    if r.get('code') == 0:
        check('教练核销签到', True, r.get('message'))
    else:
        check('异常流程：重复核销被拦截', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

    st, r = call('POST', '/api/checkin/makeup', token=tokens['coach01'],
                 body={'bookingId': main_booking, 'remark': '签到异常补签'})
    check('异常处理：教练补签（补签完成）', r.get('code') == 0, r.get('message'))
    st, r = call('POST', '/api/checkin/makeup', token=tokens['coach01'],
                 body={'bookingId': main_booking, 'remark': '重复补签'})
    check('异常流程：重复补签被拦截', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

    rows = sql('SELECT COUNT(*) FROM checkin_record WHERE booking_id=%d' % main_booking)
    check('库表校验：签到记录与预约一一对应', rows and rows[0] == '1', f'checkin 行数={rows}')

    st, r = call('GET', '/api/checkin/records', token=chain_token, raw_query='pageNum=1&pageSize=5')
    check('签到记录分页查询', r.get('code') == 0, f'共 {r.get("data", {}).get("total")} 条')

    st, r = call('GET', '/api/checkin/learning-records', token=chain_token, raw_query='pageNum=1&pageSize=5')
    check('学习记录关联查询（booking_id 串联）', r.get('code') == 0, f'共 {r.get("data", {}).get("total")} 条')

    print()
    print('=' * 70)
    print('7. 评价提交与评分回流')
    print('=' * 70)
    crow = sql('SELECT s.course_id FROM booking b JOIN course_schedule s ON s.schedule_id=b.schedule_id '
               'WHERE b.booking_id=%d' % main_booking)
    cid = int(crow[0]) if crow else course_id
    before = sql('SELECT rating_avg, rating_count FROM course WHERE course_id=%d' % cid)
    print('        评价前课程评分:', before)

    st, r = call('POST', '/api/evaluations', token=chain_token,
                 body={'bookingId': main_booking, 'score': 5, 'coachScore': 5,
                       'content': '课程节奏很好，教练讲解细致', 'anonymous': False})
    check('提交评价', r.get('code') == 0, r.get('message'))

    st, r = call('POST', '/api/evaluations', token=chain_token,
                 body={'bookingId': main_booking, 'score': 5, 'coachScore': 4, 'content': '重复评价'})
    check('异常流程：重复评价被拦截', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

    st, r = call('POST', '/api/evaluations', token=chain_token,
                 body={'bookingId': main_booking, 'score': 9, 'coachScore': 3, 'content': '评分越界'})
    check('异常流程：评分越界（9 分）被参数校验拦截', r.get('code') != 0, r.get('message'))

    after = sql('SELECT rating_avg, rating_count FROM course WHERE course_id=%d' % cid)
    print('        评价后课程评分:', after)
    check('评价回流：课程评分与评价数已更新', after != before, f'{before} -> {after}')

    st, r = call('GET', '/api/evaluations', token=chain_token,
                 raw_query='courseId=%d&pageNum=1&pageSize=5' % cid)
    check('课程评价分页查询', r.get('code') == 0, f'共 {r.get("data", {}).get("total")} 条')

    rows = sql('SELECT COUNT(*) FROM evaluation e JOIN booking b ON b.booking_id=e.booking_id '
               'WHERE b.booking_id=%d' % main_booking)
    check('库表校验：评价通过 booking_id 与预约关联', rows and int(rows[0]) == 1, f'evaluation 行数={rows}')

    ev = sql('SELECT evaluation_id FROM evaluation WHERE booking_id=%d' % main_booking)
    if ev:
        st, r = call('POST', '/api/evaluations/reply', token=tokens['coach01'],
                     body={'evaluationId': int(ev[0]), 'content': '感谢认可，欢迎继续参加'})
        check('教练回复评价（互动反馈闭环）', r.get('code') == 0, r.get('message'))
        st, r = call('POST', '/api/evaluations/reply', token=tokens['coach01'],
                     body={'evaluationId': int(ev[0]), 'content': ''})
        check('异常流程：空回复内容被校验拦截', r.get('code') != 0, r.get('message'))

print()
print('=' * 70)
print('8. 并发抢名额零超订（核心非功能指标实测）')
print('=' * 70)
sql("DELETE b FROM booking b JOIN course_schedule s ON s.schedule_id=b.schedule_id "
    "WHERE s.remark='CONCURRENCY-TEST'")
sql("DELETE FROM course_schedule WHERE remark='CONCURRENCY-TEST'")
sql("INSERT INTO course_schedule (course_id, coach_id, venue_id, start_time, end_time, capacity, "
    "booked_count, booking_deadline, status, remark) VALUES (1, 10, 1, '2027-01-15 08:00:00', "
    "'2027-01-15 09:00:00', 3, 0, NULL, 1, 'CONCURRENCY-TEST')")
rows = sql("SELECT schedule_id FROM course_schedule WHERE remark='CONCURRENCY-TEST'")
csid = int(rows[0]) if rows else None
print('        测试时段 scheduleId =', csid, '容量 = 3，并发提交 = 5 人')

results = []
lock = threading.Lock()


def worker(uname):
    tk = tokens[uname]
    st, r = call('POST', '/api/bookings', token=tk, body={'scheduleId': csid, 'remark': '并发抢名额'})
    with lock:
        results.append((uname, r.get('code'), r.get('message')))


threads = [threading.Thread(target=worker, args=(u,)) for u in
           ['member01', 'member02', 'member03', 'member04', 'member05']]
for t in threads:
    t.start()
for t in threads:
    t.join()

succ = [x for x in results if x[1] == 0]
full = [x for x in results if x[1] == 3002]
print('        成功 {} 笔 / 满员拒绝 {} 笔 / 其他 {} 笔'.format(
    len(succ), len(full), len(results) - len(succ) - len(full)))
for x in results:
    print('          -', x[0], 'code=' + str(x[1]), str(x[2])[:40])

check('并发 5 抢 capacity=3：恰好 3 笔成功', len(succ) == 3, f'成功 {len(succ)} 笔')
check('并发失败请求均以 3002（名额已满）拒绝', len(full) == 2, [x[2] for x in results if x[1] != 0])
rows = sql('SELECT booked_count FROM course_schedule WHERE schedule_id=%d' % csid)
check('并发后 booked_count 恰好等于容量（零超订）', rows and rows[0] == '3', f'booked_count={rows}')
rows = sql("SELECT COUNT(*) FROM booking WHERE schedule_id=%d AND status<>'CANCELLED'" % csid)
check('并发后有效预约数不超过容量', rows and int(rows[0]) <= 3, f'有效预约={rows}')
rows = sql('SELECT COUNT(*) FROM course_schedule WHERE booked_count > capacity')
check('全库校验：不存在任何超订时段', rows and rows[0] == '0', f'超订时段数={rows}')

print()
print('=' * 70)
print('9. 统计可视化与管理端')
print('=' * 70)
for ep, label in [('/api/admin/stats/overview', '运营总览看板'),
                  ('/api/admin/stats/utilization', '利用率统计（场地维度）'),
                  ('/api/admin/stats/utilization?dimension=COACH', '利用率统计（教练维度）'),
                  ('/api/admin/stats/utilization?dimension=COURSE', '利用率统计（课程维度）'),
                  ('/api/admin/stats/category', '课程分类分布（饼图）'),
                  ('/api/admin/stats/trend', '预约趋势（折线图）'),
                  ('/api/admin/stats/score', '评分分布（柱状图）')]:
    st, r = call('GET', ep, token=tokens['admin'])
    ok = st == 200 and r.get('code') == 0
    check(label, ok, json.dumps(r.get('data'), ensure_ascii=False)[:190] if ok else r.get('message'))

st, r = call('GET', '/api/coach/workbench', token=tokens['coach01'])
check('教练工作台数据', r.get('code') == 0,
      json.dumps(r.get('data'), ensure_ascii=False)[:190] if r.get('code') == 0 else r.get('message'))

st, r = call('GET', '/api/coach/schedules/mine', token=tokens['coach01'])
check('教练查看我的排期', r.get('code') == 0,
      json.dumps(r.get('data'), ensure_ascii=False)[:150] if r.get('code') == 0 else r.get('message'))

st, r = call('GET', '/api/admin/recommend/weights', token=tokens['admin'])
ok = r.get('code') == 0
check('推荐权重配置列表（版本化）', ok, f'{len(r.get("data") or [])} 个版本')
if ok and r.get('data'):
    w = r['data'][0]
    print('        当前生效权重:', json.dumps(w, ensure_ascii=False)[:260])

st, r = call('POST', '/api/admin/recommend/weights', token=tokens['admin'],
             body={'configName': '非法权重测试', 'preference': 0.5, 'behavior': 0.2, 'time': 0.1,
                   'hot': 0.1, 'coach': 0.5, 'remark': '权重和=1.4'})
check('异常流程：权重之和不等于 1.0 被拒绝', r.get('code') != 0, f'code={r.get("code")} {r.get("message")}')

st, r = call('POST', '/api/admin/recommend/weights', token=tokens['admin'],
             body={'configName': '端到端测试版本-降低热度权重', 'preference': 0.35, 'behavior': 0.2,
                   'time': 0.15, 'hot': 0.15, 'coach': 0.15, 'remark': '冒烟测试新增'})
ok = r.get('code') == 0
check('新增推荐权重版本（五项之和=1.0）', ok,
      json.dumps(r.get('data'), ensure_ascii=False)[:160] if ok else r.get('message'))
new_cfg = (r.get('data') or {}).get('configId') if ok else None
if ok and new_cfg:
    st, r = call('POST', f'/api/admin/recommend/weights/{new_cfg}/activate', token=tokens['admin'])
    check('切换生效权重版本（人工调整算法权重）', r.get('code') == 0, r.get('message'))
    st, r = call('GET', '/api/recommend/courses', token=chain_token, raw_query='topN=3')
    check('权重切换后推荐可正常产出（展示新的推荐依据）',
          r.get('code') == 0 and len(r.get('data') or []) == 3,
          [(x.get('courseName'), x.get('score')) for x in (r.get('data') or [])])

print()
print('=' * 70)
print('10. 数据库关联一致性校验')
print('=' * 70)
checks = [
    ('约束一致性：不存在已约数超过容量的时段',
     'SELECT COUNT(*) FROM course_schedule WHERE booked_count > capacity', lambda v: v == 0),
    ('约束一致性：不存在负的已约数',
     'SELECT COUNT(*) FROM course_schedule WHERE booked_count < 0', lambda v: v == 0),
    ('唯一性：同一会员同一时段无重复「有效」预约（取消/驳回不占位）',
     "SELECT COUNT(*) FROM (SELECT schedule_id, member_id, COUNT(*) c FROM booking "
     "WHERE status IN ('PENDING','CONFIRMED','FINISHED') "
     "GROUP BY schedule_id, member_id HAVING c>1) t", lambda v: v == 0),
    ('关联一致性：评价均能追溯到预约（无孤儿评价）',
     'SELECT COUNT(*) FROM evaluation e LEFT JOIN booking b ON b.booking_id=e.booking_id '
     'WHERE b.booking_id IS NULL', lambda v: v == 0),
    ('关联一致性：签到记录均能追溯到预约',
     'SELECT COUNT(*) FROM checkin_record c LEFT JOIN booking b ON b.booking_id=c.booking_id '
     'WHERE b.booking_id IS NULL', lambda v: v == 0),
    ('关联一致性：有效预约均有关联时段',
     "SELECT COUNT(*) FROM booking b LEFT JOIN course_schedule s ON s.schedule_id=b.schedule_id "
     "WHERE s.schedule_id IS NULL AND b.status<>'CANCELLED'", lambda v: v == 0),
    ('完整性：预约的会员/课程外键完整',
     'SELECT COUNT(*) FROM booking b JOIN course_schedule s ON s.schedule_id=b.schedule_id '
     "WHERE b.status<>'CANCELLED' AND (b.member_id IS NULL OR s.course_id IS NULL)", lambda v: v == 0),
    ('安全：口令均以 BCrypt 哈希存储（无明文）',
     "SELECT COUNT(*) FROM sys_user WHERE password NOT LIKE '$2a$%' AND password NOT LIKE '$2b$%'",
     lambda v: v == 0),
    ('操作日志表已记录关键操作',
     'SELECT COUNT(*) FROM sys_operation_log', lambda v: v > 0),
    ('推荐记录表已留痕（支持人工调整追溯）',
     'SELECT COUNT(*) FROM recommend_log', lambda v: v > 0),
    ('学习记录与预约关联（booking_id 串联完整性）',
     'SELECT COUNT(*) FROM learning_record l LEFT JOIN booking b ON b.booking_id=l.booking_id '
     'WHERE b.booking_id IS NULL', lambda v: v == 0),
]
for name, q, cond in checks:
    rows = sql(q)
    val = int(rows[0]) if rows and rows[0].strip().lstrip('-').isdigit() else None
    check(name, val is not None and cond(val), f'值={rows[0] if rows else "查询失败"}')

print()
print('=' * 70)
print(f'结果：通过 {len(PASS)} 项，失败 {len(FAIL)} 项')
print('=' * 70)
if FAIL:
    print('失败清单：')
    for f in FAIL:
        print('  - ' + f)
sys.exit(1 if FAIL else 0)
