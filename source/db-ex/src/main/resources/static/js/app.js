/* ============================================================================
   学生教务管理系统 · 前端逻辑
   纯原生 JS，无框架依赖。负责：页面路由、API 调用、渲染、CRUD、动效。
   ============================================================================ */

const $  = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

/* ---------------------------- API 封装 ---------------------------- */
async function api(url, options = {}) {
    const opt = { headers: { 'Content-Type': 'application/json' }, ...options };
    if (opt.body && typeof opt.body !== 'string') opt.body = JSON.stringify(opt.body);
    const res = await fetch(url, opt);
    let json;
    try { json = await res.json(); } catch { throw new Error(`HTTP ${res.status}`); }
    if (json.code !== 0) {
        const detail = json.errors ? Object.values(json.errors).join('；') : '';
        throw new Error(json.message + (detail ? `（${detail}）` : ''));
    }
    return json.data;
}

/* ---------------------------- Toast ---------------------------- */
function toast(msg, type = 'ok', ms = 3000) {
    const el = document.createElement('div');
    el.className = `toast ${type}`;
    const icon = type === 'ok' ? '✓' : type === 'err' ? '✕' : '!';
    el.innerHTML = `<strong style="flex-shrink:0">${icon}</strong><span>${escapeHtml(msg)}</span>`;
    $('#toastRoot').appendChild(el);
    setTimeout(() => {
        el.classList.add('hide');
        setTimeout(() => el.remove(), 260);
    }, ms);
}

const escapeHtml = (s) => String(s ?? '').replace(/[&<>"']/g, c =>
    ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/* ---------------------------- 数字滚动动画 ---------------------------- */
function animateNumber(el, to, duration = 900) {
    const target = Number(to) || 0;
    const start = performance.now();
    const from = 0;
    function tick(now) {
        const p = Math.min(1, (now - start) / duration);
        const eased = 1 - Math.pow(1 - p, 3);
        const val = from + (target - from) * eased;
        el.textContent = Number.isInteger(target) ? Math.round(val) : val.toFixed(1);
        if (p < 1) requestAnimationFrame(tick);
    }
    requestAnimationFrame(tick);
}

/* ---------------------------- 页面路由 ---------------------------- */
const PAGE_META = {
    dashboard:   { title: '仪表盘',       sub: '教务数据总览' },
    students:    { title: '学生管理',     sub: 'Student 表 · 增删改查' },
    courses:     { title: '课程管理',     sub: 'Course 表 · 自引用外键（先修课）' },
    enrollments: { title: '选课管理',     sub: 'SC 表 · 复合主键与成绩录入' },
    stats:       { title: '统计分析',     sub: '聚合查询与分组统计' },
    sql:         { title: 'SQL 练习',     sub: '30 条练习语句 · 在线执行' },
    security:    { title: '数据库安全',   sub: 'SQL 注入防护与完整性约束' }
};

const LOADERS = {
    dashboard: loadDashboard,
    students: loadStudents,
    courses: loadCourses,
    enrollments: loadEnrollments,
    stats: loadStats,
    sql: loadSqlPractices,
    security: loadSecurity
};

let currentPage = 'dashboard';

function switchPage(page) {
    if (!PAGE_META[page]) return;
    currentPage = page;

    $$('.nav-item').forEach(b => b.classList.toggle('active', b.dataset.page === page));
    $$('.page').forEach(p => p.classList.toggle('active', p.id === `page-${page}`));

    $('#pageTitle').textContent = PAGE_META[page].title;
    $('#pageSub').textContent = PAGE_META[page].sub;

    LOADERS[page]?.();
}

/* ---------------------------- 模态框 ---------------------------- */
let modalOkHandler = null;

function openModal(title, bodyHtml, onOk, okText = '确定') {
    $('#modalTitle').textContent = title;
    $('#modalBody').innerHTML = bodyHtml;
    $('#modalOk').textContent = okText;
    modalOkHandler = onOk;
    $('#modalMask').classList.add('show');
}

function closeModal() {
    $('#modalMask').classList.remove('show');
    modalOkHandler = null;
}

/* ============================ 仪表盘 ============================ */
async function loadDashboard() {
    try {
        const [sum, depts, dist, top] = await Promise.all([
            api('/api/stats/summary'),
            api('/api/stats/by-dept'),
            api('/api/stats/grade-distribution'),
            api('/api/stats/top-students?limit=8')
        ]);

        // 统计卡片
        const cards = [
            { label: '学生总数', value: sum.studentCount, unit: '人' },
            { label: '课程总数', value: sum.courseCount, unit: '门' },
            { label: '选课记录', value: sum.enrollCount, unit: '条' },
            { label: '平均成绩', value: sum.avgGrade, unit: '分', accent: false },
            { label: '院系数量', value: sum.deptCount, unit: '个' },
            { label: '待录入成绩', value: sum.ungradedCount, unit: '条', accent: true }
        ];
        const grid = $('#statGrid');
        grid.innerHTML = cards.map((c, i) => `
            <div class="stat-card${c.accent ? ' accent' : ''}" style="animation-delay:${i * 55}ms">
                <div class="label">${c.label}</div>
                <div class="value" data-num="${c.value}">0</div>
                <span class="unit">${c.unit}</span>
            </div>`).join('');
        $$('#statGrid .value').forEach(el => animateNumber(el, el.dataset.num));

        // 院系条形图
        renderBars($('#deptBars'), depts.map(d => ({
            label: d.dept, value: d.stuCount, suffix: ' 人'
        })));

        // 成绩分布条形图
        const distOrder = ['90-100', '80-89', '70-79', '60-69', '60以下'];
        const distMap = Object.fromEntries(dist.map(d => [d.band, d.cnt]));
        renderBars($('#gradeBars'), distOrder.map(b => ({
            label: b, value: distMap[b] || 0, suffix: ' 人',
            cls: b === '60以下' ? 'danger' : (b === '90-100' ? 'accent' : '')
        })));

        // Top 学生
        renderTable($('#topTable'),
            ['学号', '姓名', '院系', '平均分', '门数'],
            top.map(t => [
                `<span class="mono">${escapeHtml(t.sno)}</span>`,
                escapeHtml(t.sname),
                escapeHtml(t.sdept),
                `<span class="badge ${t.avgGrade >= 85 ? 'badge-ok' : 'badge-mute'}">${t.avgGrade}</span>`,
                t.courseCount
            ]));
    } catch (e) {
        toast(e.message, 'err');
    }
}

function renderBars(container, items) {
    if (!items.length) {
        container.innerHTML = '<div class="empty">暂无数据</div>';
        return;
    }
    const max = Math.max(...items.map(i => Number(i.value) || 0), 1);
    container.innerHTML = items.map(i => `
        <div class="bar-row">
            <div class="bar-label" title="${escapeHtml(i.label)}">${escapeHtml(i.label)}</div>
            <div class="bar-track"><div class="bar-fill ${i.cls || ''}" data-w="${(Number(i.value) || 0) / max * 100}"></div></div>
            <div class="bar-value">${i.value}${i.suffix || ''}</div>
        </div>`).join('');
    // 下一帧再设置宽度，触发过渡动画
    requestAnimationFrame(() => {
        $$('.bar-fill', container).forEach(el => { el.style.width = el.dataset.w + '%'; });
    });
}

function renderTable(table, headers, rows) {
    if (!rows.length) {
        table.innerHTML = `<tbody><tr><td><div class="empty">没有符合条件的数据</div></td></tr></tbody>`;
        return;
    }
    table.innerHTML = `
        <thead><tr>${headers.map(h => `<th>${h}</th>`).join('')}</tr></thead>
        <tbody>${rows.map((r, i) =>
            `<tr style="animation-delay:${Math.min(i * 25, 400)}ms">${r.map(c => `<td>${c}</td>`).join('')}</tr>`
        ).join('')}</tbody>`;
}

/* ============================ 学生管理 ============================ */
async function loadStudents() {
    try {
        const depts = await api('/api/students/depts');
        const sel = $('#stuDept');
        const cur = sel.value;
        sel.innerHTML = '<option value="">全部院系</option>' +
            depts.map(d => `<option value="${escapeHtml(d)}">${escapeHtml(d)}</option>`).join('');
        sel.value = cur;

        const kw = $('#stuKeyword').value.trim();
        const dept = sel.value;
        const list = await api(`/api/students?keyword=${encodeURIComponent(kw)}&dept=${encodeURIComponent(dept)}`);

        renderTable($('#stuTable'),
            ['学号', '姓名', '性别', '年龄', '院系', '选课数', '操作'],
            list.map(s => [
                `<span class="mono">${escapeHtml(s.sno)}</span>`,
                escapeHtml(s.sname),
                s.ssex === '男' ? '<span class="badge badge-mute">男</span>' : '<span class="badge badge-warn">女</span>',
                s.sage ?? '-',
                escapeHtml(s.sdept),
                s.courseCount ?? 0,
                `<button class="btn btn-ghost btn-sm" onclick="editStudent('${escapeHtml(s.sno)}')">编辑</button>
                 <button class="btn btn-danger btn-sm" onclick="delStudent('${escapeHtml(s.sno)}','${escapeHtml(s.sname)}')">删除</button>`
            ]));
    } catch (e) {
        toast(e.message, 'err');
    }
}

function studentForm(s = {}) {
    return `
        <div class="form-row">
            <label>学号<span class="req">*</span></label>
            <input id="f_sno" value="${escapeHtml(s.sno || '')}" ${s.sno ? 'readonly style="background:#f5f5f4"' : ''} maxlength="8" placeholder="8 位以内字母或数字">
            <span class="hint">主键，创建后不可修改</span>
        </div>
        <div class="form-row">
            <label>姓名<span class="req">*</span></label>
            <input id="f_sname" value="${escapeHtml(s.sname || '')}" maxlength="20" placeholder="姓名（唯一约束）">
        </div>
        <div class="form-row">
            <label>性别</label>
            <select id="f_ssex">
                <option value="男" ${s.ssex === '男' ? 'selected' : ''}>男</option>
                <option value="女" ${s.ssex === '女' ? 'selected' : ''}>女</option>
            </select>
        </div>
        <div class="form-row">
            <label>年龄</label>
            <input id="f_sage" type="number" value="${s.sage ?? ''}" placeholder="15 - 60">
            <span class="hint">CHECK 约束：15 ≤ 年龄 ≤ 60</span>
        </div>
        <div class="form-row">
            <label>院系<span class="req">*</span></label>
            <input id="f_sdept" value="${escapeHtml(s.sdept || '')}" maxlength="20" placeholder="如：计算机学院">
        </div>`;
}

function addStudent() {
    openModal('新增学生', studentForm(), async () => {
        const body = {
            sno: $('#f_sno').value.trim(),
            sname: $('#f_sname').value.trim(),
            ssex: $('#f_ssex').value,
            sage: $('#f_sage').value ? Number($('#f_sage').value) : null,
            sdept: $('#f_sdept').value.trim()
        };
        await api('/api/students', { method: 'POST', body });
        toast('新增成功');
        closeModal();
        loadStudents();
    });
}

async function editStudent(sno) {
    try {
        const s = await api(`/api/students/${encodeURIComponent(sno)}`);
        openModal('编辑学生', studentForm(s), async () => {
            const body = {
                sname: $('#f_sname').value.trim(),
                ssex: $('#f_ssex').value,
                sage: $('#f_sage').value ? Number($('#f_sage').value) : null,
                sdept: $('#f_sdept').value.trim()
            };
            await api(`/api/students/${encodeURIComponent(sno)}`, { method: 'PUT', body });
            toast('修改成功');
            closeModal();
            loadStudents();
        });
    } catch (e) { toast(e.message, 'err'); }
}

async function delStudent(sno, name) {
    openModal('确认删除', `
        <p class="muted">确定要删除学生 <strong>${escapeHtml(name)}</strong>（${escapeHtml(sno)}）吗？</p>
        <p class="muted" style="margin-top:10px">SC 表对该表有外键且设置了
        <code>ON DELETE CASCADE</code>，其选课记录会被级联删除。</p>`,
        async () => {
            const msg = await api(`/api/students/${encodeURIComponent(sno)}`, { method: 'DELETE' });
            toast(msg || '已删除');
            closeModal();
            loadStudents();
        }, '确认删除');
}

/* ============================ 课程管理 ============================ */
async function loadCourses() {
    try {
        const kw = $('#crsKeyword').value.trim();
        const list = await api(`/api/courses?keyword=${encodeURIComponent(kw)}`);
        renderTable($('#crsTable'),
            ['课程号', '课程名', '学分', '先修课', '选课人数', '操作'],
            list.map(c => [
                `<span class="mono">${escapeHtml(c.cno)}</span>`,
                escapeHtml(c.cname),
                c.ccredit ?? '-',
                c.cpname ? `${escapeHtml(c.cpname)} <span class="mono" style="color:var(--muted)">(${escapeHtml(c.cpno)})</span>` : '<span class="badge badge-mute">无</span>',
                c.studentCount ?? 0,
                `<button class="btn btn-ghost btn-sm" onclick="editCourse('${escapeHtml(c.cno)}')">编辑</button>
                 <button class="btn btn-danger btn-sm" onclick="delCourse('${escapeHtml(c.cno)}','${escapeHtml(c.cname)}')">删除</button>`
            ]));
    } catch (e) { toast(e.message, 'err'); }
}

function courseForm(c = {}, allCourses = []) {
    const opts = allCourses.filter(x => x.cno !== c.cno)
        .map(x => `<option value="${escapeHtml(x.cno)}" ${c.cpno === x.cno ? 'selected' : ''}>${escapeHtml(x.cno)} · ${escapeHtml(x.cname)}</option>`).join('');
    return `
        <div class="form-row">
            <label>课程号<span class="req">*</span></label>
            <input id="f_cno" value="${escapeHtml(c.cno || '')}" ${c.cno ? 'readonly style="background:#f5f5f4"' : ''} maxlength="5" placeholder="5 位以内，如 C31">
        </div>
        <div class="form-row">
            <label>课程名<span class="req">*</span></label>
            <input id="f_cname" value="${escapeHtml(c.cname || '')}" maxlength="40" placeholder="课程名称">
        </div>
        <div class="form-row">
            <label>学分</label>
            <input id="f_ccredit" type="number" value="${c.ccredit ?? ''}" placeholder="1 - 10">
            <span class="hint">CHECK 约束：1 ≤ 学分 ≤ 10</span>
        </div>
        <div class="form-row">
            <label>先修课程</label>
            <select id="f_cpno">
                <option value="">无先修课</option>${opts}
            </select>
            <span class="hint">自引用外键：先修课必须是已有课程，且不能指向自身</span>
        </div>`;
}

async function addCourse() {
    try {
        const all = await api('/api/courses?keyword=');
        openModal('新增课程', courseForm({}, all), async () => {
            const body = {
                cno: $('#f_cno').value.trim(),
                cname: $('#f_cname').value.trim(),
                ccredit: $('#f_ccredit').value ? Number($('#f_ccredit').value) : null,
                cpno: $('#f_cpno').value || null
            };
            await api('/api/courses', { method: 'POST', body });
            toast('新增成功');
            closeModal();
            loadCourses();
        });
    } catch (e) { toast(e.message, 'err'); }
}

async function editCourse(cno) {
    try {
        const [all, list] = await Promise.all([api('/api/courses?keyword='), api(`/api/courses?keyword=${encodeURIComponent(cno)}`)]);
        const c = list.find(x => x.cno === cno) || {};
        openModal('编辑课程', courseForm(c, all), async () => {
            const body = {
                cname: $('#f_cname').value.trim(),
                ccredit: $('#f_ccredit').value ? Number($('#f_ccredit').value) : null,
                cpno: $('#f_cpno').value || null
            };
            await api(`/api/courses/${encodeURIComponent(cno)}`, { method: 'PUT', body });
            toast('修改成功');
            closeModal();
            loadCourses();
        });
    } catch (e) { toast(e.message, 'err'); }
}

async function delCourse(cno, cname) {
    openModal('确认删除', `
        <p class="muted">确定要删除课程 <strong>${escapeHtml(cname)}</strong>（${escapeHtml(cno)}）吗？</p>
        <p class="muted" style="margin-top:10px">若该课程被其它课程当作先修课引用，数据库外键会阻止删除。</p>`,
        async () => {
            const msg = await api(`/api/courses/${encodeURIComponent(cno)}`, { method: 'DELETE' });
            toast(msg || '已删除');
            closeModal();
            loadCourses();
        }, '确认删除');
}

/* ============================ 选课管理 ============================ */
async function loadEnrollments() {
    try {
        const courses = await api('/api/courses/simple');
        const sel = $('#enrCourse');
        const cur = sel.value;
        sel.innerHTML = '<option value="">全部课程</option>' +
            courses.map(c => `<option value="${escapeHtml(c.cno)}">${escapeHtml(c.cno)} · ${escapeHtml(c.cname)}</option>`).join('');
        sel.value = cur;

        const kw = $('#enrKeyword').value.trim();
        const cno = sel.value;
        const only = $('#enrUngraded').checked;
        const list = await api(`/api/enrollments?keyword=${encodeURIComponent(kw)}&cno=${encodeURIComponent(cno)}&onlyUngraded=${only}`);

        renderTable($('#enrTable'),
            ['学号', '姓名', '院系', '课程', '学分', '成绩', '操作'],
            list.map(e => {
                const g = e.grade;
                const color = g == null ? 'var(--muted)' : g >= 85 ? 'var(--primary)' : g >= 60 ? 'var(--accent)' : 'var(--danger)';
                const gradeHtml = g == null
                    ? '<span class="badge badge-mute">未录入</span>'
                    : `<div class="grade-cell"><span class="badge ${g >= 60 ? 'badge-ok' : 'badge-dan'}">${g}</span>
                       <span class="grade-bar"><i style="width:${g}%;background:${color}"></i></span></div>`;
                return [
                    `<span class="mono">${escapeHtml(e.sno)}</span>`,
                    escapeHtml(e.sname),
                    escapeHtml(e.sdept),
                    escapeHtml(e.cname),
                    e.ccredit ?? '-',
                    gradeHtml,
                    `<button class="btn btn-ghost btn-sm" onclick="editGrade('${escapeHtml(e.sno)}','${escapeHtml(e.cno)}',${g == null ? 'null' : g})">录成绩</button>
                     <button class="btn btn-danger btn-sm" onclick="delEnrollment('${escapeHtml(e.sno)}','${escapeHtml(e.cno)}')">退课</button>`
                ];
            }));
    } catch (e) { toast(e.message, 'err'); }
}

async function addEnrollment() {
    try {
        const [students, courses] = await Promise.all([
            api('/api/students?keyword='), api('/api/courses/simple')
        ]);
        const stuOpts = students.map(s =>
            `<option value="${escapeHtml(s.sno)}">${escapeHtml(s.sno)} · ${escapeHtml(s.sname)}</option>`).join('');
        const crsOpts = courses.map(c =>
            `<option value="${escapeHtml(c.cno)}">${escapeHtml(c.cno)} · ${escapeHtml(c.cname)}</option>`).join('');

        openModal('选课', `
            <div class="form-row">
                <label>学生<span class="req">*</span></label>
                <select id="f_esno">${stuOpts}</select>
            </div>
            <div class="form-row">
                <label>课程<span class="req">*</span></label>
                <select id="f_ecno">${crsOpts}</select>
            </div>
            <div class="form-row">
                <label>成绩（可留空）</label>
                <input id="f_egrade" type="number" placeholder="0 - 100，留空表示未录入">
                <span class="hint">CHECK 约束：0 ≤ 成绩 ≤ 100</span>
            </div>`, async () => {
            await api('/api/enrollments', {
                method: 'POST',
                body: {
                    sno: $('#f_esno').value,
                    cno: $('#f_ecno').value,
                    grade: $('#f_egrade').value ? Number($('#f_egrade').value) : null
                }
            });
            toast('选课成功');
            closeModal();
            loadEnrollments();
        });
    } catch (e) { toast(e.message, 'err'); }
}

function editGrade(sno, cno, grade) {
    openModal('录入 / 修改成绩', `
        <div class="form-row">
            <label>选课记录</label>
            <input value="${escapeHtml(sno)} / ${escapeHtml(cno)}" readonly style="background:#f5f5f4">
        </div>
        <div class="form-row">
            <label>成绩</label>
            <input id="f_grade" type="number" value="${grade ?? ''}" placeholder="0 - 100">
            <span class="hint">CHECK 约束：0 ≤ 成绩 ≤ 100</span>
        </div>`, async () => {
        const v = $('#f_grade').value;
        await api(`/api/enrollments/${encodeURIComponent(sno)}/${encodeURIComponent(cno)}`, {
            method: 'PUT', body: { grade: v ? Number(v) : null }
        });
        toast('成绩已更新');
        closeModal();
        loadEnrollments();
    });
}

async function delEnrollment(sno, cno) {
    openModal('确认退课', `<p class="muted">确定要删除选课记录 <strong>${escapeHtml(sno)}</strong> / <strong>${escapeHtml(cno)}</strong> 吗？</p>`,
        async () => {
            await api(`/api/enrollments/${encodeURIComponent(sno)}/${encodeURIComponent(cno)}`, { method: 'DELETE' });
            toast('已退课');
            closeModal();
            loadEnrollments();
        }, '确认退课');
}

/* ============================ 统计分析 ============================ */
async function loadStats() {
    try {
        const [dept, course] = await Promise.all([
            api('/api/stats/by-dept'), api('/api/stats/by-course')
        ]);
        renderTable($('#deptTable'),
            ['院系', '学生人数', '平均分'],
            dept.map(d => [
                escapeHtml(d.dept),
                `<span class="badge badge-mute">${d.stuCount}</span>`,
                d.avgGrade == null ? '<span class="badge badge-mute">无成绩</span>'
                    : `<span class="badge ${d.avgGrade >= 80 ? 'badge-ok' : 'badge-warn'}">${d.avgGrade}</span>`
            ]));

        renderTable($('#courseStatTable'),
            ['课程号', '课程名', '选课人数', '平均分', '最高分', '最低分'],
            course.map(c => [
                `<span class="mono">${escapeHtml(c.cno)}</span>`,
                escapeHtml(c.cname),
                `<span class="badge badge-mute">${c.stuCount}</span>`,
                c.avgGrade == null ? '-' : c.avgGrade,
                c.maxGrade == null ? '-' : c.maxGrade,
                c.minGrade == null ? '-' : c.minGrade
            ]));
    } catch (e) { toast(e.message, 'err'); }
}

/* ============================ SQL 练习 ============================ */
let sqlPractices = [];
let activeSqlId = null;

async function loadSqlPractices() {
    try {
        if (!sqlPractices.length) {
            sqlPractices = await api('/api/sql/practices');
        }
        const list = $('#sqlList');
        list.innerHTML = sqlPractices.map(p => `
            <div class="sql-item" data-id="${p.id}" onclick="pickSql(${p.id})">
                <div class="no">第 ${p.id} 题 · ${escapeHtml(p.category)}</div>
                <div class="tt">${escapeHtml(p.title)}</div>
            </div>`).join('');
        if (activeSqlId == null) pickSql(1);
    } catch (e) { toast(e.message, 'err'); }
}

function pickSql(id) {
    const p = sqlPractices.find(x => x.id === id);
    if (!p) return;
    activeSqlId = id;
    $$('.sql-item').forEach(el => el.classList.toggle('active', Number(el.dataset.id) === id));
    $('#sqlTitle').textContent = `第 ${p.id} 题 · ${p.title}`;
    $('#sqlCategory').textContent = p.category;
    $('#sqlEditor').value = p.sql;
    $('#sqlResult').innerHTML = '<div class="empty">执行结果将显示在这里</div>';
}

async function runSql() {
    const sql = $('#sqlEditor').value.trim();
    if (!sql) { toast('SQL 不能为空', 'warn'); return; }
    const box = $('#sqlResult');
    box.innerHTML = '<div class="empty">执行中…</div>';
    try {
        const data = await api('/api/sql/execute', { method: 'POST', body: { sql } });
        if (data.type === 'query') {
            const rows = data.rows || [];
            if (!rows.length) {
                box.innerHTML = `<div class="empty">查询成功，返回 0 行（${data.elapsedMs} ms）</div>`;
                return;
            }
            const cols = Object.keys(rows[0]);
            box.innerHTML = `
                <div style="padding:8px 12px;font-size:11.5px;color:var(--muted);border-bottom:1px solid var(--line)">
                    返回 <strong>${data.rowCount}</strong> 行 · 耗时 ${data.elapsedMs} ms${data.truncated ? '（仅显示前 300 行）' : ''}
                </div>
                <table>
                    <thead><tr>${cols.map(c => `<th>${escapeHtml(c)}</th>`).join('')}</tr></thead>
                    <tbody>${rows.map(r => `<tr>${cols.map(c =>
                        `<td>${r[c] == null ? '<span style="color:var(--muted)">NULL</span>' : escapeHtml(r[c])}</td>`).join('')}</tr>`).join('')}</tbody>
                </table>`;
        } else {
            box.innerHTML = `<div class="empty">执行成功，影响 <strong>${data.affectedRows}</strong> 行 · 耗时 ${data.elapsedMs} ms
                <div style="margin-top:8px;font-size:12px">提示：这是写操作，如需回到原状态请手动恢复或重新执行建库脚本</div></div>`;
        }
    } catch (e) {
        box.innerHTML = `<div class="empty" style="color:var(--danger)">${escapeHtml(e.message)}</div>`;
    }
}

/* ============================ 数据库安全 ============================ */
async function loadSecurity() {
    try {
        const data = await api('/api/security/constraints');
        renderTable($('#constraintTable'),
            ['表名', '约束名', '约束类型', '涉及列', '引用'],
            (data.constraints || []).map(c => [
                escapeHtml(c.tableName),
                `<span class="mono">${escapeHtml(c.constraintName)}</span>`,
                `<span class="badge ${c.constraintType === 'PRIMARY KEY' ? 'badge-ok'
                    : c.constraintType === 'FOREIGN KEY' ? 'badge-warn' : 'badge-mute'}">${escapeHtml(c.constraintType)}</span>`,
                escapeHtml(c.columns || '-'),
                c.refTable ? `${escapeHtml(c.refTable)}.${escapeHtml(c.refColumn)}` : '-'
            ]));

        renderTable($('#indexTable'),
            ['表名', '索引名', '列', '类型'],
            (data.indexes || []).map(i => [
                escapeHtml(i.tableName),
                `<span class="mono">${escapeHtml(i.indexName)}</span>`,
                escapeHtml(i.columns),
                `<span class="badge ${i.uniqueness === '唯一' ? 'badge-ok' : 'badge-mute'}">${escapeHtml(i.uniqueness)}</span>`
            ]));
    } catch (e) { toast(e.message, 'err'); }
}

async function runInjectionDemo() {
    const input = $('#injInput').value;
    const box = $('#injResult');
    box.innerHTML = '<div class="empty">执行中…</div>';
    try {
        const d = await api(`/api/security/injection-demo?input=${encodeURIComponent(input)}`);
        const u = d.unsafeConcat, s = d.safePrepared;
        box.innerHTML = `
            <div class="inj-card danger">
                <h4>✕ 字符串拼接（危险）</h4>
                <div class="sqltext">${escapeHtml(u.sql)}</div>
                <div class="verdict" style="color:var(--danger)">
                    ${u.error ? '执行报错：' + escapeHtml(u.error) : `返回 ${u.rowCount} 行${u.vulnerable ? ' · 注入成功，WHERE 条件被绕过' : ''}`}
                </div>
            </div>
            <div class="inj-card safe">
                <h4>✓ 参数化查询（安全）</h4>
                <div class="sqltext">${escapeHtml(s.sql)}</div>
                <div class="verdict" style="color:var(--primary)">
                    ${s.error ? '执行报错：' + escapeHtml(s.error) : `返回 ${s.rowCount} 行 · 输入被当作纯字符串，未被解析为 SQL`}
                </div>
            </div>`;
    } catch (e) {
        box.innerHTML = `<div class="empty" style="color:var(--danger)">${escapeHtml(e.message)}</div>`;
    }
}

/* ============================ 事件绑定与启动 ============================ */
function bindEvents() {
    $('#nav').addEventListener('click', e => {
        const btn = e.target.closest('.nav-item');
        if (btn) switchPage(btn.dataset.page);
    });

    $('#btnRefresh').onclick = () => { LOADERS[currentPage]?.(); toast('已刷新'); };

    // 学生
    $('#btnStuSearch').onclick = loadStudents;
    $('#btnStuAdd').onclick = addStudent;
    $('#stuKeyword').addEventListener('keydown', e => { if (e.key === 'Enter') loadStudents(); });
    $('#stuDept').onchange = loadStudents;

    // 课程
    $('#btnCrsSearch').onclick = loadCourses;
    $('#btnCrsAdd').onclick = addCourse;
    $('#crsKeyword').addEventListener('keydown', e => { if (e.key === 'Enter') loadCourses(); });

    // 选课
    $('#btnEnrSearch').onclick = loadEnrollments;
    $('#btnEnrAdd').onclick = addEnrollment;
    $('#enrKeyword').addEventListener('keydown', e => { if (e.key === 'Enter') loadEnrollments(); });
    $('#enrCourse').onchange = loadEnrollments;
    $('#enrUngraded').onchange = loadEnrollments;

    // SQL
    $('#btnSqlRun').onclick = runSql;
    $('#sqlEditor').addEventListener('keydown', e => {
        if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') { e.preventDefault(); runSql(); }
    });

    // 安全
    $('#btnInjTest').onclick = runInjectionDemo;

    // 模态框
    $('#modalCancel').onclick = closeModal;
    $('#modalClose').onclick = closeModal;
    $('#modalMask').addEventListener('click', e => { if (e.target.id === 'modalMask') closeModal(); });
    $('#modalOk').onclick = async () => {
        if (!modalOkHandler) return;
        const btn = $('#modalOk');
        btn.disabled = true;
        try { await modalOkHandler(); }
        catch (err) { toast(err.message, 'err', 4500); }
        finally { btn.disabled = false; }
    };

    document.addEventListener('keydown', e => { if (e.key === 'Escape') closeModal(); });
}

async function checkHealth() {
    const el = $('#dbStatus');
    try {
        const h = await api('/api/health');
        if (h.status === 'UP') {
            el.className = 'status-dot ok';
            el.innerHTML = `<i></i><span>${escapeHtml(h.database)} · ${h.studentCount} 学生</span>`;
        } else {
            el.className = 'status-dot bad';
            el.innerHTML = `<i></i><span>数据库异常</span>`;
        }
    } catch {
        el.className = 'status-dot bad';
        el.innerHTML = `<i></i><span>未连接</span>`;
    }
}

document.addEventListener('DOMContentLoaded', () => {
    bindEvents();
    checkHealth();
    switchPage('dashboard');
});
