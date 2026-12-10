/* ============================================================
   云枢智学 · 管理端核心（登录 / 布局 / 数据看板）
   ============================================================ */
(function (global) {
  'use strict';
  const U = global.UI;
  const { icon, esc, toast } = U;
  const app = document.getElementById('app');
  const pages = {};

  const MENU = [
    { group: '概览', items: [{ id: 'dashboard', label: '数据看板', icon: 'chart' }] },
    {
      group: '内容管理', items: [
        { id: 'subjects', label: '学科管理', icon: 'layers' },
        { id: 'courses', label: 'B站课程库', icon: 'play' },
        { id: 'questions', label: '题库管理', icon: 'file', badge: '12' },
        { id: 'interview-questions', label: '面试题库管理', icon: 'message' },
        { id: 'routes', label: '学习路线', icon: 'route' }
      ]
    },
    { group: '学员管理', items: [{ id: 'students', label: '学员管理', icon: 'users' }] },
    {
      group: '系统管理', items: [
        { id: 'users', label: '用户管理', icon: 'user' },
        { id: 'roles', label: '角色管理', icon: 'shield' },
        { id: 'logs', label: '操作日志', icon: 'list' },
        { id: 'settings', label: '系统设置', icon: 'settings' }
      ]
    }
  ];
  const TITLES = {
    dashboard: ['数据看板', '概览'],
    subjects: ['学科管理', '内容管理'],
    courses: ['B站课程库', '内容管理'],
    questions: ['题库管理', '内容管理'],
    'interview-questions': ['面试题库管理', '内容管理'],
    routes: ['学习路线', '内容管理'],
    students: ['学员管理', '学员管理'],
    users: ['用户管理', '系统管理'],
    roles: ['角色管理', '系统管理'],
    logs: ['操作日志', '系统管理'],
    settings: ['系统设置', '系统管理']
  };

  const S = {
    loggedIn: U.store.get('admin_logged', false),
    collapsed: U.store.get('admin_collapsed', false),
    dashRange: '7',
    loginAttempts: 0,
    lockUntil: 0,
    settings: U.store.get('admin_settings', {
      name: '云枢智学', desc: 'AI 赋能的智能面试训练平台，帮助每一位学习者系统刷题、精准补强、自信上场。',
      logo: null, avatar: null
    })
  };

  /* ---------- 工具 ---------- */
  function go(hash) {
    if (location.hash === '#' + hash) render();
    else location.hash = hash;
  }
  function page(name, fn) { pages[name] = fn; }
  function statusBadge(status) {
    const map = {
      '已启用': 'st-online', '已禁用': 'st-offline',
      '已上架': 'st-published', '已下架': 'st-unpublished',
      '待审核': 'st-pending', '草稿': 'st-draft', '已驳回': 'st-rejected'
    };
    return `<span class="status-badge ${map[status] || 'st-draft'}">${esc(status)}</span>`;
  }
  function statusText(status) { return statusBadge(status); }
  function fmtMinutes(m) {
    if (!m && m !== 0) return '—';
    const h = Math.floor(m / 60), mm = m % 60;
    if (h && mm) return `${h} 小时 ${mm} 分`;
    if (h) return `${h} 小时`;
    return `${mm} 分钟`;
  }
  function fmtSec(sec) {
    const m = Math.floor(sec / 60), s = sec % 60;
    return `${m}:${String(s).padStart(2, '0')}`;
  }
  function csvCell(v) {
    const s = String(v == null ? '' : v);
    return /[",\n]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s;
  }
  function exportCsv(filename, headers, rows) {
    const content = [headers, ...rows].map((r) => r.map(csvCell).join(',')).join('\r\n');
    U.downloadFile(filename, content, 'text/csv;charset=utf-8');
  }
  function dateSelectOptions(values, current) {
    return values.map((v) => `<option ${v === current ? 'selected' : ''}>${v}</option>`).join('');
  }

  /* ---------- 布局 ---------- */
  function navItem(item, active) {
    return `<a class="a-nav-item ${item.id === active ? 'active' : ''}" href="#/${item.id}" title="${item.label}">
      ${icon(item.icon, 17)}<span>${item.label}</span>
      ${item.badge ? `<span class="badge-dot">${item.badge}</span>` : ''}
    </a>`;
  }

  function layout(opts) {
    const { title, subtitle, actions = '', content, active } = opts;
    const [pageTitle, group] = TITLES[active] || [title, ''];
    app.innerHTML = `<div class="a-shell ${S.collapsed ? 'collapsed' : ''}" id="aShell">
      <aside class="a-side" id="aSide">
        <a class="a-brand" href="#/dashboard">
          <span class="brand-mark">${icon('layers', 18)}</span>
          <span class="a-brand-text"><span class="brand-name">云枢智学</span><span class="brand-sub">ADMIN CONSOLE</span></span>
        </a>
        <nav class="a-nav">
          ${MENU.map((g) => `<div class="a-nav-group">
            <div class="a-nav-label">${g.group}</div>
            ${g.items.map((it) => navItem(it, active)).join('')}
          </div>`).join('')}
        </nav>
        <div class="a-side-foot">
          <a class="a-back-front" href="../portal/index.html">${icon('external', 14)}<span>返回学员前台</span></a>
        </div>
      </aside>
      <div class="a-main">
        <header class="a-top">
          <button class="a-collapse" id="collapseBtn" title="展开/收起菜单">${icon('menu', 18)}</button>
          <div>
            <div class="page-title">${pageTitle}</div>
            <div class="page-crumb">管理控制台 ${icon('chevronRight', 11)} ${group} ${icon('chevronRight', 11)} <span style="color:var(--text-2)">${pageTitle}</span></div>
          </div>
          <div class="a-top-right">
            <button class="a-top-btn" id="notiBtn" title="通知">${icon('bell', 18)}<span class="noti-dot" id="notiDot">3</span></button>
            <button class="a-user" id="adminTrigger">
              <span class="avatar" style="width:30px;height:30px;font-size:11px;background:linear-gradient(135deg,#4f46e5,#7c3aed)">超</span>
              <span class="name">超级管理员</span>
              <span class="caret">${icon('chevronDown', 13)}</span>
            </button>
            <div class="a-drop" id="adminDrop">
              <div class="who"><b>超级管理员</b><span>admin · 全部权限</span></div>
              <a href="../portal/index.html">${icon('external', 15)} 返回学员前台</a>
              <a href="#/settings">${icon('settings', 15)} 系统设置</a>
              <div class="sep" style="height:1px;background:var(--line-2);margin:5px 0"></div>
              <button class="danger" id="adminLogout">${icon('logout', 15)} 退出登录</button>
            </div>
            <div class="noti-panel" id="notiPanel">
              <div class="noti-head"><span>通知</span><button id="markRead">全部已读</button></div>
              <div class="noti-item">
                <span class="ni" style="background:var(--warning-soft);color:var(--warning)">${icon('file', 14)}</span>
                <div><b>有 12 道题目等待审核</b><span>题库管理 · 5 分钟前</span></div>
              </div>
              <div class="noti-item">
                <span class="ni" style="background:var(--primary-soft);color:var(--primary)">${icon('users', 14)}</span>
                <div><b>新增 3 位注册学员</b><span>学员管理 · 1 小时前</span></div>
              </div>
              <div class="noti-item">
                <span class="ni" style="background:var(--success-soft);color:var(--success)">${icon('checkCircle', 14)}</span>
                <div><b>昨日数据报告已生成</b><span>数据看板 · 今天 08:00</span></div>
              </div>
            </div>
          </div>
        </header>
        <div class="a-content">
          <div class="a-page-head">
            <div><h1>${title}</h1>${subtitle ? `<p>${subtitle}</p>` : ''}</div>
            ${actions ? `<div class="actions">${actions}</div>` : ''}
          </div>
          ${content}
        </div>
      </div>
    </div>`;
    bindShell();
  }

  function bindShell() {
    document.getElementById('collapseBtn').addEventListener('click', () => {
      if (window.innerWidth <= 960) {
        document.getElementById('aSide').classList.toggle('mobile-open');
        return;
      }
      S.collapsed = !S.collapsed;
      U.store.set('admin_collapsed', S.collapsed);
      document.getElementById('aShell').classList.toggle('collapsed', S.collapsed);
    });
    const notiBtn = document.getElementById('notiBtn');
    const panel = document.getElementById('notiPanel');
    notiBtn.addEventListener('click', (e) => { e.stopPropagation(); panel.classList.toggle('show'); document.getElementById('adminDrop').classList.remove('show'); });
    document.getElementById('markRead')?.addEventListener('click', () => {
      document.getElementById('notiDot').style.display = 'none';
      panel.classList.remove('show');
      toast('通知已全部标记为已读', 'success');
    });
    const trigger = document.getElementById('adminTrigger');
    const drop = document.getElementById('adminDrop');
    trigger.addEventListener('click', (e) => { e.stopPropagation(); drop.classList.toggle('show'); panel.classList.remove('show'); });
    document.getElementById('adminLogout').addEventListener('click', async () => {
      drop.classList.remove('show');
      const ok = await U.confirmDialog({ title: '退出登录', message: '退出后需要重新登录才能进入管理后台，确定退出吗？', confirmText: '退出登录' });
      if (!ok) return;
      S.loggedIn = false;
      U.store.set('admin_logged', false);
      toast('已退出管理后台');
      go('#/login');
    });
  }

  /* 点击空白关闭下拉 */
  document.addEventListener('click', (e) => {
    if (!e.target.closest('.a-top-right')) {
      document.getElementById('adminDrop')?.classList.remove('show');
      document.getElementById('notiPanel')?.classList.remove('show');
    }
    const side = document.getElementById('aSide');
    if (side && window.innerWidth <= 960 && side.classList.contains('mobile-open') && !e.target.closest('.a-side') && !e.target.closest('#collapseBtn')) {
      side.classList.remove('mobile-open');
    }
  });

  /* ---------- 登录 ---------- */
  function renderLogin() {
    document.title = '登录 · 云枢智学管理后台';
    const locked = S.lockUntil > Date.now();
    app.innerHTML = `<div class="admin-login">
      <div class="admin-login-left">
        <div class="al-brand">
          <span class="brand-mark">${icon('layers', 20)}</span>
          <span><span class="brand-name">云枢智学</span><span class="brand-sub">YUNSHU AI</span></span>
          <span class="console-tag">管理控制台</span>
        </div>
        <div class="al-body">
          <h2>让优质内容，<br>被<span class="grad">更高效地</span>运营</h2>
          <p>统一管理学科、题库、课程与学习路线，追踪学员成长与 AI 面试数据，用数据驱动内容运营。</p>
          <div class="al-features">
            <div class="al-feature"><span class="ic">${icon('file', 15)}</span> 题库全生命周期管理与审核流转</div>
            <div class="al-feature"><span class="ic">${icon('book', 15)}</span> B 站课程与学习路线编排</div>
            <div class="al-feature"><span class="ic">${icon('chart', 15)}</span> 学员与面试数据一屏掌握</div>
            <div class="al-feature"><span class="ic">${icon('shield', 15)}</span> 基于角色的细粒度权限控制</div>
          </div>
        </div>
        <div class="al-foot">
          <a href="../portal/index.html">${icon('arrowLeft', 12)} 返回学员前台</a>
          <span>© 2026 云枢智学</span>
        </div>
      </div>
      <div class="admin-login-right">
        <div class="admin-login-card">
          <span class="badge badge-primary">${icon('shield', 12)} 管理员登录</span>
          <h1>欢迎回来</h1>
          <div class="sub">请使用管理员账号登录云枢智学管理后台</div>
          <div id="loginErrorHost">${locked ? `<div class="login-error">${icon('lock', 15)}<span>账号已锁定，请 ${Math.ceil((S.lockUntil - Date.now()) / 60000)} 分钟后重试</span></div>` : ''}</div>
          <form id="adminLoginForm" novalidate>
            <div class="field"><label>管理员账号 <span class="req">*</span></label>
              <div class="input-icon">${icon('user', 17)}<input class="input" id="adminAccount" placeholder="请输入管理员账号" autocomplete="username"></div>
            </div>
            <div class="field"><label>登录密码 <span class="req">*</span></label>
              <div class="input-icon">${icon('lock', 17)}<input class="input" id="adminPwd" type="password" placeholder="请输入登录密码" autocomplete="current-password">
                <button type="button" class="btn-icon input-action" id="eyeBtn">${icon('eye', 16)}</button></div>
            </div>
            <div class="login-option">
              <label class="check-line"><span class="checkbox checked" id="adminRemember">${icon('check', 11)}</span>记住登录状态</label>
              <button type="button" class="forgot-link" id="forgotAdmin">忘记密码？</button>
            </div>
            <button class="btn btn-primary btn-lg btn-block" type="submit" id="adminLoginBtn" ${locked ? 'disabled' : ''}>${icon('lock', 16)} 登 录</button>
          </form>
          <div class="demo-hint">${icon('info', 14)} 演示账号 <code>admin</code> / <code>admin123</code><button id="fillDemo">一键填入</button></div>
          <div class="login-back"><a href="../portal/index.html">${icon('arrowLeft', 12)} 返回学员前台</a></div>
        </div>
      </div>
    </div>`;

    const account = document.getElementById('adminAccount');
    const pwd = document.getElementById('adminPwd');
    document.getElementById('adminRemember').addEventListener('click', (e) => e.currentTarget.classList.toggle('checked'));
    document.getElementById('eyeBtn').addEventListener('click', (e) => {
      const show = pwd.type === 'password';
      pwd.type = show ? 'text' : 'password';
      e.currentTarget.innerHTML = icon(show ? 'eyeOff' : 'eye', 16);
    });
    document.getElementById('fillDemo').addEventListener('click', () => { account.value = 'admin'; pwd.value = 'admin123'; toast('已填入演示账号', 'info', 1600); });
    document.getElementById('forgotAdmin').addEventListener('click', () => {
      U.openModal({
        title: '忘记密码？', size: 'modal-sm',
        body: `<div class="tip" style="font-size:12.5px;padding:14px">${icon('info', 16)}<span>管理后台账号由超级管理员统一维护。请联系超级管理员为你重置密码，重置后会获得一个默认密码。</span></div>`,
        footer: `<button class="btn btn-ghost" data-close>知道了</button>`
      });
    });

    document.getElementById('adminLoginForm').addEventListener('submit', (e) => {
      e.preventDefault();
      if (S.lockUntil > Date.now()) {
        showLoginError(`账号已锁定，请 ${Math.ceil((S.lockUntil - Date.now()) / 60000)} 分钟后重试`);
        return;
      }
      const a = account.value.trim(), p = pwd.value;
      if (!a || !p) {
        showLoginError(!a ? '请输入管理员账号' : '请输入登录密码');
        if (!a) U.shake(account); else U.shake(pwd);
        return;
      }
      if (a !== 'admin' || p !== 'admin123') {
        S.loginAttempts++;
        if (S.loginAttempts >= 5) {
          S.lockUntil = Date.now() + 5 * 60 * 1000;
          startLockCountdown();
          showLoginError('账号已锁定，请 5 分钟后重试');
          return;
        }
        showLoginError(`账号或密码错误，连续失败 5 次将锁定账号（当前失败 ${S.loginAttempts} 次）`);
        U.shake(pwd);
        return;
      }
      S.loginAttempts = 0;
      S.loggedIn = true;
      U.store.set('admin_logged', true);
      toast('登录成功，欢迎回来');
      go('#/dashboard');
    });
  }

  function showLoginError(msg) {
    const host = document.getElementById('loginErrorHost');
    if (!host) return;
    host.innerHTML = `<div class="login-error">${icon('alert', 15)}<span>${esc(msg)}</span></div>`;
  }

  let lockTimer = null;
  function startLockCountdown() {
    clearInterval(lockTimer);
    const btn = document.getElementById('adminLoginBtn');
    if (btn) btn.disabled = true;
    lockTimer = setInterval(() => {
      const left = S.lockUntil - Date.now();
      if (left <= 0) {
        clearInterval(lockTimer);
        S.loginAttempts = 0;
        if (document.getElementById('adminLoginBtn')) document.getElementById('adminLoginBtn').disabled = false;
        const host = document.getElementById('loginErrorHost');
        if (host) host.innerHTML = '';
        return;
      }
      const mins = Math.ceil(left / 60000);
      showLoginError(`账号已锁定，请 ${mins} 分钟后重试`);
    }, 1000);
  }

  /* ---------- 数据看板 ---------- */
  function lineChart(data, range) {
    const W = 720, H = 250, padL = 38, padR = 10, padT = 14, padB = 26;
    const max = Math.max(...data) * 1.12;
    const n = data.length;
    const px = (i) => padL + i * (W - padL - padR) / (n - 1);
    const py = (v) => H - padB - (v / max) * (H - padT - padB);
    const pts = data.map((v, i) => [px(i), py(v)]);
    const line = pts.map((p, i) => (i ? 'L' : 'M') + p[0].toFixed(1) + ' ' + p[1].toFixed(1)).join(' ');
    const area = `${line} L ${padL + (W - padL - padR)} ${H - padB} L ${padL} ${H - padB} Z`;
    const ticks = 4;
    let grid = '';
    for (let i = 0; i <= ticks; i++) {
      const y = padT + i * (H - padT - padB) / ticks;
      const val = Math.round(max * (1 - i / ticks));
      grid += `<line x1="${padL}" y1="${y}" x2="${W - padR}" y2="${y}" class="line-grid"/>`;
      grid += `<text x="${padL - 8}" y="${y + 3}" text-anchor="end" class="line-axis">${val}</text>`;
    }
    const labelsIdx = range === '7' ? data.map((_, i) => i) : [0, Math.round((n - 1) * .25), Math.round((n - 1) * .5), Math.round((n - 1) * .75), n - 1];
    const labelEls = labelsIdx.map((i) => {
      const d = new Date(PortalDate());
      d.setDate(d.getDate() - (n - 1 - i));
      const label = `${d.getMonth() + 1}-${String(d.getDate()).padStart(2, '0')}`;
      return `<text x="${px(i)}" y="${H - 6}" text-anchor="middle" class="line-axis">${label}</text>`;
    }).join('');
    const dots = pts.map((p, i) => `<circle cx="${p[0]}" cy="${p[1]}" r="3" class="line-dot"><title>${data[i]}</title></circle>`).join('');
    return `<svg viewBox="0 0 ${W} ${H}" class="line-svg" preserveAspectRatio="none">
      <defs><linearGradient id="areaGrad" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="#6366f1" stop-opacity=".22"/>
        <stop offset="100%" stop-color="#6366f1" stop-opacity="0"/>
      </linearGradient></defs>
      ${grid}
      <path d="${area}" class="line-area"/>
      <path d="${line}" class="line-path"/>
      ${dots}
      ${labelEls}
    </svg>`;
  }
  function PortalDate() { return '2026-12-09T00:00:00'; }

  function renderDashboard(parts) {
    document.title = '数据看板 · 云枢智学管理后台';
    const data = DB.dashboard.userGrowth[S.dashRange] || DB.dashboard.userGrowth['7'];
    const total = data.reduce((a, b) => a + b, 0);
    const last = data[data.length - 1];
    const prev = data[data.length - 2] || 0;
    const growth = prev ? Math.round((last - prev) / prev * 100) : 0;
    const maxDist = Math.max(...DB.dashboard.subjectDist.map((s) => s.value));
    const growthColor = growth > 0 ? 'var(--success)' : growth < 0 ? 'var(--danger)' : 'var(--warning)';
    const growthIcon = growth > 0 ? 'arrowUp' : growth < 0 ? 'arrowDown' : 'minus';

    const content = `
      <div class="a-stats">
        ${[
          ['学科数量', '8', '个', 'chart', 'var(--primary-soft)', 'var(--primary)', '较上月 +1', 'up'],
          ['题目数量', DB.allQuestions.length, '道', 'file', 'var(--info-soft)', 'var(--info)', '本周新增 6 道', 'up'],
          ['注册用户', '1,286', '人', 'users', '#f0fdf4', '#16a34a', '近 7 天 +' + data.slice(-7).reduce((a, b) => a + b, 0), 'up'],
          ['AI 面试次数', '3,642', '次', 'mic', '#fff7ed', '#ea580c', '较上周 +12.6%', 'up']
        ].map(([label, num, unit, ic, bg, fg, trend, dir]) => `
          <div class="a-stat">
            <div class="as-top"><span class="as-label">${label}</span><span class="as-ico" style="background:${bg};color:${fg}">${icon(ic, 18)}</span></div>
            <div class="as-num">${num}<small>${unit}</small></div>
            <div class="as-trend ${dir}">${icon('arrowUp', 11)} ${trend}</div>
          </div>`).join('')}
      </div>

      <div class="dash-grid">
        <div class="a-panel">
          <div class="a-panel-head">
            <span class="t">${icon('chart', 16)} 用户增长趋势</span>
            <div class="seg">
              ${['7', '30', '90'].map((r) => `<button data-range="${r}" class="${S.dashRange === r ? 'active' : ''}">${r} 天</button>`).join('')}
            </div>
          </div>
          <div class="a-panel-body">
            <div class="row-between" style="margin-bottom:12px">
              <div><span class="text-3 small">区间新增注册</span><div style="font-size:22px;font-weight:800;color:var(--ink)">+${total} <span class="small" style="color:${growthColor};font-weight:600;display:inline-flex;align-items:center;gap:3px">${icon(growthIcon, 12)} ${growth > 0 ? '+' : ''}${growth}%</span></div></div>
              <div class="chart-legend"><span><i></i>注册用户</span></div>
            </div>
            <div id="chartHost">${lineChart(data, S.dashRange)}</div>
          </div>
        </div>
        <div class="a-panel">
          <div class="a-panel-head"><span class="t">${icon('zap', 16)} 快捷操作</span></div>
          <div class="a-panel-body" style="padding:14px">
            <div class="quick-acts">
              <a class="quick-act" href="#/routes"><span class="qa-ic">${icon('route', 16)}</span><span><b>管理学习路线</b><span>编排课程与学习顺序</span></span><span class="arrow">${icon('chevronRight', 15)}</span></a>
              <a class="quick-act" href="#/routes/new"><span class="qa-ic">${icon('plus', 16)}</span><span><b>创建新路线</b><span>从课程库挑选课程</span></span><span class="arrow">${icon('chevronRight', 15)}</span></a>
              <a class="quick-act" href="#/courses"><span class="qa-ic">${icon('play', 16)}</span><span><b>B站课程库</b><span>维护课程与批量导入</span></span><span class="arrow">${icon('chevronRight', 15)}</span></a>
              <a class="quick-act" href="#/questions"><span class="qa-ic">${icon('file', 16)}</span><span><b>审核待处理题目</b><span>当前有 12 道待审核</span></span><span class="arrow">${icon('chevronRight', 15)}</span></a>
            </div>
          </div>
        </div>
      </div>

      <div class="dash-grid-2">
        <div class="a-panel">
          <div class="a-panel-head"><span class="t">${icon('pie', 16)} 题目学科分布</span><span class="text-3 small">共 ${DB.allQuestions.length} 道</span></div>
          <div class="a-panel-body">
            <div class="dist-list">
              ${DB.dashboard.subjectDist.map((s) => `
                <div class="dist-row">
                  <span class="dl"><span class="dotc" style="background:${s.color}"></span>${s.name}</span>
                  <span class="db"><i style="width:${Math.round(s.value / maxDist * 100)}%;background:${s.color}"></i></span>
                  <span class="dv">${s.value}</span>
                </div>`).join('')}
            </div>
          </div>
        </div>
        <div class="a-panel">
          <div class="a-panel-head"><span class="t">${icon('activity', 16)} 最近活动</span><a class="btn btn-text btn-sm" href="#/logs">查看全部 ${icon('arrowRight', 12)}</a></div>
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>用户</th><th>操作</th><th>详情</th><th>时间</th></tr></thead>
              <tbody>
                ${DB.recentActivities.map((a) => `<tr>
                  <td>${U.avatar(a.user, 26)}</td>
                  <td><span class="badge ${a.action.includes('删') ? 'badge-danger' : a.action.includes('审') ? 'badge-warning' : 'badge-primary'}">${esc(a.action)}</span></td>
                  <td style="font-size:12px;color:var(--text-2);max-width:220px" class="truncate">${esc(a.detail)}</td>
                  <td class="text-3 small nowrap">${esc(a.time)}</td>
                </tr>`).join('')}
              </tbody>
            </table>
          </div>
        </div>
      </div>`;

    layout({
      title: '数据看板', subtitle: '平台核心数据概览，掌握内容与学员的最新动态。', active: 'dashboard', content,
      actions: `<span class="text-3 small" style="display:flex;align-items:center;gap:6px">${icon('clock', 13)} 数据更新于 2026-12-09 09:20</span><button class="btn btn-ghost btn-sm" id="refreshDash">${icon('refresh', 14)} 刷新数据</button>`
    });

    document.querySelectorAll('[data-range]').forEach((b) => b.addEventListener('click', () => {
      S.dashRange = b.dataset.range;
      document.querySelectorAll('[data-range]').forEach((x) => x.classList.toggle('active', x === b));
      const d = DB.dashboard.userGrowth[S.dashRange];
      document.getElementById('chartHost').innerHTML = lineChart(d, S.dashRange);
    }));
    document.getElementById('refreshDash').addEventListener('click', () => { toast('数据已刷新', 'success'); renderDashboard(); });
  }

  /* ---------- 路由 ---------- */
  function parseHash() {
    const raw = location.hash.replace(/^#\/?/, '') || '';
    const parts = raw.split('/').filter(Boolean);
    return { name: parts[0] || '', parts };
  }
  function render() {
    clearInterval(lockTimer);
    const { name, parts } = parseHash();
    const logged = S.loggedIn;
    if (!name) { location.hash = logged ? '#/dashboard' : '#/login'; return; }
    if (name === 'login') {
      if (logged) { location.hash = '#/dashboard'; return; }
      renderLogin();
      return;
    }
    if (!logged) { location.hash = '#/login'; return; }
    const fn = pages[name];
    if (!fn) { location.hash = '#/dashboard'; return; }
    fn(parts);
    window.scrollTo(0, 0);
  }

  window.addEventListener('hashchange', render);
  window.addEventListener('DOMContentLoaded', render);

  page('dashboard', renderDashboard);

  global.Admin = {
    S, page, go, render, layout, statusBadge, statusText, fmtMinutes, fmtSec,
    exportCsv, dateSelectOptions, icon, esc, toast, U, app
  };
})(window);
