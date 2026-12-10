/* ============================================================
   云枢智学 · 学员端核心（路由 / 导航 / 账号 / 个人中心）
   ============================================================ */
(function (global) {
  'use strict';
  const U = global.UI;
  const { icon, esc, toast } = U;

  const app = document.getElementById('app');
  const pages = {};
  const intervals = new Set();

  const TODAY = '2026-12-09';

  const S = {
    loggedIn: true,
    authTab: 'account',
    authMode: 'login',
    forgotStep: 1,
    bankSubject: 'ai-agent',
    bankView: 'stages',
    bankStage: null,
    bankFilters: { type: '全部', diff: '全部', kw: '' },
    pendingPractice: null,
    practice: null,
    guideSeen: U.store.get('guide_seen', false),
    mistakes: JSON.parse(JSON.stringify(DB.mistakeItems)),
    mcFilter: { status: '全部', category: '全部分类', time: '全部', sort: '最近答错' },
    mcSelected: new Set(),
    redo: null,
    learned: U.store.get('learned_courses', ['c3']),
    routeSubject: 'ai-agent',
    routeId: U.store.get('last_route', 'r1'),
    learnedOpen: {},
    ivConfig: U.store.get('iv_config', { direction: 'AI应用与智能体开发', difficulty: '中等', count: 10 }),
    interview: null,
    report: null,
    ivPage: 1,
    voiceOn: U.store.get('voice_on', true),
    extraReports: U.store.get('extra_reports', [])
  };

  /* ---------- 站点品牌（D4-23：跟随后台「系统设置」，描述不参与联动） ---------- */
  function site() {
    const s = U.store.get('admin_settings', {}) || {};
    return {
      name: (s.name || '').trim() || '云枢智学',
      logo: s.logo || ''
    };
  }
  function brandMarkup() {
    const s = site();
    return s.logo
      ? `<img src="${s.logo}" alt="${esc(s.name)}" style="width:32px;height:32px;border-radius:9px;object-fit:cover">`
      : `<span class="brand-mark">${icon('layers', 21)}</span>`;
  }

  /* ---------- 工具 ---------- */
  function addInterval(fn, ms) {
    const id = setInterval(fn, ms);
    intervals.add(id);
    return id;
  }
  function clearIntervals() {
    intervals.forEach((id) => clearInterval(id));
    intervals.clear();
    stopSpeak();
  }
  function go(hash) {
    if (location.hash === '#' + hash) render();
    else location.hash = hash;
  }
  const letter = (i) => 'ABCDEF'[i] || String(i + 1);
  const shuffle = (arr) => {
    const a = arr.slice();
    for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; }
    return a;
  };
  const durationText = (m) => {
    if (!m) return '—';
    const h = Math.floor(m / 60), mm = m % 60;
    if (h && mm) return h + ' 小时 ' + mm + ' 分';
    if (h) return h + ' 小时';
    return mm + ' 分钟';
  };
  const dateAdd = (dateStr, delta) => {
    const d = new Date(dateStr + 'T00:00:00');
    d.setDate(d.getDate() + delta);
    return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
  };
  const nowTime = () => {
    const d = new Date();
    return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
  };
  const dirIcons = {
    'AI应用与智能体开发': '🤖', 'AI大模型开发': '🧠', 'AI具身智能机器人开发': '🦾',
    'AI嵌入式_机器人开发': '🔌', 'AI测试': '🧪', 'AI运维': '🛠️', 'AI视觉设计': '🎨', 'AI视频与短剧创作': '🎬'
  };
  const difficultyColor = { '简单': '#10b981', '中等': '#f59e0b', '困难': '#ef4444' };

  /* ---------- 语音 ---------- */
  function speak(text) {
    if (!S.voiceOn || !('speechSynthesis' in window)) return;
    try {
      speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(text.replace(/[（(].*?[)）]/g, '').slice(0, 220));
      u.lang = 'zh-CN'; u.rate = 1.04; u.pitch = 1;
      const voices = speechSynthesis.getVoices();
      const zh = voices.find((v) => /zh[-_]CN|Chinese/i.test(v.lang));
      if (zh) u.voice = zh;
      speechSynthesis.speak(u);
    } catch (e) {}
  }
  function stopSpeak() { try { if ('speechSynthesis' in window) speechSynthesis.cancel(); } catch (e) {} }

  /* ---------- 登录态 ---------- */
  function requireLogin() {
    if (S.loggedIn) return true;
    toast('请先登录后再继续', 'warning');
    go('#/login');
    return false;
  }

  /* ---------- 导航 / 页脚 ---------- */
  function nav(active) {
    return `
    <header class="p-nav">
      <div class="container p-nav-inner">
        <a class="brand" href="#/home" aria-label="${esc(site().name)}首页">
          ${brandMarkup()}
          <span><span class="brand-name">${esc(site().name)}</span><span class="brand-sub">YUNSHU AI</span></span>
        </a>
        <nav class="p-links">
          <a class="p-link ${active === 'home' ? 'active' : ''}" href="#/home">首页</a>
          <a class="p-link ${active === 'routes' ? 'active' : ''}" href="#/routes">学习路线</a>
          <a class="p-link ${active === 'bank' ? 'active' : ''}" href="#/bank">题库</a>
          <a class="p-link ${active === 'interview' ? 'active' : ''}" href="#/interview">AI 面试</a>
        </nav>
        <div class="p-nav-right">
          ${active === 'home' ? `<a class="btn btn-primary btn-sm" href="#/interview" style="height:36px;padding:0 15px">${icon('sparkles', 14)} 开始 AI 面试</a>` : ''}
          <div class="user-menu" id="userMenu">
            <button class="user-trigger" id="userTrigger" aria-haspopup="true" aria-expanded="false">
              <span class="avatar" style="width:32px;height:32px;font-size:13px;background:${DB.profile.avatarColor}">${esc(DB.profile.name.trim().slice(0, 1) || '学')}</span>
              <span class="name">${esc(DB.profile.name)}</span>
              <span class="caret">${icon('chevronDown', 14)}</span>
            </button>
            <div class="user-drop" role="menu">
              <div class="who"><b>${esc(DB.profile.name)}</b><span>学员 · 已连续学习 ${DB.profile.studyDays} 天</span></div>
              <a href="#/profile">${icon('user', 16)} 个人中心</a>
              <a href="#/mistakes">${icon('book', 16)} 我的错题</a>
              <a href="#/interview/records">${icon('mic', 16)} 面试记录</a>
              <div class="sep"></div>
              <button class="danger" data-logout>${icon('logout', 16)} 退出登录</button>
            </div>
          </div>
        </div>
      </div>
    </header>`;
  }

  function footer() {
    return `
    <footer class="p-footer">
      <div class="container">
        <div class="footer-grid">
          <div class="footer-brand">
            <a class="brand" href="#/home">
              ${brandMarkup()}
              <span><span class="brand-name">${esc(site().name)}</span><span class="brand-sub">YUNSHU AI</span></span>
            </a>
            <p>AI 赋能的智能面试训练平台。从刷题、错题到模拟面试，让每一次练习都更接近理想 Offer。</p>
          </div>
          <div class="footer-col">
            <h5>产品</h5>
            <a href="#/routes">学习路线</a>
            <a href="#/bank">题库中心</a>
            <a href="#/interview">AI 面试</a>
          </div>
          <div class="footer-col">
            <h5>支持</h5>
            <a href="javascript:void(0)" data-toast="帮助中心将在后续版本开放">帮助中心</a>
            <a href="javascript:void(0)" data-toast="意见反馈入口将在后续版本开放">意见反馈</a>
            <a href="javascript:void(0)" data-toast="联系我们：hello@yunshu.ai">联系我们</a>
          </div>
          <div class="footer-col">
            <h5>关于</h5>
            <a href="javascript:void(0)" data-toast="关于我们页面将在后续版本开放">关于我们</a>
            <a href="javascript:void(0)" data-toast="用户协议页面将在后续版本开放">用户协议</a>
            <a href="javascript:void(0)" data-toast="隐私政策页面将在后续版本开放">隐私政策</a>
          </div>
        </div>
        <div class="footer-bottom">
          <span>© 2026 ${esc(site().name)} · 本页面为交互原型，数据均为演示内容</span>
          <a class="admin-entry" href="../admin/index.html#/login">${icon('shield', 13)} 管理后台</a>
        </div>
      </div>
    </footer>`;
  }

  function bindNav() {
    const menu = document.getElementById('userMenu');
    if (!menu) return;
    const trigger = document.getElementById('userTrigger');
    trigger.addEventListener('click', (e) => {
      e.stopPropagation();
      menu.classList.toggle('open');
      trigger.setAttribute('aria-expanded', menu.classList.contains('open'));
    });
    document.addEventListener('click', () => menu.classList.remove('open'), { once: true });
    menu.querySelector('[data-logout]')?.addEventListener('click', async () => {
      menu.classList.remove('open');
      const ok = await U.confirmDialog({
        title: '退出登录', message: '退出后需要重新登录才能继续学习，确定要退出吗？',
        confirmText: '退出登录', tone: 'danger'
      });
      if (ok) { S.loggedIn = false; toast('已安全退出'); go('#/login'); }
    });
  }

  function mount(content, active) {
    app.innerHTML = nav(active) + content + footer();
    bindNav();
  }

  function mountAuth(html) { app.innerHTML = html; }

  function pageHead(eyebrow, title, desc) {
    return `<div class="page-hero"><div class="container">
      ${eyebrow ? `<div class="eyebrow">${eyebrow}</div>` : ''}
      <h1>${title}</h1>
      ${desc ? `<p>${desc}</p>` : ''}
    </div></div>`;
  }

  /* ---------- 账号页 ---------- */
  function authSide(mode) {
    const content = {
      login: {
        title: '让每一次练习<br>都更接近 <span class="grad">Offer</span>',
        desc: '基于真实面试场景的 AI 模拟训练，帮助你系统刷题、精准补强、自信上场。',
        features: [
          ['book', '8 大技术方向、千道精选面试题'],
          ['sparkles', 'AI 面试官实时追问与多维评分'],
          ['chart', '能力雷达与个性化补强建议']
        ]
      },
      register: {
        title: '开启你的<br><span class="grad">AI 学习旅程</span>',
        desc: '创建账号，选择技术方向，从今天开始积累属于你的面试竞争力。'
      },
      forgot: {
        title: '找回账号<br><span class="grad">继续学习</span>',
        desc: '通过手机验证码重置密码，你的学习进度与错题记录都会完整保留。'
      }
    }[mode];
    const registerSteps = `
      <div class="auth-steps">
        <div class="auth-step on"><span class="dot">1</span><span class="txt"><b>创建账号</b><span>手机号验证并设置密码</span></span></div>
        <div class="auth-step"><span class="dot">2</span><span class="txt"><b>完善信息</b><span>设置昵称与选择技术方向</span></span></div>
        <div class="auth-step"><span class="dot">3</span><span class="txt"><b>开始训练</b><span>刷题、错题与 AI 模拟面试</span></span></div>
      </div>`;
    const features = content.features ? `<div class="auth-features">
      ${content.features.map(([ic, t]) => `<div class="auth-feature"><span class="ic">${icon(ic, 17)}</span>${t}</div>`).join('')}
    </div>` : '';
    return `<div class="auth-side">
      <a class="brand" href="#/home">
        ${brandMarkup()}
        <span><span class="brand-name">${esc(site().name)}</span><span class="brand-sub">YUNSHU AI</span></span>
      </a>
      <div class="auth-side-body">
        <h2>${content.title}</h2>
        <p>${content.desc}</p>
        ${mode === 'register' ? registerSteps : features}
      </div>
      <div class="auth-side-foot">
        <a href="#/home">${icon('arrowLeft', 13)} 返回学员前台</a>
      </div>
    </div>`;
  }

  function fieldError(input, msg) {
    if (!input) return;
    input.classList.add('is-error');
    const field = input.closest('.field');
    if (!field) return;
    field.querySelector('.form-error')?.remove();
    const el = document.createElement('div');
    el.className = 'form-error';
    el.innerHTML = `${icon('alert', 12)}<span>${esc(msg)}</span>`;
    field.appendChild(el);
    input.addEventListener('input', () => { input.classList.remove('is-error'); el.remove(); }, { once: true });
  }

  function bindCodeButton(root, selector, phoneSelector) {
    const btn = root.querySelector(selector);
    if (!btn) return;
    btn.addEventListener('click', () => {
      const phoneInput = phoneSelector ? root.querySelector(phoneSelector) : null;
      if (phoneInput) {
        const v = phoneInput.value.trim();
        if (!/^1\d{10}$/.test(v)) { fieldError(phoneInput, '请输入正确的 11 位手机号'); return; }
      }
      let n = 60;
      btn.disabled = true;
      btn.textContent = n + 's 后重发';
      toast('验证码已发送（演示：任意 6 位数字均可）', 'success');
      addInterval(() => {
        n--;
        if (n <= 0) { btn.disabled = false; btn.textContent = '获取验证码'; return; }
        btn.textContent = n + 's 后重发';
      }, 1000);
    });
  }

  function bindPasswordStrength(root) {
    const pwd = root.querySelector('#regPwd');
    const bars = root.querySelectorAll('.pwd-strength i');
    const lbl = root.querySelector('.pwd-strength .lbl');
    if (!pwd) return;
    pwd.addEventListener('input', () => {
      const v = pwd.value;
      let score = 0;
      if (v.length >= 6) score++;
      if (/[a-z]/.test(v) && /[A-Z]/.test(v)) score++;
      if (/\d/.test(v)) score++;
      if (/[^A-Za-z0-9]/.test(v)) score++;
      const level = v.length === 0 ? 0 : score <= 1 ? 1 : score <= 3 ? 2 : 3;
      bars.forEach((b, i) => {
        b.className = i < level ? 'on ' + (level === 1 ? 'weak' : level === 2 ? 'mid' : 'strong') : '';
      });
      if (lbl) lbl.textContent = level === 0 ? '' : level === 1 ? '弱' : level === 2 ? '中' : '强';
    });
  }

  function renderAuth(mode) {
    S.authMode = mode;
    clearIntervals();
    const isLogin = mode === 'login';
    const isRegister = mode === 'register';
    const isForgot = mode === 'forgot';

    let card = '';
    if (isLogin) {
      card = `
        <div class="auth-top"><h2>欢迎回来</h2><p>还没有账号？<a href="#/register">立即注册</a></p></div>
        <div class="auth-tabs">
          <button data-tab="account" class="${S.authTab === 'account' ? 'active' : ''}">账号密码登录</button>
          <button data-tab="code" class="${S.authTab === 'code' ? 'active' : ''}">手机验证码登录</button>
        </div>
        <form id="authForm" novalidate>
          ${S.authTab === 'account' ? `
            <div class="field"><label>手机号 / 邮箱 <span class="req">*</span></label>
              <div class="input-icon">${icon('user', 17)}<input class="input" id="loginAccount" placeholder="请输入手机号或邮箱" autocomplete="username"></div>
            </div>
            <div class="field"><label>密码 <span class="req">*</span></label>
              <div class="input-icon">${icon('lock', 17)}<input class="input" id="loginPwd" type="password" placeholder="请输入密码" autocomplete="current-password"><button type="button" class="btn-icon input-action" data-eye>${icon('eye', 16)}</button></div>
            </div>
          ` : `
            <div class="field"><label>手机号 <span class="req">*</span></label>
              <div class="input-icon">${icon('phone', 17)}<input class="input" id="loginPhone" placeholder="请输入 11 位手机号" inputmode="numeric"></div>
            </div>
            <div class="field"><label>验证码 <span class="req">*</span></label>
              <div class="code-row"><input class="input" id="loginCode" placeholder="请输入 6 位验证码" inputmode="numeric" maxlength="6"><button type="button" class="code-btn" id="loginCodeBtn">获取验证码</button></div>
            </div>
          `}
          <div class="auth-row">
            <label class="check-line"><span class="checkbox checked" id="rememberBox">${icon('check', 11)}</span>记住我</label>
            <a class="auth-link" href="javascript:void(0)" data-toast="找回密码暂未开放" data-toast-type="info">忘记密码？</a>
          </div>
          <button class="btn btn-primary btn-lg btn-block" type="submit">登 录</button>
        </form>
        <div class="auth-divider">其他登录方式</div>
        <div class="socials">
          <button class="social-btn" data-social="微信"><span class="s-ic social-wx">微</span>微信</button>
          <button class="social-btn" data-social="QQ"><span class="s-ic social-qq">Q</span>QQ</button>
          <button class="social-btn" data-social="GitHub"><span class="s-ic social-gh">GH</span>GitHub</button>
        </div>
        <div class="auth-foot">登录即代表同意 <a href="javascript:void(0)" data-toast="用户协议将在后续版本开放">《用户协议》</a> 与 <a href="javascript:void(0)" data-toast="隐私政策将在后续版本开放">《隐私政策》</a></div>`;
    } else if (isRegister) {
      card = `
        <div class="auth-top"><h2>创建你的账号</h2><p>已有账号？<a href="#/login">直接登录</a></p></div>
        <form id="authForm" novalidate>
          <div class="field"><label>手机号 <span class="req">*</span></label>
            <div class="input-icon">${icon('phone', 17)}<input class="input" id="regPhone" placeholder="请输入 11 位手机号" inputmode="numeric" maxlength="11"></div>
          </div>
          <div class="field"><label>验证码 <span class="req">*</span></label>
            <div class="code-row"><input class="input" id="regCode" placeholder="请输入 6 位验证码" inputmode="numeric" maxlength="6"><button type="button" class="code-btn" id="regCodeBtn">获取验证码</button></div>
          </div>
          <div class="field"><label>设置密码 <span class="req">*</span></label>
            <div class="input-icon">${icon('lock', 17)}<input class="input" id="regPwd" type="password" placeholder="6-20 位，建议包含字母、数字与符号" maxlength="20"><button type="button" class="btn-icon input-action" data-eye>${icon('eye', 16)}</button></div>
            <div class="pwd-strength"><i></i><i></i><i></i><span class="lbl"></span></div>
          </div>
          <div class="field"><label>确认密码 <span class="req">*</span></label>
            <div class="input-icon">${icon('lock', 17)}<input class="input" id="regPwd2" type="password" placeholder="请再次输入密码" maxlength="20"></div>
          </div>
          <label class="agree-row">
            <span class="checkbox" id="agreeBox">${icon('check', 11)}</span>
            <span>我已阅读并同意 <a href="javascript:void(0)" data-toast="用户协议将在后续版本开放">《用户协议》</a> 和 <a href="javascript:void(0)" data-toast="隐私政策将在后续版本开放">《隐私政策》</a></span>
          </label>
          <button class="btn btn-primary btn-lg btn-block" type="submit">创建账号</button>
        </form>
        <div class="auth-foot">注册成功后，我们会引导你完善资料并选择技术方向</div>`;
    } else {
      const step = S.forgotStep;
      card = `
        <div class="auth-top"><h2>找回密码</h2><p>通过手机号验证身份，重新设置登录密码</p></div>
        <div class="forgot-steps-bar">
          <div class="fs-item ${step === 1 ? 'on' : step > 1 ? 'done' : ''}"><span class="n">${step > 1 ? '✓' : '1'}</span>验证手机</div>
          <span class="fs-line"></span>
          <div class="fs-item ${step === 2 ? 'on' : step > 2 ? 'done' : ''}"><span class="n">${step > 2 ? '✓' : '2'}</span>重置密码</div>
          <span class="fs-line"></span>
          <div class="fs-item ${step === 3 ? 'on' : ''}"><span class="n">3</span>完成</div>
        </div>
        ${step === 1 ? `
          <form id="forgotForm1" novalidate>
            <div class="field"><label>手机号 <span class="req">*</span></label>
              <div class="input-icon">${icon('phone', 17)}<input class="input" id="fgPhone" placeholder="请输入注册手机号" inputmode="numeric" maxlength="11"></div>
            </div>
            <div class="field"><label>验证码 <span class="req">*</span></label>
              <div class="code-row"><input class="input" id="fgCode" placeholder="请输入 6 位验证码" inputmode="numeric" maxlength="6"><button type="button" class="code-btn" id="fgCodeBtn">获取验证码</button></div>
            </div>
            <button class="btn btn-primary btn-lg btn-block" type="submit">下一步</button>
          </form>
          <div class="auth-foot"><a href="#/login">${icon('arrowLeft', 13)} 返回登录</a></div>` : ''}
        ${step === 2 ? `
          <form id="forgotForm2" novalidate>
            <div class="field"><label>新密码 <span class="req">*</span></label>
              <div class="input-icon">${icon('lock', 17)}<input class="input" id="fgPwd" type="password" placeholder="至少 6 位" maxlength="20"><button type="button" class="btn-icon input-action" data-eye>${icon('eye', 16)}</button></div>
            </div>
            <div class="field"><label>确认新密码 <span class="req">*</span></label>
              <div class="input-icon">${icon('lock', 17)}<input class="input" id="fgPwd2" type="password" placeholder="请再次输入新密码" maxlength="20"></div>
            </div>
            <button class="btn btn-primary btn-lg btn-block" type="submit">重置密码</button>
          </form>
          <div class="auth-foot"><button class="btn-link" id="backStep1">${icon('arrowLeft', 13)} 上一步</button></div>` : ''}
        ${step === 3 ? `
          <div class="success-panel">
            <div class="big-ic">${icon('checkCircle', 32)}</div>
            <div class="h3">密码重置成功</div>
            <p class="text-3 small" style="margin-top:6px">请使用新密码登录，你的学习进度已保留</p>
            <a class="btn btn-primary btn-lg btn-block" href="#/login" style="margin-top:22px">立即登录</a>
          </div>` : ''}`;
    }

    mountAuth(`<div class="auth">
      ${authSide(mode)}
      <div class="auth-main"><div class="auth-card">${card}</div></div>
    </div>`);

    /* 交互绑定 */
    const root = app;
    if (isLogin) {
      root.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => {
        S.authTab = b.dataset.tab;
        renderAuth('login');
      }));
      root.querySelector('#rememberBox')?.addEventListener('click', (e) => e.currentTarget.classList.toggle('checked'));
      root.querySelectorAll('[data-social]').forEach((b) => b.addEventListener('click', () => toast(`${b.dataset.social} 登录暂未开放`, 'info')));
      bindCodeButton(root, '#loginCodeBtn', '#loginPhone');
      const form = root.querySelector('#authForm');
      form?.addEventListener('submit', (e) => {
        e.preventDefault();
        if (S.authTab === 'account') {
          const a = root.querySelector('#loginAccount');
          const p = root.querySelector('#loginPwd');
          let ok = true;
          if (!a.value.trim()) { fieldError(a, '请输入手机号或邮箱'); ok = false; }
          if (!p.value) { fieldError(p, '请输入密码'); ok = false; }
          if (!ok) return;
        } else {
          const ph = root.querySelector('#loginPhone');
          const c = root.querySelector('#loginCode');
          let ok = true;
          if (!/^1\d{10}$/.test(ph.value.trim())) { fieldError(ph, '请输入正确的 11 位手机号'); ok = false; }
          if (!/^\d{6}$/.test(c.value.trim())) { fieldError(c, '请输入 6 位验证码'); ok = false; }
          if (!ok) return;
        }
        S.loggedIn = true;
        toast('登录成功，欢迎回来！');
        go('#/home');
      });
    }
    if (isRegister) {
      bindCodeButton(root, '#regCodeBtn', '#regPhone');
      bindPasswordStrength(root);
      root.querySelector('#agreeBox')?.addEventListener('click', (e) => e.currentTarget.classList.toggle('checked'));
      const form = root.querySelector('#authForm');
      form?.addEventListener('submit', (e) => {
        e.preventDefault();
        const ph = root.querySelector('#regPhone');
        const code = root.querySelector('#regCode');
        const p1 = root.querySelector('#regPwd');
        const p2 = root.querySelector('#regPwd2');
        let ok = true;
        if (!/^1\d{10}$/.test(ph.value.trim())) { fieldError(ph, '请输入正确的 11 位手机号'); ok = false; }
        if (!/^\d{6}$/.test(code.value.trim())) { fieldError(code, '请输入 6 位验证码'); ok = false; }
        if (p1.value.length < 6 || p1.value.length > 20) { fieldError(p1, '密码长度需为 6-20 位'); ok = false; }
        if (p2.value !== p1.value) { fieldError(p2, '两次输入的密码不一致'); ok = false; }
        const agree = root.querySelector('#agreeBox');
        if (!agree.classList.contains('checked')) {
          toast('请先阅读并同意《用户协议》和《隐私政策》', 'warning');
          U.shake(agree.parentElement);
          ok = false;
        }
        if (!ok) return;
        S.loggedIn = true;
        toast('注册成功，已为你登录', 'success');
        go('#/home');
      });
    }
    if (isForgot) {
      bindCodeButton(root, '#fgCodeBtn', '#fgPhone');
      root.querySelector('#forgotForm1')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const ph = root.querySelector('#fgPhone');
        const c = root.querySelector('#fgCode');
        let ok = true;
        if (!/^1\d{10}$/.test(ph.value.trim())) { fieldError(ph, '请输入正确的 11 位手机号'); ok = false; }
        if (!/^\d{6}$/.test(c.value.trim())) { fieldError(c, '请输入 6 位验证码'); ok = false; }
        if (!ok) return;
        S.forgotStep = 2;
        renderAuth('forgot');
      });
      root.querySelector('#forgotForm2')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const p1 = root.querySelector('#fgPwd');
        const p2 = root.querySelector('#fgPwd2');
        let ok = true;
        if (p1.value.length < 6) { fieldError(p1, '新密码至少 6 位'); ok = false; }
        if (p2.value !== p1.value) { fieldError(p2, '两次输入的密码不一致'); ok = false; }
        if (!ok) return;
        S.forgotStep = 3;
        toast('密码重置成功');
        renderAuth('forgot');
      });
      root.querySelector('#backStep1')?.addEventListener('click', () => { S.forgotStep = 1; renderAuth('forgot'); });
    }
    /* 密码可见切换 */
    root.querySelectorAll('[data-eye]').forEach((b) => b.addEventListener('click', () => {
      const input = b.closest('.input-icon').querySelector('input');
      const show = input.type === 'password';
      input.type = show ? 'text' : 'password';
      b.innerHTML = icon(show ? 'eyeOff' : 'eye', 16);
    }));
  }

  /* ---------- 个人中心 ---------- */
  function renderProfile() {
    clearIntervals();
    const p = DB.profile;
    const initial = p.name.trim().slice(0, 1) || '学';
    const content = pageHead('个人中心', '我的学习空间', '维护个人资料，查看你的学习与面试数据。') + `
    <div class="page-body"><div class="container">
      <div class="profile-hero">
        <div class="ph-inner">
          <div class="profile-avatar">
            <span class="avatar" style="background:${p.avatarColor}" id="profileAvatar">${esc(initial)}</span>
            <span class="edit-badge">${icon('edit', 13)}</span>
          </div>
          <div>
            <h2>${esc(p.name)}</h2>
            <div class="ph-meta">
              <span class="role-chip">学员</span>
              <span>${esc(p.phone)}</span>
              <span>${esc(p.email)}</span>
              <span>加入于 ${p.joinedAt}</span>
            </div>
          </div>
          <div class="ph-stats">
            <div class="ph-stat"><b>${p.totalQuestions}</b><span>做题数</span></div>
            <div class="ph-stat"><b>${p.totalInterviews}</b><span>AI 面试</span></div>
            <div class="ph-stat"><b>${S.mistakes.filter((m) => !m.mastered).length}</b><span>待复习错题</span></div>
          </div>
        </div>
      </div>
      <div class="profile-grid">
        <div class="card profile-card">
          <div class="card-title">${icon('user', 17)} 基本信息</div>
          <div class="card-desc">这些信息会展示在你的学习空间中</div>
          <div class="avatar-upload">
            <span class="avatar" style="background:${p.avatarColor}" id="avatarPreview">${esc(initial)}</span>
            <div class="inf grow"><b>个人头像</b><span>支持 JPG、PNG，建议 200 × 200</span></div>
            <input type="file" id="avatarFile" accept="image/png,image/jpeg" hidden>
            <button class="btn btn-ghost btn-sm" id="uploadAvatar">${icon('upload', 14)} 上传头像</button>
          </div>
          <form id="profileForm" novalidate>
            <div class="form-grid">
              <div class="field"><label>用户名 <span class="req">*</span></label><input class="input" id="pfName" value="${esc(p.name)}" maxlength="20"></div>
              <div class="field"><label>手机号</label><input class="input" value="${esc(p.phone)}" readonly style="background:#fafbfd;color:var(--text-3)"><div class="hint">手机号不可修改，如需更换请联系客服</div></div>
              <div class="field"><label>邮箱</label><input class="input" id="pfEmail" type="email" value="${esc(p.email)}" placeholder="选填"></div>
              <div class="field"><label>性别</label>
                <div class="radio-group">
                  ${['男', '女', '保密'].map((g) => `<label data-gender="${g}"><span class="radio ${p.gender === g ? 'checked' : ''}"></span>${g}</label>`).join('')}
                </div>
              </div>
            </div>
            <div class="row" style="justify-content:flex-end;gap:10px">
              <button type="button" class="btn btn-ghost" id="resetProfile">重置</button>
              <button type="submit" class="btn btn-primary">保存修改</button>
            </div>
          </form>
        </div>
        <div class="profile-side">
          <div class="card profile-card">
            <div class="card-title">${icon('chart', 17)} 学习数据</div>
            <div class="card-desc">数据每日 0 点更新</div>
            <div class="data-tile"><span class="k">已完成题目</span><span class="v">${p.totalQuestions} <small>题</small></span></div>
            <div class="data-tile"><span class="k">平均正确率</span><span class="v" style="color:var(--success)">${p.accuracy}%</span></div>
            <div class="data-tile"><span class="k">AI 面试次数</span><span class="v">${p.totalInterviews} <small>次</small></span></div>
            <div class="data-tile"><span class="k">连续学习</span><span class="v" style="color:var(--accent)">${p.studyDays} <small>天</small></span></div>
          </div>
          <div class="tip-card">
            <h5>${icon('sparkles', 15)} 学习建议</h5>
            <p>你还有 ${S.mistakes.filter((m) => !m.mastered).length} 道错题待复习，建议先完成错题重做，再进行一次 AI 模拟面试检验效果。</p>
            <a class="btn btn-soft btn-sm" href="#/mistakes" style="margin-top:12px">去复习错题 ${icon('arrowRight', 13)}</a>
          </div>
        </div>
      </div>
    </div></div>`;
    mount(content, 'profile');

    let gender = p.gender;
    app.querySelectorAll('[data-gender]').forEach((l) => l.addEventListener('click', () => {
      gender = l.dataset.gender;
      app.querySelectorAll('[data-gender] .radio').forEach((r) => r.classList.remove('checked'));
      l.querySelector('.radio').classList.add('checked');
    }));
    const file = app.querySelector('#avatarFile');
    app.querySelector('#uploadAvatar').addEventListener('click', () => file.click());
    file.addEventListener('change', () => {
      const f = file.files[0];
      if (!f) return;
      if (!/image\/(png|jpeg)/.test(f.type)) { toast('仅支持 JPG / PNG 格式', 'error'); return; }
      const fr = new FileReader();
      fr.onload = () => {
        const img = `<img src="${fr.result}" alt="头像" style="width:100%;height:100%;object-fit:cover;border-radius:50%">`;
        app.querySelector('#avatarPreview').innerHTML = img;
        app.querySelector('#profileAvatar').innerHTML = img;
        toast('头像已更新（原型演示）');
      };
      fr.readAsDataURL(f);
    });
    app.querySelector('#resetProfile').addEventListener('click', () => {
      app.querySelector('#pfName').value = p.name;
      app.querySelector('#pfEmail').value = p.email;
      gender = p.gender;
      app.querySelectorAll('[data-gender] .radio').forEach((r) => r.classList.remove('checked'));
      app.querySelector(`[data-gender="${p.gender}"] .radio`).classList.add('checked');
      toast('已恢复到上次保存的内容', 'info');
    });
    app.querySelector('#profileForm').addEventListener('submit', (e) => {
      e.preventDefault();
      const name = app.querySelector('#pfName');
      if (!name.value.trim()) { fieldError(name, '用户名不能为空'); return; }
      p.name = name.value.trim();
      p.email = app.querySelector('#pfEmail').value.trim();
      p.gender = gender;
      toast('个人信息已保存');
      renderProfile();
    });
  }

  /* ---------- 路由 ---------- */
  function parseHash() {
    const raw = location.hash.replace(/^#\/?/, '') || 'home';
    const parts = raw.split('/').filter(Boolean);
    return { raw, parts, name: parts[0] || 'home' };
  }



  function render() {
    clearIntervals();
    clearTimeout(S.guideTimer);
    document.querySelectorAll('.guide-mask').forEach((el) => el.remove());
    const { parts, name } = parseHash();
    let target;
    if (name === 'interview') {
      const sub = parts[1];
      target = sub === 'session' ? 'iv-session' : sub === 'report' ? 'iv-report' : sub === 'records' ? 'iv-records' : 'iv-config';
    } else {
      target = { home: 'home', login: 'auth', register: 'auth', forgot: 'auth', profile: 'profile', bank: 'bank', practice: 'practice', mistakes: 'mistakes', routes: 'routes' }[name];
    }
    if (!target || !pages[target]) { location.hash = '#/home'; return; }
    // 本轮找回密码暂未开放（D4-23）：路由与契约保留，登录页仅提示
    if (name === 'forgot') { location.hash = '#/login'; toast('找回密码暂未开放', 'info'); return; }
    if (name === 'login' || name === 'register' || name === 'forgot') S.forgotStep = 1;
    const pageNames = {
      home: '首页', login: '登录', register: '注册', forgot: '找回密码', profile: '个人中心',
      bank: '题库中心', practice: '刷题练习', mistakes: '错题本', routes: '学习路线',
      interview: 'AI 模拟面试'
    };
    document.title = (pageNames[name] ? pageNames[name] + ' - ' : '') + site().name;
    const fav = document.querySelector('link[rel="icon"]');
    if (fav) fav.href = site().logo || '../assets/favicon.svg';
    window.scrollTo({ top: 0 });
    pages[target](parts);
  }

  /* ---------- 全局委托 ---------- */
  document.addEventListener('click', (e) => {
    const t = e.target.closest('[data-toast]');
    if (t) { e.preventDefault(); toast(t.dataset.toast, t.dataset.toastType || 'info'); }
  });

  /* ---------- 注册内建页面 ---------- */
  pages.auth = function (parts) {
    const mode = parts[0] === 'register' ? 'register' : parts[0] === 'forgot' ? 'forgot' : 'login';
    renderAuth(mode);
  };
  pages.profile = renderProfile;

  window.addEventListener('hashchange', render);
  window.addEventListener('DOMContentLoaded', render);

  global.Portal = {
    S, pages, page(name, fn) { pages[name] = fn; },
    go, render, nav, footer, mount, mountAuth, pageHead,
    addInterval, clearIntervals, speak, stopSpeak,
    letter, shuffle, durationText, dateAdd, nowTime, dirIcons, difficultyColor,
    fieldError, requireLogin,
    TODAY, U, icon, esc, toast
  };
})(window);
