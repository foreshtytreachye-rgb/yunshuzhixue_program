/* ============================================================
   云枢智学 · 管理端 · 学员 / 用户 / 角色 / 日志 / 设置
   ============================================================ */
(function () {
  'use strict';
  const A = window.Admin;
  const { S, icon, esc, toast, U, app } = A;

  function markErr(el, msg) {
    if (!el) return;
    el.classList.add('is-error'); el.focus(); U.shake(el); toast(msg, 'warning');
    el.addEventListener('input', () => el.classList.remove('is-error'), { once: true });
  }
  function roleBadge(role) {
    const cls = role === '超级管理员' ? 'badge-primary' : role === '内容审核' ? 'badge-warning' : 'badge-info';
    return `<span class="badge ${cls}">${esc(role)}</span>`;
  }

  /* ================= 学员管理 ================= */
  if (!S.stuFilter) S.stuFilter = { kw: '', status: '全部状态' };
  if (!S.stuSelected) S.stuSelected = new Set();
  S.stuPage = S.stuPage || 1;
  const STU_PAGE = 8;

  A.page('students', function () {
    document.title = '学员管理 · 云枢智学管理后台';
    drawStudents();
  });

  function drawStudents() {
    const f = S.stuFilter;
    const content = `
      <div class="a-filters">
        <div class="search">${icon('search', 15)}<input class="input" id="stuKw" placeholder="搜索昵称 / 手机号…" value="${esc(f.kw)}"></div>
        <select class="select" id="stuStatus">${['全部状态', '已启用', '已禁用'].map((s) => `<option ${f.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select>
        <span class="spacer"></span>
        <span class="text-3 small">学员由前台注册产生，管理端不可新增或编辑资料</span>
      </div>
      <div class="a-table-card">
        <div class="a-table-head">
          <div class="t">${icon('users', 15)} 学员列表 <span id="stuCount"></span></div>
          <span class="text-3 tiny">共 ${DB.students.length} 位注册学员</span>
        </div>
        <div id="stuBulkHost"></div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr>
              <th class="check-cell"><span class="checkbox" id="stuAll">${icon('check', 11)}</span></th>
              <th>学员</th><th>手机号</th><th>注册时间</th><th>学习天数</th><th>刷题 · 面试</th><th>状态</th><th style="width:190px">操作</th>
            </tr></thead>
            <tbody id="stuRows"></tbody>
          </table>
        </div>
        <div class="a-table-foot"><span class="total" id="stuFoot"></span><div id="stuPager"></div></div>
      </div>`;
    A.layout({
      title: '学员管理', subtitle: '管理前台注册学员的学习数据与账号状态。', active: 'students', content,
      actions: `<button class="btn btn-ghost btn-sm" id="stuExport">${icon('download', 15)} 导出</button>`
    });

    function applyFilter() {
      return DB.students.filter((st) => {
        if (f.kw && !st.name.includes(f.kw) && !st.phone.includes(f.kw)) return false;
        if (f.status !== '全部状态' && st.status !== f.status) return false;
        return true;
      });
    }

    function renderTable() {
      const list = applyFilter();
      const pages = Math.max(1, Math.ceil(list.length / STU_PAGE));
      if (S.stuPage > pages) S.stuPage = 1;
      const cur = list.slice((S.stuPage - 1) * STU_PAGE, S.stuPage * STU_PAGE);
      const host = document.getElementById('stuRows');
      document.getElementById('stuCount').textContent = `筛选出 ${list.length} 位`;
      document.getElementById('stuFoot').textContent = `共 ${list.length} 位学员 · 第 ${S.stuPage} / ${pages} 页`;
      if (!list.length) {
        host.innerHTML = `<tr class="empty-row"><td colspan="8">${U.emptyState('没有找到匹配的学员', '试试调整搜索关键词或状态筛选')}</td></tr>`;
        document.getElementById('stuBulkHost').innerHTML = '';
        document.getElementById('stuPager').innerHTML = '';
        return;
      }
      host.innerHTML = cur.map((st) => `
        <tr>
          <td class="check-cell"><span class="checkbox ${S.stuSelected.has(st.id) ? 'checked' : ''}" data-stu-check="${st.id}">${icon('check', 11)}</span></td>
          <td><div class="cell-user">${U.colorAvatar(st.name, 30)}<div><b>${esc(st.name)}</b><span>${esc(st.email)}</span></div></div></td>
          <td class="mono small" style="color:var(--text-2)">${esc(st.phone)}</td>
          <td class="small text-3">${esc(st.regAt)}</td>
          <td class="strong" style="color:var(--text)">${st.studyDays} <span class="text-3 small" style="font-weight:400">天</span></td>
          <td class="small text-2">${st.questions} 题 · ${st.interviews} 次</td>
          <td>${A.statusBadge(st.status)}</td>
          <td><div class="row-actions">
            <button class="btn" data-stu-view="${st.id}">${icon('eye', 13)} 详情</button>
            <button class="btn ${st.status === '已启用' ? 'warn' : 'ok'}" data-stu-toggle="${st.id}">${st.status === '已启用' ? icon('lock', 13) + ' 禁用' : icon('check', 13) + ' 启用'}</button>
            <button class="btn danger" data-stu-del="${st.id}">${icon('trash', 13)}</button>
          </div></td>
        </tr>`).join('');

      const allChecked = cur.length && cur.every((st) => S.stuSelected.has(st.id));
      const allBox = document.getElementById('stuAll');
      allBox.classList.toggle('checked', allChecked);
      allBox.onclick = () => { cur.forEach((st) => { if (allChecked) S.stuSelected.delete(st.id); else S.stuSelected.add(st.id); }); renderTable(); };

      const bulk = document.getElementById('stuBulkHost');
      if (S.stuSelected.size) {
        bulk.innerHTML = `<div class="a-bulk"><span>已选择 <b>${S.stuSelected.size}</b> 位学员</span>
          <button class="btn btn-soft" data-stu-bulk="启用">批量启用</button>
          <button class="btn btn-ghost" data-stu-bulk="禁用">批量禁用</button>
          <button class="btn btn-danger-soft" data-stu-bulk="删除">批量删除</button>
          <button class="clear" data-stu-bulk="清空">取消选择</button></div>`;
        bulk.querySelectorAll('[data-stu-bulk]').forEach((b) => b.addEventListener('click', () => handleStuBulk(b.dataset.stuBulk)));
      } else bulk.innerHTML = '';

      host.querySelectorAll('[data-stu-check]').forEach((b) => b.addEventListener('click', () => {
        const id = b.dataset.stuCheck;
        if (S.stuSelected.has(id)) S.stuSelected.delete(id); else S.stuSelected.add(id);
        renderTable();
      }));
      host.querySelectorAll('[data-stu-view]').forEach((b) => b.addEventListener('click', () => openStudentDetail(b.dataset.stuView)));
      host.querySelectorAll('[data-stu-toggle]').forEach((b) => b.addEventListener('click', () => {
        const st = DB.students.find((x) => x.id === b.dataset.stuToggle);
        if (!st) return;
        const next = st.status === '已启用' ? '已禁用' : '已启用';
        U.confirmDialog({
          title: `${next === '已禁用' ? '禁用' : '启用'}学员账号？`,
          message: `学员「${st.name}」将${next === '已禁用' ? '无法登录前台并停止学习记录' : '恢复登录与学习权限'}。`,
          confirmText: next === '已禁用' ? '禁用账号' : '启用账号', tone: next === '已禁用' ? 'danger' : 'warning'
        }).then((ok) => {
          if (!ok) return;
          st.status = next;
          toast(`学员已${next === '已禁用' ? '禁用' : '启用'}`, 'success');
          A.render();
        });
      }));
      host.querySelectorAll('[data-stu-del]').forEach((b) => b.addEventListener('click', () => {
        const st = DB.students.find((x) => x.id === b.dataset.stuDel);
        if (!st) return;
        U.confirmDialog({ title: '删除学员？', message: `学员「${st.name}」的账号与学习数据将被逻辑删除，删除后不可恢复。`, confirmText: '删除学员' }).then((ok) => {
          if (!ok) return;
          const i = DB.students.findIndex((x) => x.id === st.id);
          if (i >= 0) DB.students.splice(i, 1);
          S.stuSelected.delete(st.id);
          toast('学员已删除', 'success');
          drawStudents();
        });
      }));

      document.getElementById('stuPager').innerHTML = '';
      U.mountPager(document.getElementById('stuPager'), list.length, S.stuPage, STU_PAGE, (p) => { S.stuPage = p; renderTable(); });
    }

    async function handleStuBulk(act) {
      const items = DB.students.filter((st) => S.stuSelected.has(st.id));
      if (!items.length) return;
      if (act === '清空') { S.stuSelected.clear(); renderTable(); return; }
      const isDel = act === '删除';
      const ok = await U.confirmDialog({
        title: `批量${act} ${items.length} 位学员？`,
        message: isDel ? '删除后学员账号与学习数据将被逻辑删除，操作不可撤销。' : `所选学员账号将批量${act}。`,
        confirmText: `批量${act}`, tone: act === '禁用' || isDel ? 'danger' : 'warning'
      });
      if (!ok) return;
      if (isDel) {
        S.stuSelected.forEach((id) => {
          const i = DB.students.findIndex((st) => st.id === id);
          if (i >= 0) DB.students.splice(i, 1);
        });
      } else {
        DB.students.forEach((st) => { if (S.stuSelected.has(st.id)) st.status = act === '启用' ? '已启用' : '已禁用'; });
      }
      S.stuSelected.clear();
      toast(`已批量${act} ${items.length} 位学员`, 'success');
      drawStudents();
    }

    const kw = document.getElementById('stuKw');
    kw.addEventListener('input', U.debounce(() => { f.kw = kw.value.trim(); S.stuPage = 1; renderTable(); }, 250));
    document.getElementById('stuStatus').addEventListener('change', (e) => { f.status = e.target.value; S.stuPage = 1; renderTable(); });
    document.getElementById('stuExport').addEventListener('click', () => {
      const list = applyFilter();
      A.exportCsv('云枢智学-学员列表.csv',
        ['学员', '手机号', '邮箱', '注册时间', '学习天数', '刷题数', '面试数', '状态'],
        list.map((st) => [st.name, st.phone, st.email, st.regAt, st.studyDays, st.questions, st.interviews, st.status]));
      toast(`已导出 ${list.length} 位学员`, 'success');
    });

    renderTable();
  }

  function openStudentDetail(id) {
    const st = DB.students.find((x) => x.id === id);
    if (!st) return;
    const ivTotal = Math.min(5, st.interviews || 0);
    const recs = DB.interviewHistory.slice(0, ivTotal).map((r, i) => ({ ...r, date: '2026-12-0' + Math.max(1, 8 - i) + ' 1' + (i + 2) + ':20' }));
    let ivPage = 1;
    const IvPageSize = 3;

    const d = U.openDrawer({
      title: '学员详情', desc: '只读资料 · 可调整账号状态', wide: true,
      body: `<div class="student-detail-head">
        ${U.colorAvatar(st.name, 54)}
        <div><h3>${esc(st.name)} ${A.statusBadge(st.status)}</h3>
          <div class="meta"><span>${esc(st.phone)}</span><span>${esc(st.email)}</span></div>
          <div class="meta" style="margin-top:3px"><span>注册于 ${esc(st.regAt)}</span><span>最后登录 ${esc(st.lastLogin)}</span></div>
        </div>
      </div>
      <div class="detail-section-title" style="margin-top:0">${icon('chart', 14)} 学习统计</div>
      <div class="study-stats">
        <div class="study-stat"><b>${st.studyDays}</b><span>学习天数</span></div>
        <div class="study-stat"><b>${Math.min(6, Math.ceil(st.studyDays / 5))}</b><span>已学课程</span></div>
        <div class="study-stat"><b>${st.questions}</b><span>刷题总数</span></div>
        <div class="study-stat"><b>${st.questions ? 78 : 0}%</b><span>正确率</span></div>
      </div>
      <div class="detail-section-title">${icon('mic', 14)} 面试记录 <span class="badge badge-outline" style="margin-left:4px">${st.interviews} 次</span></div>
      <div id="stuIvHost"></div>
      <div class="detail-section-title">${icon('file', 14)} 基本资料</div>
      <div class="profile-grid-2">
        <div class="profile-line"><span class="k">学员 ID</span><span class="v mono">${esc(st.id)}</span></div>
        <div class="profile-line"><span class="k">账号状态</span><span class="v">${st.status}</span></div>
        <div class="profile-line"><span class="k">手机号</span><span class="v">${esc(st.phone)}</span></div>
        <div class="profile-line"><span class="k">邮箱</span><span class="v">${esc(st.email)}</span></div>
        <div class="profile-line"><span class="k">注册时间</span><span class="v">${esc(st.regAt)}</span></div>
        <div class="profile-line"><span class="k">最后登录</span><span class="v">${esc(st.lastLogin)}</span></div>
      </div>`,
      footer: `<button class="btn btn-ghost" data-close>关闭</button><button class="btn ${st.status === '已启用' ? 'btn-danger-soft' : 'btn-primary'}" id="stuDrawerToggle">${st.status === '已启用' ? '禁用该学员' : '启用该学员'}</button>`,
      onMount(el, close) {
        const ivHost = el.querySelector('#stuIvHost');
        function drawIv() {
          const pages = Math.max(1, Math.ceil(recs.length / IvPageSize));
          if (ivPage > pages) ivPage = 1;
          const cur = recs.slice((ivPage - 1) * IvPageSize, ivPage * IvPageSize);
          ivHost.innerHTML = recs.length ? `
            <div class="table-wrap" style="border:1px solid var(--line-2);border-radius:9px">
              <table class="table iv-history-table"><thead><tr><th>面试时间</th><th>学科</th><th>难度</th><th>题数</th><th>综合评分</th></tr></thead>
              <tbody>${cur.map((r) => `<tr><td class="text-3">${esc(r.date)}</td><td>${esc(r.direction)}</td><td>${U.levelBadge(r.difficulty)}</td><td>${r.count}</td><td><b style="color:${r.score >= 8 ? 'var(--success)' : r.score >= 6 ? 'var(--warning)' : 'var(--danger)'}">${r.score.toFixed(1)}</b></td></tr>`).join('')}</tbody></table>
            </div>
            <div class="pager-wrap" style="border:0;padding-top:8px"><span class="total">共 ${recs.length} 条</span><div id="stuIvPager"></div></div>`
            : U.emptyState('该学员还没有 AI 面试记录', '完成面试后记录会展示在这里');
          U.mountPager(ivHost.querySelector('#stuIvPager'), recs.length, ivPage, IvPageSize, (p) => { ivPage = p; drawIv(); });
        }
        drawIv();
        el.querySelector('#stuDrawerToggle').addEventListener('click', () => {
          const next = st.status === '已启用' ? '已禁用' : '已启用';
          close();
          U.confirmDialog({
            title: `${next === '已禁用' ? '禁用' : '启用'}学员账号？`, message: `学员「${st.name}」将${next === '已禁用' ? '无法登录前台' : '恢复登录'}。`,
            confirmText: next === '已禁用' ? '禁用账号' : '启用账号', tone: next === '已禁用' ? 'danger' : 'warning'
          }).then((ok) => {
            if (!ok) return;
            st.status = next;
            toast(`学员已${next === '已禁用' ? '禁用' : '启用'}`, 'success');
            A.render();
          });
        });
      }
    });
  }

  /* ================= 用户管理 ================= */
  if (!S.userFilter) S.userFilter = { kw: '', role: '全部角色', status: '全部状态' };
  if (!S.userSelected) S.userSelected = new Set();
  S.userPage = S.userPage || 1;
  const USER_PAGE = 5;

  A.page('users', function () {
    document.title = '用户管理 · 云枢智学管理后台';
    drawUsers();
  });

  function drawUsers() {
    const f = S.userFilter;
    const content = `
      <div class="a-filters">
        <div class="search">${icon('search', 15)}<input class="input" id="userKw" placeholder="搜索用户名 / 手机号…" value="${esc(f.kw)}"></div>
        <select class="select" id="userRole">${['全部角色', '超级管理员', '内容审核', '运营人员'].map((r) => `<option ${f.role === r ? 'selected' : ''}>${r}</option>`).join('')}</select>
        <select class="select" id="userStatus">${['全部状态', '已启用', '已禁用'].map((r) => `<option ${f.status === r ? 'selected' : ''}>${r}</option>`).join('')}</select>
        <span class="spacer"></span>
        <span class="text-3 small">超级管理员为系统内置唯一账号</span>
      </div>
      <div class="a-table-card">
        <div class="a-table-head"><div class="t">${icon('user', 15)} 后台用户 <span id="userCount"></span></div></div>
        <div id="userBulkHost"></div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr>
              <th class="check-cell"><span class="checkbox" id="userAll">${icon('check', 11)}</span></th>
              <th>用户</th><th>手机号</th><th>角色</th><th>状态</th><th>最后登录</th><th style="width:250px">操作</th>
            </tr></thead>
            <tbody id="userRows"></tbody>
          </table>
        </div>
        <div class="a-table-foot"><span class="total" id="userFoot"></span><div id="userPager"></div></div>
      </div>`;
    A.layout({
      title: '用户管理', subtitle: '管理后台内部账号、角色与登录状态。', active: 'users', content,
      actions: `<button class="btn btn-primary" id="userAdd">${icon('plus', 15)} 新增用户</button>`
    });

    function applyFilter() {
      return DB.adminUsers.filter((u) => {
        if (f.kw && !u.name.includes(f.kw) && !u.realName.includes(f.kw) && !u.phone.includes(f.kw)) return false;
        if (f.role !== '全部角色' && u.role !== f.role) return false;
        if (f.status !== '全部状态' && u.status !== f.status) return false;
        return true;
      });
    }

    function renderTable() {
      const list = applyFilter();
      const pages = Math.max(1, Math.ceil(list.length / USER_PAGE));
      if (S.userPage > pages) S.userPage = 1;
      const cur = list.slice((S.userPage - 1) * USER_PAGE, S.userPage * USER_PAGE);
      const host = document.getElementById('userRows');
      document.getElementById('userCount').textContent = `筛选出 ${list.length} 个`;
      document.getElementById('userFoot').textContent = `共 ${list.length} 个账号 · 第 ${S.userPage} / ${pages} 页`;
      if (!list.length) {
        host.innerHTML = `<tr class="empty-row"><td colspan="7">${U.emptyState('没有找到匹配的用户', '试试调整搜索条件')}</td></tr>`;
        document.getElementById('userBulkHost').innerHTML = '';
        document.getElementById('userPager').innerHTML = '';
        return;
      }
      host.innerHTML = cur.map((u) => `
        <tr>
          <td class="check-cell"><span class="checkbox ${S.userSelected.has(u.id) ? 'checked' : ''}" data-user-check="${u.id}">${icon('check', 11)}</span></td>
          <td><div class="cell-user">${U.colorAvatar(u.realName || u.name, 30)}<div><b>${esc(u.realName || u.name)} ${u.builtin ? '<span class="badge badge-outline" style="font-size:9px;height:16px">内置</span>' : ''}</b><span>@${esc(u.name)}</span></div></div></td>
          <td class="mono small" style="color:var(--text-2)">${esc(u.phone)}</td>
          <td>${roleBadge(u.role)}</td>
          <td>${A.statusBadge(u.status)}</td>
          <td class="small text-3">${esc(u.lastLogin)}</td>
          <td><div class="row-actions">
            <button class="btn" data-user-edit="${u.id}">${icon('edit', 13)} 编辑</button>
            <button class="btn ${u.status === '已启用' ? 'warn' : 'ok'}" data-user-toggle="${u.id}" ${u.builtin ? 'disabled style="opacity:.4"' : ''}>${u.status === '已启用' ? '禁用' : '启用'}</button>
            <button class="btn" data-user-reset="${u.id}">重置密码</button>
            <button class="btn danger" data-user-del="${u.id}" ${u.builtin ? 'disabled style="opacity:.4"' : ''}>${icon('trash', 13)}</button>
          </div></td>
        </tr>`).join('');

      const allChecked = cur.length && cur.every((u) => S.userSelected.has(u.id));
      const allBox = document.getElementById('userAll');
      allBox.classList.toggle('checked', allChecked);
      allBox.onclick = () => { cur.forEach((u) => { if (allChecked) S.userSelected.delete(u.id); else S.userSelected.add(u.id); }); renderTable(); };

      const bulk = document.getElementById('userBulkHost');
      if (S.userSelected.size) {
        bulk.innerHTML = `<div class="a-bulk"><span>已选择 <b>${S.userSelected.size}</b> 个账号</span>
          <button class="btn btn-soft" data-user-bulk="启用">批量启用</button>
          <button class="btn btn-ghost" data-user-bulk="禁用">批量禁用</button>
          <button class="btn btn-danger-soft" data-user-bulk="删除">批量删除</button>
          <button class="clear" data-user-bulk="清空">取消选择</button></div>`;
        bulk.querySelectorAll('[data-user-bulk]').forEach((b) => b.addEventListener('click', () => handleUserBulk(b.dataset.userBulk)));
      } else bulk.innerHTML = '';

      host.querySelectorAll('[data-user-check]').forEach((b) => b.addEventListener('click', () => {
        const id = b.dataset.userCheck;
        if (S.userSelected.has(id)) S.userSelected.delete(id); else S.userSelected.add(id);
        renderTable();
      }));
      host.querySelectorAll('[data-user-edit]').forEach((b) => b.addEventListener('click', () => openUserForm(DB.adminUsers.find((u) => u.id === b.dataset.userEdit))));
      host.querySelectorAll('[data-user-toggle]').forEach((b) => b.addEventListener('click', () => {
        const u = DB.adminUsers.find((x) => x.id === b.dataset.userToggle);
        if (!u || u.builtin) return;
        const next = u.status === '已启用' ? '已禁用' : '已启用';
        U.confirmDialog({ title: `确认${next === '已禁用' ? '禁用' : '启用'}账号？`, message: `账号「${u.realName}」将${next === '已禁用' ? '无法登录管理后台' : '恢复登录'}。`, confirmText: next, tone: next === '已禁用' ? 'danger' : 'warning' }).then((ok) => {
          if (!ok) return;
          u.status = next; toast(`账号已${next}`); drawUsers();
        });
      }));
      host.querySelectorAll('[data-user-reset]').forEach((b) => b.addEventListener('click', () => {
        const u = DB.adminUsers.find((x) => x.id === b.dataset.userReset);
        U.confirmDialog({ title: '重置登录密码？', message: `账号「${u.realName}」的密码将重置为系统默认密码，请通知本人及时修改。`, confirmText: '重置密码', tone: 'warning' }).then((ok) => {
          if (!ok) return;
          toast('密码已重置为默认密码', 'success');
        });
      }));
      host.querySelectorAll('[data-user-del]').forEach((b) => b.addEventListener('click', () => {
        const u = DB.adminUsers.find((x) => x.id === b.dataset.userDel);
        if (!u || u.builtin) return;
        U.confirmDialog({ title: '删除后台用户？', message: `账号「${u.realName}」将被逻辑删除，无法再登录管理后台。`, confirmText: '删除用户' }).then((ok) => {
          if (!ok) return;
          const i = DB.adminUsers.findIndex((x) => x.id === u.id);
          if (i >= 0) DB.adminUsers.splice(i, 1);
          S.userSelected.delete(u.id);
          toast('用户已删除', 'success');
          drawUsers();
        });
      }));

      /* 点击用户打开详情 */
      host.querySelectorAll('.cell-user').forEach((cell) => cell.addEventListener('click', () => {
        const tr = cell.closest('tr');
        const btn = tr.querySelector('[data-user-edit]');
        if (btn) openUserDetail(btn.dataset.userEdit);
      }));

      document.getElementById('userPager').innerHTML = '';
      U.mountPager(document.getElementById('userPager'), list.length, S.userPage, USER_PAGE, (p) => { S.userPage = p; renderTable(); });
    }

    async function handleUserBulk(act) {
      const items = DB.adminUsers.filter((u) => S.userSelected.has(u.id) && !u.builtin);
      if (act === '清空') { S.userSelected.clear(); renderTable(); return; }
      if (!items.length) { toast('所选账号包含内置账号，内置账号不可操作', 'warning'); return; }
      const ok = await U.confirmDialog({
        title: `批量${act} ${items.length} 个账号？`, message: act === '删除' ? '账号将被逻辑删除且无法登录。' : `所选后台账号将批量${act}。`,
        confirmText: `批量${act}`, tone: act === '禁用' || act === '删除' ? 'danger' : 'warning'
      });
      if (!ok) return;
      if (act === '删除') {
        items.forEach((u) => { const i = DB.adminUsers.findIndex((x) => x.id === u.id); if (i >= 0) DB.adminUsers.splice(i, 1); });
      } else {
        items.forEach((u) => { u.status = act === '启用' ? '已启用' : '已禁用'; });
      }
      S.userSelected.clear();
      toast(`已批量${act} ${items.length} 个账号`, 'success');
      drawUsers();
    }

    const kw = document.getElementById('userKw');
    kw.addEventListener('input', U.debounce(() => { f.kw = kw.value.trim(); S.userPage = 1; renderTable(); }, 250));
    document.getElementById('userRole').addEventListener('change', (e) => { f.role = e.target.value; S.userPage = 1; renderTable(); });
    document.getElementById('userStatus').addEventListener('change', (e) => { f.status = e.target.value; S.userPage = 1; renderTable(); });
    document.getElementById('userAdd').addEventListener('click', () => openUserForm(null));

    renderTable();
  }

  function openUserForm(user) {
    const isEdit = !!user;
    let enabled = user ? user.status === '已启用' : true;
    U.openModal({
      title: isEdit ? '编辑用户' : '新增用户', size: 'modal-lg',
      desc: isEdit && user.builtin ? '内置超级管理员账号的角色不可修改' : '角色不包含超级管理员',
      body: `<form id="userForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>用户名 <span class="req">*</span></label><input class="input" id="uName" placeholder="登录账号" value="${user ? esc(user.name) : ''}" maxlength="24" ${isEdit && user.builtin ? 'readonly style="background:#fafbfd"' : ''}></div>
          <div class="field"><label>手机号 <span class="req">*</span></label><input class="input" id="uPhone" placeholder="11 位手机号" value="${user ? esc(user.phone) : ''}" maxlength="11" inputmode="numeric"></div>
          <div class="field"><label>邮箱</label><input class="input" id="uEmail" type="email" placeholder="选填" value="${user ? esc(user.email) : ''}"></div>
          <div class="field"><label>角色 <span class="req">*</span></label>
            ${isEdit && user.builtin
              ? `<input class="input" value="超级管理员（内置）" readonly style="background:#fafbfd"><input type="hidden" id="uRole" value="超级管理员">`
              : `<select class="select" id="uRole">${['内容审核', '运营人员'].map((r) => `<option ${user && user.role === r ? 'selected' : ''}>${r}</option>`).join('')}</select>`}
          </div>
          <div class="field"><label>${isEdit ? '新密码（选填）' : '登录密码'} ${isEdit ? '' : '<span class="req">*</span>'}</label><input class="input" id="uPwd" type="password" placeholder="${isEdit ? '留空则不修改密码' : '至少 6 位'}" maxlength="24"></div>
          <div class="field"><label>账号状态</label>
            <div class="switch-row" style="height:42px"><span class="switch ${enabled ? 'on' : ''}" id="uSwitch"></span><span id="uStatusText">${enabled ? '已启用' : '已禁用'}</span></div>
          </div>
        </div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveUser">${isEdit ? '保存修改' : '创建用户'}</button>`,
      onMount(el, close) {
        el.querySelector('#uSwitch').addEventListener('click', (e) => {
          enabled = !enabled;
          e.currentTarget.classList.toggle('on', enabled);
          el.querySelector('#uStatusText').textContent = enabled ? '已启用' : '已禁用';
        });
        el.querySelector('#saveUser').addEventListener('click', () => {
          const name = el.querySelector('#uName').value.trim();
          const phone = el.querySelector('#uPhone').value.trim();
          const pwd = el.querySelector('#uPwd').value;
          if (!name) return markErr(el.querySelector('#uName'), '请输入用户名');
          if (!/^1\d{10}$/.test(phone)) return markErr(el.querySelector('#uPhone'), '请输入正确的 11 位手机号');
          if (!isEdit && pwd.length < 6) return markErr(el.querySelector('#uPwd'), '密码至少 6 位');
          if (isEdit && pwd && pwd.length < 6) return markErr(el.querySelector('#uPwd'), '新密码至少 6 位');
          if (!isEdit && DB.adminUsers.some((u) => u.name === name)) return markErr(el.querySelector('#uName'), '用户名已存在');
          const role = el.querySelector('#uRole').value;
          if (isEdit) {
            Object.assign(user, {
              name, phone, role, status: enabled ? '已启用' : '已禁用',
              email: el.querySelector('#uEmail').value.trim(),
              realName: user.realName
            });
            toast('用户信息已更新', 'success');
          } else {
            DB.adminUsers.push({
              id: 'u_' + Date.now(), name, realName: name, phone,
              email: el.querySelector('#uEmail').value.trim(), role,
              status: enabled ? '已启用' : '已禁用', lastLogin: '尚未登录',
              createdAt: '2026-12-09'
            });
            toast('用户已创建', 'success');
          }
          close();
          drawUsers();
        });
      }
    });
  }

  function openUserDetail(id) {
    const u = DB.adminUsers.find((x) => x.id === id);
    if (!u) return;
    const ops = DB.logs.filter((l) => l.user === u.name || l.user === u.realName).slice(0, 6);
    U.openDrawer({
      title: '用户详情', desc: '后台账号资料与最近操作',
      body: `<div class="student-detail-head">
        ${U.colorAvatar(u.realName || u.name, 54)}
        <div><h3>${esc(u.realName || u.name)} ${A.statusBadge(u.status)}</h3>
          <div class="meta"><span>@${esc(u.name)}</span>${roleBadge(u.role)}</div>
          <div class="meta" style="margin-top:3px"><span>创建于 ${esc(u.createdAt)}</span><span>最后登录 ${esc(u.lastLogin)}</span></div>
        </div>
      </div>
      <div class="detail-section-title" style="margin-top:0">${icon('user', 14)} 账号资料</div>
      <div class="profile-grid-2">
        <div class="profile-line"><span class="k">手机号</span><span class="v">${esc(u.phone)}</span></div>
        <div class="profile-line"><span class="k">邮箱</span><span class="v">${esc(u.email)}</span></div>
        <div class="profile-line"><span class="k">角色</span><span class="v">${esc(u.role)}</span></div>
        <div class="profile-line"><span class="k">状态</span><span class="v">${u.status}</span></div>
      </div>
      <div class="detail-section-title">${icon('activity', 14)} 最近操作</div>
      ${ops.length ? `<div style="display:flex;flex-direction:column;gap:8px">
        ${ops.map((l) => `<div class="row gap-10" style="padding:9px 11px;background:var(--bg);border-radius:8px">
          <span class="badge badge-primary" style="font-size:10px">${esc(l.action)}</span>
          <span style="flex:1;font-size:12px;color:var(--text-2)">${esc(l.target)}</span>
          <span class="text-3 tiny">${esc(l.time.slice(5))}</span>
        </div>`).join('')}
      </div>` : U.emptyState('暂无操作记录', '该账号还没有产生后台操作')}`,
      footer: `<button class="btn btn-ghost" data-close>关闭</button><button class="btn btn-primary" id="userDetailEdit">${icon('edit', 14)} 编辑资料</button>`,
      onMount(el, close) {
        el.querySelector('#userDetailEdit').addEventListener('click', () => { close(); openUserForm(u); });
      }
    });
  }

  /* ================= 角色管理 ================= */
  const ALL_PERMS = DB.permissionTree.flatMap((g) => g.items.map((i) => `${g.group}-${i}`));

  function permsFor(role) {
    if (role.perms) return new Set(role.perms);
    if (role.code === 'super_admin') return new Set(ALL_PERMS);
    if (role.code === 'content_reviewer') return new Set(DB.rolePermissions('内容审核'));
    if (role.code === 'operator') return new Set(ALL_PERMS.filter((p) => !p.startsWith('用户管理-') && !p.startsWith('系统管理-')));
    return new Set();
  }
  function roleUserCount(role) { return DB.adminUsers.filter((u) => u.role === role.name).length; }

  A.page('roles', function () {
    document.title = '角色管理 · 云枢智学管理后台';
    const roles = DB.roleDefs;
    const content = `
      <div class="role-grid">
        ${roles.map((r) => {
          const perms = permsFor(r);
          const all = perms.size === ALL_PERMS.length;
          const tags = all
            ? '<span class="tag" style="background:var(--primary-soft);color:var(--primary)">全部权限</span>'
            : perms.size === 0
              ? '<span class="tag">暂无权限</span>'
              : (() => {
                const groups = [];
                DB.permissionTree.forEach((g) => {
                  const mine = g.items.filter((i) => perms.has(`${g.group}-${i}`));
                  if (!mine.length) return;
                  mine.slice(0, 2).forEach((i) => groups.push(`${g.group}·${i}`));
                });
                return groups.slice(0, 4).map((t) => `<span class="tag">${esc(t)}</span>`).join('') + (groups.length > 4 ? `<span class="tag">+${groups.length - 4}</span>` : '');
              })();
          const count = roleUserCount(r);
          return `<div class="role-card" data-role-card="${r.id}" style="cursor:pointer">
            <div class="role-top">
              <span class="role-ico" style="background:${r.code === 'super_admin' ? 'var(--primary-soft)' : r.code === 'content_reviewer' ? 'var(--warning-soft)' : 'var(--info-soft)'};color:${r.code === 'super_admin' ? 'var(--primary)' : r.code === 'content_reviewer' ? 'var(--warning)' : 'var(--info)'}">${icon(r.code === 'super_admin' ? 'shield' : r.code === 'content_reviewer' ? 'checkCircle' : 'settings', 19)}</span>
              <div><h4>${esc(r.name)}</h4><div class="role-code">${esc(r.code)}</div></div>
              <div class="role-users"><b>${count}</b><span>用户数</span></div>
            </div>
            <p>${esc(r.desc)}</p>
            <div class="role-perm-tags">${tags}</div>
            <div class="role-foot">
              <button class="btn btn-soft" data-role-perm="${r.id}">${icon('shield', 13)} 编辑权限</button>
              <button class="btn btn-ghost" data-role-del="${r.id}" ${count > 0 || r.builtin ? 'style="opacity:.5;color:var(--text-3)"' : ''} title="${count > 0 ? '该角色下仍有用户，无法删除' : r.builtin ? '内置角色不可删除' : ''}">${icon('trash', 13)} 删除</button>
            </div>
          </div>`;
        }).join('')}
      </div>
      ${roles.length ? '' : `<div class="card" style="padding:20px">${U.emptyState('暂无角色数据，点击右上角新增角色')}</div>`}`;
    A.layout({
      title: '角色管理', subtitle: '通过角色与权限点控制后台菜单和操作入口。', active: 'roles', content,
      actions: `<button class="btn btn-primary" id="roleAdd">${icon('plus', 15)} 新增角色</button>`
    });

    app.querySelectorAll('[data-role-perm]').forEach((b) => b.addEventListener('click', (e) => {
      e.stopPropagation();
      openPermModal(DB.roleDefs.find((r) => r.id === b.dataset.rolePerm));
    }));
    app.querySelectorAll('[data-role-card]').forEach((card) => card.addEventListener('click', (e) => {
      if (e.target.closest('button')) return;
      openPermModal(DB.roleDefs.find((r) => r.id === card.dataset.roleCard));
    }));
    app.querySelectorAll('[data-role-del]').forEach((b) => b.addEventListener('click', () => {
      const r = DB.roleDefs.find((x) => x.id === b.dataset.roleDel);
      if (!r) return;
      const count = roleUserCount(r);
      if (count > 0) { toast(`该角色下仍有 ${count} 个用户，无法删除`, 'warning'); return; }
      if (r.builtin) { toast('内置角色不可删除', 'warning'); return; }
      U.confirmDialog({ title: '删除角色？', message: `角色「${r.name}」将被删除，权限配置不可恢复。`, confirmText: '删除角色' }).then((ok) => {
        if (!ok) return;
        const i = DB.roleDefs.findIndex((x) => x.id === r.id);
        if (i >= 0) DB.roleDefs.splice(i, 1);
        toast('角色已删除', 'success');
        A.render();
      });
    }));
    document.getElementById('roleAdd').addEventListener('click', openRoleForm);
  });

  function openRoleForm() {
    U.openModal({
      title: '新增角色', desc: '创建后可在角色卡片中配置权限',
      body: `<form id="roleForm" novalidate>
        <div class="field"><label>角色名称 <span class="req">*</span></label><input class="input" id="roleName" placeholder="如：内容运营" maxlength="20"></div>
        <div class="field"><label>角色编码 <span class="req">*</span></label><input class="input mono" id="roleCode" placeholder="如：content_operator" maxlength="30"><div class="hint">全局唯一，建议使用小写字母与下划线</div></div>
        <div class="field"><label>角色描述</label><textarea class="textarea" id="roleDesc" placeholder="选填，说明该角色的职责范围" style="min-height:64px" maxlength="100"></textarea></div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveRole">创建角色</button>`,
      onMount(el, close) {
        el.querySelector('#saveRole').addEventListener('click', () => {
          const name = el.querySelector('#roleName').value.trim();
          const code = el.querySelector('#roleCode').value.trim();
          if (!name) return markErr(el.querySelector('#roleName'), '请输入角色名称');
          if (!code) return markErr(el.querySelector('#roleCode'), '请输入角色编码');
          if (DB.roleDefs.some((r) => r.code === code)) return markErr(el.querySelector('#roleCode'), '角色编码已存在');
          DB.roleDefs.push({ id: 'role_' + Date.now(), name, code, desc: el.querySelector('#roleDesc').value.trim() || '自定义角色', builtin: false });
          toast('角色已创建', 'success');
          close();
          A.render();
        });
      }
    });
  }

  function openPermModal(role) {
    if (!role) return;
    const checked = permsFor(role);
    const isSuper = role.code === 'super_admin';
    U.openModal({
      title: `编辑权限 - ${role.name}`, size: 'modal-xl',
      desc: isSuper ? '超级管理员拥有全部权限，不可修改' : '保存后将全量覆盖该角色的权限配置',
      body: `<div style="display:flex;flex-direction:column;gap:0">${DB.permissionTree.map((g) => {
        const groupChecked = g.items.every((i) => checked.has(`${g.group}-${i}`));
        return `<div class="perm-group">
          <div class="perm-group-head">
            <span class="checkbox ${groupChecked ? 'checked' : ''} ${isSuper ? 'disabled' : ''}" data-group-all="${g.group}">${icon('check', 11)}</span>
            <b>${g.group}</b><span class="count">${g.items.length} 项</span>
            ${isSuper ? '' : `<button class="all" data-group-toggle="${g.group}">${groupChecked ? '取消全选' : '全选'}</button>`}
          </div>
          <div class="perm-items">
            ${g.items.map((i) => `<label class="perm-item ${isSuper ? 'disabled' : ''}" data-perm-item="${g.group}|${i}">
              <span class="checkbox ${checked.has(`${g.group}-${i}`) ? 'checked' : ''}">${icon('check', 11)}</span>${i}
            </label>`).join('')}
          </div>
        </div>`;
      }).join('')}</div>
      <div class="text-3 tiny" style="margin-top:8px;display:flex;justify-content:space-between"><span>共 ${ALL_PERMS.length} 个权限点 · 9 个分组</span><span>已选 <b style="color:var(--primary)" id="permCount">${checked.size}</b> 项</span></div>`,
      footer: isSuper
        ? `<button class="btn btn-ghost" data-close>关闭</button>`
        : `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="savePerm">保存权限配置</button>`,
      onMount(el, close) {
        if (isSuper) return;
        const sync = () => {
          el.querySelector('#permCount').textContent = checked.size;
          el.querySelectorAll('[data-perm-item]').forEach((lab) => {
            const [g, item] = lab.dataset.permItem.split('|');
            lab.querySelector('.checkbox').classList.toggle('checked', checked.has(g + '-' + item));
          });
          DB.permissionTree.forEach((g) => {
            const all = g.items.every((i) => checked.has(`${g.group}-${i}`));
            const box = el.querySelector(`[data-group-all="${g.group}"]`);
            if (box) box.classList.toggle('checked', all);
            const btn = el.querySelector(`[data-group-toggle="${g.group}"]`);
            if (btn) btn.textContent = all ? '取消全选' : '全选';
          });
        };
        el.querySelectorAll('[data-perm-item]').forEach((lab) => lab.addEventListener('click', () => {
          const [group, item] = lab.dataset.permItem.split('|');
          const key = group + '-' + item;
          if (checked.has(key)) checked.delete(key); else checked.add(key);
          sync();
        }));
        const toggleGroup = (group) => {
          const g = DB.permissionTree.find((x) => x.group === group);
          const keys = g.items.map((i) => `${group}-${i}`);
          const all = keys.every((k) => checked.has(k));
          keys.forEach((k) => { if (all) checked.delete(k); else checked.add(k); });
          sync();
        };
        el.querySelectorAll('[data-group-toggle]').forEach((btn) => btn.addEventListener('click', () => toggleGroup(btn.dataset.groupToggle)));
        el.querySelectorAll('[data-group-all]').forEach((box) => box.addEventListener('click', () => toggleGroup(box.dataset.groupAll)));
        el.querySelector('#savePerm').addEventListener('click', () => {
          role.perms = [...checked];
          toast(`已保存「${role.name}」的权限配置（全量覆盖）`, 'success');
          close();
          A.render();
        });
      }
    });
  }

  /* ================= 操作日志 ================= */
  if (!S.logFilter) S.logFilter = { kw: '', type: '全部类型', from: '', to: '' };
  S.logPage = S.logPage || 1;
  const LOG_PAGE = 10;

  A.page('logs', function () {
    document.title = '操作日志 · 云枢智学管理后台';
    drawLogs();
  });

  function drawLogs() {
    const f = S.logFilter;
    const content = `
      <div class="a-filters">
        <div class="search">${icon('search', 15)}<input class="input" id="logKw" placeholder="搜索用户 / 操作 / 目标…" value="${esc(f.kw)}"></div>
        <select class="select" id="logType">${['全部类型', '登录', '新增·创建·上传', '修改·编辑', '删除', '禁用·启用', '其他'].map((t) => `<option ${f.type === t ? 'selected' : ''}>${t}</option>`).join('')}</select>
        <span class="date-label">日期</span>
        <input class="input" type="date" id="logFrom" value="${f.from}">
        <span class="text-3">至</span>
        <input class="input" type="date" id="logTo" value="${f.to}">
        <span class="spacer"></span>
        <button class="btn btn-text btn-sm" id="logReset">重置</button>
      </div>
      <div class="a-table-card">
        <div class="a-table-head">
          <div class="t">${icon('list', 15)} 操作日志 <span id="logCount"></span></div>
          <span class="text-3 tiny">点击任意行查看详情</span>
        </div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th>用户</th><th>操作</th><th>目标</th><th>IP 地址</th><th>时间</th></tr></thead>
            <tbody id="logRows"></tbody>
          </table>
        </div>
        <div class="a-table-foot"><span class="total" id="logFoot"></span><div id="logPager"></div></div>
      </div>`;
    A.layout({
      title: '操作日志', subtitle: '记录后台关键操作，支持审计追溯与导出。', active: 'logs', content,
      actions: `<button class="btn btn-ghost" id="logExport">${icon('download', 15)} 导出日志</button><button class="btn btn-danger-soft" id="logClear">${icon('trash', 15)} 清空日志</button>`
    });

    function applyFilter() {
      return DB.logs.filter((l) => {
        if (f.kw && !l.user.includes(f.kw) && !l.action.includes(f.kw) && !l.target.includes(f.kw)) return false;
        if (f.type !== '全部类型') {
          if (f.type === '新增·创建·上传') { if (!['新增·创建', '上传'].includes(l.type)) return false; }
          else if (f.type === '修改·编辑') { if (l.type !== '修改·编辑') return false; }
          else if (f.type === '禁用·启用') { if (l.type !== '禁用·启用') return false; }
          else if (f.type === '其他') { if (!['其他'].includes(l.type)) return false; }
          else if (l.type !== f.type) return false;
        }
        if (f.from && l.time.slice(0, 10) < f.from) return false;
        if (f.to && l.time.slice(0, 10) > f.to) return false;
        return true;
      });
    }

    function renderTable() {
      const list = applyFilter();
      const pages = Math.max(1, Math.ceil(list.length / LOG_PAGE));
      if (S.logPage > pages) S.logPage = 1;
      const cur = list.slice((S.logPage - 1) * LOG_PAGE, S.logPage * LOG_PAGE);
      const host = document.getElementById('logRows');
      document.getElementById('logCount').textContent = `筛选出 ${list.length} 条`;
      document.getElementById('logFoot').textContent = `共 ${list.length} 条记录 · 第 ${S.logPage} / ${pages} 页`;
      if (!list.length) {
        host.innerHTML = `<tr class="empty-row"><td colspan="5">${U.emptyState('暂无匹配的日志记录', '试试调整关键词或日期范围')}</td></tr>`;
        document.getElementById('logPager').innerHTML = '';
        return;
      }
      host.innerHTML = cur.map((l) => `<tr class="clickable" data-log="${l.id}">
        <td><div class="cell-user">${U.colorAvatar(l.user, 26)}<b style="font-weight:500">${esc(l.user)}</b></div></td>
        <td><span class="badge ${l.type === '删除' ? 'badge-danger' : l.type === '登录' ? 'badge-info' : 'badge-primary'}">${esc(l.action)}</span></td>
        <td style="font-size:12px;color:var(--text-2);max-width:330px" class="truncate" title="${esc(l.target)}">${esc(l.target)}</td>
        <td class="mono small text-3">${esc(l.ip)}</td>
        <td class="small text-3 nowrap">${esc(l.time)}</td>
      </tr>`).join('');
      host.querySelectorAll('[data-log]').forEach((tr) => tr.addEventListener('click', () => openLogDetail(tr.dataset.log)));
      document.getElementById('logPager').innerHTML = '';
      U.mountPager(document.getElementById('logPager'), list.length, S.logPage, LOG_PAGE, (p) => { S.logPage = p; renderTable(); });
    }

    const kw = document.getElementById('logKw');
    kw.addEventListener('input', U.debounce(() => { f.kw = kw.value.trim(); S.logPage = 1; renderTable(); }, 250));
    document.getElementById('logType').addEventListener('change', (e) => { f.type = e.target.value; S.logPage = 1; renderTable(); });
    document.getElementById('logFrom').addEventListener('change', (e) => { f.from = e.target.value; S.logPage = 1; renderTable(); });
    document.getElementById('logTo').addEventListener('change', (e) => { f.to = e.target.value; S.logPage = 1; renderTable(); });
    document.getElementById('logReset').addEventListener('click', () => {
      S.logFilter = { kw: '', type: '全部类型', from: '', to: '' };
      S.logPage = 1; drawLogs();
    });
    document.getElementById('logExport').addEventListener('click', () => {
      const list = applyFilter();
      A.exportCsv('云枢智学-操作日志.csv', ['用户', '操作', '目标', '类型', 'IP地址', '时间', '日志ID'],
        list.map((l) => [l.user, l.action, l.target, l.type, l.ip, l.time, l.id]));
      toast(`已导出 ${list.length} 条日志`, 'success');
    });
    document.getElementById('logClear').addEventListener('click', () => {
      U.confirmDialog({
        title: '清空操作日志？', message: '所有操作日志将被永久清空，且不可恢复。建议先导出备份。',
        confirmText: '清空日志', requireText: '清空'
      }).then((ok) => {
        if (!ok) return;
        DB.logs.length = 0;
        S.logPage = 1;
        toast('操作日志已清空', 'success');
        drawLogs();
      });
    });

    renderTable();
  }

  function openLogDetail(id) {
    const l = DB.logs.find((x) => x.id === id);
    if (!l) return;
    U.openModal({
      title: '日志详情', size: 'modal-sm',
      body: `<div class="log-detail">
        <div class="ld-row"><span class="k">操作用户</span><span class="v">${esc(l.user)}</span></div>
        <div class="ld-row"><span class="k">操作类型</span><span class="v">${esc(l.type)} · ${esc(l.action)}</span></div>
        <div class="ld-row"><span class="k">操作对象</span><span class="v">${esc(l.target)}</span></div>
        <div class="ld-row"><span class="k">IP 地址</span><span class="v mono">${esc(l.ip)}</span></div>
        <div class="ld-row"><span class="k">操作时间</span><span class="v">${esc(l.time)}</span></div>
        <div class="ld-row"><span class="k">日志ID</span><span class="v mono" style="font-size:11px">${esc(l.id)}</span></div>
        <div class="ld-row"><span class="k">详情</span><span class="v">${esc(l.detail)}</span></div>
      </div>`,
      footer: `<button class="btn btn-ghost" data-close>关闭</button>`
    });
  }

  /* ================= 系统设置 ================= */
  A.page('settings', function () {
    document.title = '系统设置 · 云枢智学管理后台';
    const s = S.settings;
    const defaults = {
      name: '云枢智学', desc: 'AI 赋能的智能面试训练平台，帮助每一位学习者系统刷题、精准补强、自信上场。',
      logo: null, avatar: null
    };
    const content = `
      <div class="settings-card">
        <div class="sc-title">${icon('settings', 17)} 基本信息设置</div>
        <div class="sc-desc">配置平台的基本信息与展示内容，保存后应用于学员端与管理端。</div>
        <form id="settingsForm" novalidate>
          <div class="field"><label>平台名称 <span class="req">*</span></label><input class="input" id="setName" value="${esc(s.name)}" maxlength="20"><div class="hint">显示在浏览器标题与 Logo 旁</div></div>
          <div class="field"><label>平台描述</label><textarea class="textarea" id="setDesc" style="min-height:76px" maxlength="160">${esc(s.desc)}</textarea></div>
          <div class="form-grid">
            <div class="field"><label>平台 Logo</label>
              <div class="upload-field">
                <span class="upload-preview" id="logoPreview">${s.logo ? `<img src="${s.logo}" alt="logo">` : '☁'}</span>
                <div class="uf-main"><b>上传 Logo</b><span>建议 256 × 256，支持 PNG / JPG</span></div>
                <input type="file" id="logoFile" accept="image/png,image/jpeg" hidden>
                <button type="button" class="btn btn-ghost btn-sm" id="logoBtn">${icon('upload', 13)} 上传</button>
              </div>
            </div>
            <div class="field"><label>默认头像</label>
              <div class="upload-field">
                <span class="upload-preview round" id="avatarPreview">${s.avatar ? `<img src="${s.avatar}" alt="avatar">` : '👤'}</span>
                <div class="uf-main"><b>默认头像</b><span>用户未设置头像时展示</span></div>
                <input type="file" id="setAvatarFile" accept="image/png,image/jpeg" hidden>
                <button type="button" class="btn btn-ghost btn-sm" id="setAvatarBtn">${icon('upload', 13)} 上传</button>
              </div>
            </div>
          </div>
          <div class="settings-actions">
            <button type="button" class="btn btn-ghost" id="setReset">重置为默认值</button>
            <button type="submit" class="btn btn-primary">${icon('check', 15)} 保存设置</button>
          </div>
        </form>
      </div>`;
    A.layout({ title: '系统设置', subtitle: '平台级配置项，修改后对全端生效。', active: 'settings', content });

    const bindUpload = (inputId, btnId, previewId, key) => {
      const input = document.getElementById(inputId);
      const btn = document.getElementById(btnId);
      const preview = document.getElementById(previewId);
      btn.addEventListener('click', () => input.click());
      input.addEventListener('change', () => {
        const file = input.files[0];
        if (!file) return;
        if (!/image\/(png|jpeg)/.test(file.type)) { toast('仅支持 PNG / JPG 格式', 'error'); return; }
        const fr = new FileReader();
        fr.onload = () => { s[key] = fr.result; preview.innerHTML = `<img src="${fr.result}" alt="">`; toast('图片已更新，保存后生效'); };
        fr.readAsDataURL(file);
      });
    };
    bindUpload('logoFile', 'logoBtn', 'logoPreview', 'logo');
    bindUpload('setAvatarFile', 'setAvatarBtn', 'avatarPreview', 'avatar');

    document.getElementById('setReset').addEventListener('click', () => {
      S.settings = { ...defaults };
      toast('已恢复默认值，请点击保存生效', 'info');
      A.render();
    });
    document.getElementById('settingsForm').addEventListener('submit', (e) => {
      e.preventDefault();
      const name = document.getElementById('setName').value.trim();
      if (!name) return markErr(document.getElementById('setName'), '平台名称不能为空');
      S.settings.name = name;
      S.settings.desc = document.getElementById('setDesc').value.trim();
      U.store.set('admin_settings', S.settings);
      toast('系统设置已保存', 'success');
    });
  });
})();
