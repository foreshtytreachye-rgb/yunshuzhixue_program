/* ============================================================
   云枢智学 · AI 模拟面试（配置 / 面试 / 报告 / 记录）
   ============================================================ */
(function () {
  'use strict';
  const P = window.Portal;
  const { icon, esc, toast, S, U } = P;
  const app = document.getElementById('app');
  const TOTAL_QUOTA = 5;

  const DIFF_DESC = {
    '简单': '基础面试，适合初次体验或校招',
    '中等': '进阶面试，适合有项目经验的求职者',
    '困难': '高级面试，适合资深工程师与架构方向'
  };
  const ABILITY_NAMES = DB.abilityNames;
  const STRENGTH_TEXT = {
    '专业知识': '对核心技术概念理解准确，术语使用规范。',
    '逻辑表达': '回答结构清晰，能够分层展开观点。',
    '项目经验': '能结合真实项目说明背景、做法与结果。',
    '问题拆解': '面对复杂问题能拆出关键子问题。',
    '沟通表达': '表达自然，重点突出，节奏感好。',
    '学习潜力': '对新技术保持关注，愿意尝试与复盘。'
  };
  const WEAK_TEXT = {
    '专业知识': ['部分核心概念的解释还不够准确，深度有待加强。', '建议围绕高频考点做主题式复习，并用一句话复述每个概念。'],
    '逻辑表达': ['回答层次感不足，信息点比较散。', '建议采用「结论先行 + 分点论证 + 总结」的结构组织回答。'],
    '项目经验': ['项目描述偏流程，缺少结果与个人贡献。', '建议用 STAR 法则补充背景、任务、行动与量化结果。'],
    '问题拆解': ['面对复杂问题时容易直接给结论。', '建议先复述问题、明确约束，再拆分关键子问题。'],
    '沟通表达': ['表达略显紧张，重点不够突出。', '建议先给结论，再用两到三个要点支撑。'],
    '学习潜力': ['对新技术的学习与实践描述较少。', '建议每周输出一次学习笔记或小实验，形成可讲述的积累。']
  };

  /* ---------- 配额 ---------- */
  function getQuota() {
    let q = U.store.get('iv_quota', { date: P.TODAY, used: 2 });
    if (!q || q.date !== P.TODAY) q = { date: P.TODAY, used: 0 };
    q.used = Math.min(TOTAL_QUOTA, Math.max(0, q.used || 0));
    return { used: q.used, total: TOTAL_QUOTA, left: TOTAL_QUOTA - q.used };
  }
  function consumeQuota() {
    const q = getQuota();
    U.store.set('iv_quota', { date: P.TODAY, used: Math.min(TOTAL_QUOTA, q.used + 1) });
  }

  function saveSession() { if (S.interview) U.store.set('interview_session', S.interview); }
  function avgScore(scores) {
    const valid = (scores || []).filter((n) => typeof n === 'number');
    if (!valid.length) return 0;
    return Math.round(valid.reduce((a, b) => a + b, 0) / valid.length * 10) / 10;
  }
  function fmtLeft(sec) {
    const m = Math.floor(Math.max(0, sec) / 60);
    const s = Math.max(0, sec) % 60;
    return String(m).padStart(2, '0') + ':' + String(s).padStart(2, '0');
  }
  function scoreColorOf(n) { return n >= 8 ? '#34d399' : n >= 6 ? '#fbbf24' : '#f87171'; }

  /* ================= 面试配置 ================= */
  P.page('iv-config', function () {
    if (!P.requireLogin()) return;
    P.clearIntervals();
    const c = S.ivConfig;
    const quota = getQuota();

    const content = P.pageHead('AI 模拟面试', '来一场真实的 AI 面试', '选择方向与难度，AI 面试官会实时追问、评分，并在结束后生成完整的能力报告。') + `
    <div class="page-body"><div class="container">
      <div class="iv-config-grid">
        <div class="card iv-form-card">
          <div class="iv-step-title"><span class="n">1</span><h4>选择技术方向</h4><span class="opt">单选</span></div>
          <div class="direction-grid">
            ${DB.directions.map((d) => `
              <button class="dir-option ${c.direction === d ? 'active' : ''}" data-dir="${d}">
                <span class="di">${P.dirIcons[d]}</span>
                <span class="dn">${d}</span>
                <span class="dcheck">${icon('check', 9)}</span>
              </button>`).join('')}
          </div>

          <div class="iv-step-title"><span class="n">2</span><h4>选择面试难度</h4><span class="opt">单选</span></div>
          <div class="diff-grid">
            ${['简单', '中等', '困难'].map((d) => `
              <button class="diff-option ${c.difficulty === d ? 'active' : ''}" data-diff="${d}">
                <div class="dt"><span class="dt-dot" style="background:${P.difficultyColor[d]}"></span>${d}<span style="font-size:10px;color:var(--text-3);font-weight:500">${d === '简单' ? '基础面试' : d === '中等' ? '进阶面试' : '高级面试'}</span></div>
                <p>${DIFF_DESC[d]}</p>
              </button>`).join('')}
          </div>

          <div class="iv-step-title"><span class="n">3</span><h4>面试设置</h4></div>
          <div class="iv-config-row">
            <span class="k">${icon('list', 15)} 面试题目数量</span>
            <select class="select" id="ivCount">
              ${[3, 5, 8, 10, 15].map((n) => `<option value="${n}" ${+c.count === n ? 'selected' : ''}>${n} 题${n === 10 ? '（推荐）' : ''}</option>`).join('')}
            </select>
          </div>
          <div class="iv-config-row">
            <span class="k">${icon('clock', 15)} 回答超时时间</span>
            <span class="fixed-val">5 分钟（固定）</span>
          </div>
        </div>

        <aside class="quota-card">
          <div class="q-head">${icon('sparkles', 16)} 今日面试配额</div>
          <div class="quota-dots">
            ${Array.from({ length: TOTAL_QUOTA }).map((_, i) => `<i class="${i < quota.used ? 'used' : ''}"></i>`).join('')}
          </div>
          <div class="quota-text">剩余 <b id="quotaLeft">${quota.left}</b> / ${TOTAL_QUOTA} 次 · 今日${quota.used ? `已用 ${quota.used} 次` : '尚未使用'}</div>
          <div class="quota-tip">每日限额 5 次，次日 0 点重置。开始一场面试将消耗 1 次配额。</div>
          <div class="iv-summary">
            <div class="row-item"><span>技术方向</span><b id="sumDir">${c.direction}</b></div>
            <div class="row-item"><span>面试难度</span><b id="sumDiff">${c.difficulty}</b></div>
            <div class="row-item"><span>题目数量</span><b id="sumCount">${c.count} 题</b></div>
            <div class="row-item"><span>回答限时</span><b>每题 5 分钟</b></div>
          </div>
          <div class="iv-ready">
            <button class="btn btn-primary btn-lg btn-block" id="startInterview" ${quota.left <= 0 ? 'disabled' : ''}>
              ${icon('mic', 17)} ${quota.left <= 0 ? '今日次数已用完' : '开始 AI 面试'}
            </button>
            <div class="hint">${icon('info', 12)} 开始后请保持专注，可随时结束并生成报告</div>
          </div>
        </aside>
      </div>
    </div></div>`;

    P.mount(content, 'interview');

    app.querySelectorAll('[data-dir]').forEach((b) => b.addEventListener('click', () => {
      S.ivConfig.direction = b.dataset.dir;
      U.store.set('iv_config', S.ivConfig);
      app.querySelectorAll('[data-dir]').forEach((x) => x.classList.toggle('active', x === b));
      app.querySelector('#sumDir').textContent = S.ivConfig.direction;
    }));
    app.querySelectorAll('[data-diff]').forEach((b) => b.addEventListener('click', () => {
      S.ivConfig.difficulty = b.dataset.diff;
      U.store.set('iv_config', S.ivConfig);
      app.querySelectorAll('[data-diff]').forEach((x) => x.classList.toggle('active', x === b));
      app.querySelector('#sumDiff').textContent = S.ivConfig.difficulty;
    }));
    app.querySelector('#ivCount').addEventListener('change', (e) => {
      S.ivConfig.count = +e.target.value;
      U.store.set('iv_config', S.ivConfig);
      app.querySelector('#sumCount').textContent = S.ivConfig.count + ' 题';
    });
    app.querySelector('#startInterview').addEventListener('click', () => beginInterview({ ...S.ivConfig }));
  });

  function showResumeInterview(saved) {
    const answered = saved.answered || 0;
    U.openModal({
      title: '检测到未完成的面试',
      closable: false,
      body: `
        <div class="row gap-12" style="padding:16px;background:var(--bg);border-radius:12px">
          <span style="width:44px;height:44px;border-radius:12px;background:#fff;display:grid;place-items:center;color:var(--primary)">${icon('mic', 21)}</span>
          <div class="grow"><b style="font-size:14px;color:var(--ink)">${esc(saved.direction)} · ${esc(saved.difficulty)}难度</b>
            <div class="text-3 small" style="margin-top:3px">已完成 ${answered} / ${saved.count} 题 · 用时 ${U.fmtTime(saved.elapsed || 0)}</div>
          </div>
        </div>
        <div class="tip" style="margin-top:14px">${icon('info', 15)}<span>继续上次面试不会重复消耗今日配额；重新开始将清空当前进度并消耗 1 次配额。</span></div>`,
      footer: `<button class="btn btn-ghost" data-restart>重新开始</button><button class="btn btn-primary" data-continue>${icon('play', 14)} 继续面试</button>`,
      onMount(el, close) {
        el.querySelector('[data-continue]').addEventListener('click', () => {
          close();
          saved.pending = false;
          if (typeof saved.answerLeft !== 'number' || saved.answerLeft <= 0) saved.answerLeft = 300;
          saved.timeoutHandled = false;
          S.interview = saved;
          P.go('#/interview/session');
        });
        el.querySelector('[data-restart]').addEventListener('click', () => {
          close();
          U.store.del('interview_session');
          beginInterview({ ...S.ivConfig }, true);
        });
      }
    });
  }

  function beginInterview(config, force) {
    if (!force) {
      const saved = U.store.get('interview_session', null);
      if (saved && saved.messages && saved.messages.length) { showResumeInterview(saved); return; }
    }
    const quota = getQuota();
    if (quota.left <= 0) {
      U.openModal({
        title: '今日 AI 面试次数已用完',
        size: 'modal-sm',
        body: `<div class="empty" style="padding:26px 10px 18px">
          <div class="emoji">🌙</div>
          <div class="et">今天的 5 次面试机会已用完</div>
          <div class="es">明天 0 点重置，先去复习一下错题吧</div>
        </div>`,
        footer: `<button class="btn btn-ghost" data-close>知道了</button><a class="btn btn-primary" href="#/mistakes">去复习错题</a>`
      });
      return;
    }
    createSession(config);
    consumeQuota();
    P.go('#/interview/session');
  }

  function createSession(config) {
    const direction = config.direction || DB.directions[0];
    const difficulty = config.difficulty || '中等';
    const count = +config.count || 10;
    const pool = DB.interviewPool(direction);
    const qs = pool.slice(0, count);
    const time = P.nowTime();
    const session = {
      id: 'iv_' + Date.now(),
      direction, difficulty, count,
      questions: qs,
      messages: [
        { role: 'ai', type: 'greeting', text: `你好，我是本次的 AI 面试官。本次面试方向是「${direction}」，难度为「${difficulty}」，共 ${count} 道题。请尽量用结构化的方式回答，我会在每道题后给出评分与反馈。`, time },
        { role: 'ai', type: 'question', qIndex: 0, text: `第 1 题（${qs[0].kind}）：${qs[0].text}`, time }
      ],
      answered: 0, scores: [], elapsed: 0, startedAt: Date.now(),
      pending: false, completionShown: false,
      answerLeft: 300, timeoutHandled: false,
      date: P.TODAY + ' ' + time
    };
    S.ivConfig = { direction, difficulty, count };
    U.store.set('iv_config', S.ivConfig);
    S.interview = session;
    saveSession();
  }

  /* ================= 面试进行中 ================= */
  P.page('iv-session', function () {
    if (!P.requireLogin()) return;
    if (!S.interview) {
      const saved = U.store.get('interview_session', null);
      if (saved && saved.messages && saved.messages.length) {
        saved.pending = false;
        if (typeof saved.answerLeft !== 'number' || saved.answerLeft <= 0) saved.answerLeft = 300;
        saved.timeoutHandled = false;
        S.interview = saved;
      } else {
        toast('请先配置并开始一场面试', 'info');
        P.go('#/interview');
        return;
      }
    }
    drawSession();
  });

  function questionLabel(i) {
    const q = S.interview.questions[i];
    return q ? q.text : '';
  }

  function renderMessage(m, i) {
    const ai = m.role === 'ai';
    if (ai) {
      const isQuestion = m.type === 'question';
      return `<div class="chat-row ai" ${isQuestion ? `data-qmsg="${m.qIndex}"` : ''}>
        <span class="chat-av">AI</span>
        <div class="chat-content">
          <div class="chat-name">AI 面试官 · ${esc(m.time || '')}</div>
          <div class="chat-bubble">${esc(m.text)}
            ${typeof m.score === 'number' ? `<div class="chat-score s${m.score >= 8 ? 8 : m.score >= 6 ? 6 : 0}">本题评分 <b>${m.score}</b>/10 <span class="bar"><i style="width:${m.score * 10}%"></i></span></div>` : ''}
          </div>
          <div class="chat-tools">
            <button data-replay="${i}">${icon('volume', 12)} 重播</button>
            ${isQuestion ? `<span>· 第 ${m.qIndex + 1} 题</span>` : ''}
          </div>
        </div>
      </div>`;
    }
    return `<div class="chat-row me">
      <span class="chat-av">林</span>
      <div class="chat-content">
        <div class="chat-name">我 · ${esc(m.time || '')}</div>
        <div class="chat-bubble">${esc(m.text)}</div>
      </div>
    </div>`;
  }

  function drawSession() {
    const s = S.interview;
    if (!s) return;
    const avg = avgScore(s.scores);
    const done = s.answered;
    const active = done < s.count ? done : -1;
    const pct = Math.round(done / s.count * 100);
    const completed = done >= s.count;

    app.innerHTML = `<div class="iv-shell">
      <header class="iv-top">
        <a class="brand" href="javascript:void(0)" id="exitIv" style="cursor:pointer">${icon('chevronLeft', 16)}</a>
        <div class="row gap-8" style="margin-left:-6px">
          <span class="brand-mark">${icon('layers', 17)}</span>
          <span class="brand-name">云枢智学</span>
        </div>
        <div class="divider-v"></div>
        <div class="iv-title"><b>AI 模拟面试</b><span class="badge">${esc(s.direction)}</span><span class="badge">${esc(s.difficulty)}</span></div>
        <div class="top-right">
          <span class="net"><span class="dot"></span><span>在线</span></span>
          <span class="iv-timer">${icon('clock', 13)}<span id="ivTimer">${U.fmtTime(s.elapsed)}</span></span>
          <button class="icon-btn ${S.voiceOn ? 'active' : ''}" id="voiceToggle" title="语音播报开关">${icon(S.voiceOn ? 'volume' : 'volumeOff', 16)}</button>
          <button class="icon-btn" id="toggleSide" title="展开/收起侧边栏">${icon('list', 16)}</button>
          <button class="btn btn-danger-soft btn-sm" id="endIv" style="background:rgba(239,68,68,.15);color:#fca5a5">结束面试</button>
        </div>
      </header>
      <div class="iv-body" id="ivBody">
        <main class="iv-chat-panel">
          <div class="iv-progress-strip">
            <span class="ips-item">已答 <b>${done}</b> / ${s.count}</span>
            <span class="sep"></span>
            <span class="ips-item">平均分 <b style="color:${avg ? scoreColorOf(avg) : 'var(--text-3)'}">${avg ? avg.toFixed(1) : '—'}</b></span>
            <span class="sep"></span>
            <span class="ips-item" style="flex:none">${icon('target', 13)} 进度 ${pct}%</span>
            <div class="progress"><span style="width:${pct}%"></span></div>
          </div>
          <div class="iv-chat" id="chatScroll">
            ${s.messages.map(renderMessage).join('')}
            ${s.pending ? `<div class="chat-row ai"><span class="chat-av">AI</span><div class="chat-content"><div class="chat-name">AI 面试官 · 正在分析</div><div class="chat-bubble" style="padding:0"><div class="typing"><i></i><i></i><i></i></div><div id="ivPhase" style="font-size:10.5px;color:var(--text-3);padding:0 16px 12px;text-align:center">AI 面试官正在分析你的回答...</div></div></div></div>` : ''}
          </div>
          ${completed ? `
            <div class="iv-input-wrap">
              <div class="row-between" style="padding:14px 16px;background:var(--success-soft);border:1px solid #d1fae5;border-radius:12px">
                <div class="row gap-10"><span style="color:var(--success)">${icon('checkCircle', 20)}</span><div><b style="font-size:13px;color:#047857">本次面试已全部完成</b><div class="small" style="color:#059669">AI 面试官已给出全部题目的评分，生成报告查看能力分析。</div></div></div>
                <button class="btn btn-success btn-sm" id="viewReport">查看面试报告</button>
              </div>
            </div>` : `
            <div class="iv-input-wrap">
              <div class="iv-input-box">
                <textarea id="ivInput" placeholder="${s.pending ? 'AI 面试官正在分析你的回答，请稍候…' : (active >= 0 ? '输入你的回答…（Enter 发送，Shift + Enter 换行）' : '输入你的回答…')}" ${s.pending ? 'disabled' : ''}></textarea>
                <div class="iv-input-tools">
                  <button class="tool" id="micBtn" title="语音输入">${icon('mic', 14)} 语音输入</button>
                  <span class="tool" style="cursor:default">${icon('clock', 14)} 本题剩余 <b id="answerLeft" style="color:${(s.answerLeft ?? 300) <= 60 ? 'var(--danger)' : 'var(--text-2)'};font-variant-numeric:tabular-nums">${fmtLeft(s.answerLeft ?? 300)}</b></span>
                  <button class="btn btn-primary btn-sm send" id="ivSend" ${s.pending ? 'disabled' : ''}>${icon('send', 13)} 发送</button>
                </div>
              </div>
              <div class="iv-input-foot"><span>AI 生成内容仅供训练参考 · 请勿输入敏感个人信息</span><span>第 ${done + 1} / ${s.count} 题</span></div>
            </div>`}
        </main>
        <aside class="iv-side-panel" id="ivSide">
          <div class="iv-side-card">
            <div class="ish">面试题目 <span>${done} / ${s.count} 已答</span></div>
            <div class="iv-q-list">
              ${s.questions.map((q, i) => {
                const sc = s.scores[i];
                return `<div class="iv-q-item ${i === active ? 'active' : ''} ${typeof sc === 'number' ? 'done' : ''}" data-jump-q="${i}">
                  <span class="qn">${typeof sc === 'number' ? '✓' : i + 1}</span>
                  <span class="qt">${esc(q.text)}</span>
                  <span class="qs" style="color:${typeof sc === 'number' ? scoreColorOf(sc) : 'var(--text-3)'}">${typeof sc === 'number' ? sc : '—'}</span>
                </div>`;
              }).join('')}
            </div>
          </div>
          <div class="iv-side-card">
            <div class="ish">面试统计</div>
            <div class="iv-stat-grid">
              <div class="iv-stat"><div class="k">已回答</div><div class="v">${done} <small>/ ${s.count}</small></div></div>
              <div class="iv-stat"><div class="k">总题数</div><div class="v">${s.count}</div></div>
              <div class="iv-stat"><div class="k">平均分</div><div class="v" style="color:${avg ? scoreColorOf(avg) : 'var(--text-3)'}">${avg ? avg.toFixed(1) : '—'}</div></div>
              <div class="iv-stat"><div class="k">用时</div><div class="v"><span id="sideElapsed">${U.fmtTime(s.elapsed)}</span></div></div>
            </div>
          </div>
          <div class="iv-side-card" style="padding:13px 15px;background:linear-gradient(135deg,#eef2ff,#ecfeff);border:0">
            <div style="font-size:11.5px;color:var(--text-2);line-height:1.7">${icon('sparkles', 13)} 提示：回答时先给结论，再分点展开，并结合具体项目或数据，会获得更高评分。</div>
          </div>
        </aside>
      </div>
    </div>`;

    /* 计时器（先清空旧计时） */
    P.clearIntervals();
    P.addInterval(() => {
      if (!S.interview || S.interview.id !== s.id) return;
      S.interview.elapsed++;
      const t1 = document.getElementById('ivTimer');
      const t2 = document.getElementById('sideElapsed');
      if (t1) t1.textContent = U.fmtTime(S.interview.elapsed);
      if (t2) t2.textContent = U.fmtTime(S.interview.elapsed);
      if (S.interview.answered < S.interview.count) {
        S.interview.answerLeft = Math.max(0, (S.interview.answerLeft ?? 300) - 1);
        const al = document.getElementById('answerLeft');
        if (al) {
          al.textContent = fmtLeft(S.interview.answerLeft);
          al.style.color = S.interview.answerLeft <= 60 ? 'var(--danger)' : 'var(--text-2)';
        }
        if (S.interview.answerLeft <= 0 && !S.interview.pending && !S.interview.timeoutHandled) {
          S.interview.timeoutHandled = true;
          const input = document.getElementById('ivInput');
          toast('本题作答时间已到，已自动提交', 'warning');
          handleAnswer((input && input.value.trim()) || '（本题超时，未作答）', true);
        }
      }
      if (S.interview.elapsed % 5 === 0) saveSession();
    }, 1000);

    const chat = document.getElementById('chatScroll');
    if (chat) chat.scrollTop = chat.scrollHeight;

    /* 事件 */
    document.getElementById('exitIv').addEventListener('click', async () => {
      const ok = await U.confirmDialog({
        title: '退出当前面试？', message: '退出后本次面试进度会保存，下次进入可以继续。', confirmText: '退出并保存', tone: 'warning'
      });
      if (!ok) return;
      saveSession();
      toast('面试进度已保存', 'success');
      P.go('#/interview');
    });
    document.getElementById('endIv').addEventListener('click', async () => {
      const ok = await U.confirmDialog({
        title: '结束本次面试？',
        message: `当前已完成 <b>${done} / ${s.count}</b> 题，结束后将根据已答内容生成面试报告，未答题目不再计分。`,
        confirmText: '结束并查看报告', tone: 'danger'
      });
      if (!ok) return;
      finishInterview();
    });
    document.getElementById('voiceToggle').addEventListener('click', () => {
      S.voiceOn = !S.voiceOn;
      U.store.set('voice_on', S.voiceOn);
      if (!S.voiceOn) P.stopSpeak();
      const b = document.getElementById('voiceToggle');
      b.classList.toggle('active', S.voiceOn);
      b.innerHTML = icon(S.voiceOn ? 'volume' : 'volumeOff', 16);
      toast(S.voiceOn ? '语音播报已开启' : '语音播报已关闭', 'info');
    });
    document.getElementById('toggleSide').addEventListener('click', () => {
      document.getElementById('ivBody').classList.toggle('side-collapsed');
    });
    document.querySelectorAll('[data-replay]').forEach((b) => b.addEventListener('click', () => {
      const m = s.messages[+b.dataset.replay];
      if (m) {
        if (!S.voiceOn) { S.voiceOn = true; U.store.set('voice_on', true); }
        P.speak(m.text);
        toast('正在朗读该条消息', 'info', 1600);
      }
    }));
    document.querySelectorAll('[data-jump-q]').forEach((b) => b.addEventListener('click', () => {
      const qi = +b.dataset.jumpQ;
      const target = document.querySelector(`[data-qmsg="${qi}"]`);
      if (target) {
        target.scrollIntoView({ behavior: 'smooth', block: 'center' });
        target.animate([{ background: 'rgba(99,102,241,.08)' }, { background: 'transparent' }], { duration: 1400 });
      } else {
        const c = document.getElementById('chatScroll');
        if (c) c.scrollTo({ top: c.scrollHeight, behavior: 'smooth' });
      }
    }));

    if (!completed) {
      const input = document.getElementById('ivInput');
      const send = document.getElementById('ivSend');
      const sendNow = () => {
        const text = input.value.trim();
        if (!text) { toast('请先输入你的回答', 'warning'); input.focus(); return; }
        handleAnswer(text);
      };
      send.addEventListener('click', sendNow);
      input.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendNow(); }
      });
      input.addEventListener('input', () => {
        input.style.height = 'auto';
        input.style.height = Math.min(140, input.scrollHeight) + 'px';
      });
      document.getElementById('micBtn').addEventListener('click', () => startMic(input));
      setTimeout(() => input.focus(), 120);
    }
    if (completed) {
      document.getElementById('viewReport').addEventListener('click', () => finishInterview());
    }

    /* 已完成且未展示过弹窗 */
    if (completed && !s.completionShown) {
      s.completionShown = true;
      saveSession();
      setTimeout(showCompletion, 450);
    }
  }

  function showCompletion() {
    const s = S.interview;
    if (!s) return;
    const avg = avgScore(s.scores);
    U.openModal({
      title: '面试已完成',
      desc: 'AI 面试官已完成全部题目的分析与评分',
      body: `<div style="text-align:center;padding:4px 0 10px">
        <div style="font-size:44px;font-weight:800;color:${scoreColorOf(avg)};line-height:1.1">${avg.toFixed(1)}<span style="font-size:14px;color:var(--text-3);font-weight:500"> / 10</span></div>
        <div class="text-3 small" style="margin-top:4px">综合评分</div>
        <div class="row" style="justify-content:center;gap:22px;margin-top:18px">
          <div><b style="font-size:17px;color:var(--ink)">${s.answered}</b><div class="tiny text-3">已答题数</div></div>
          <div><b style="font-size:17px;color:var(--ink)">${U.fmtTime(s.elapsed)}</b><div class="tiny text-3">面试用时</div></div>
          <div><b style="font-size:17px;color:var(--ink)">${s.difficulty}</b><div class="tiny text-3">面试难度</div></div>
        </div>
      </div>
      <div class="tip">${icon('sparkles', 15)}<span>报告包含能力分析、优缺点与个性化提升建议，建议认真查看后再安排下一次练习。</span></div>`,
      footer: `<button class="btn btn-ghost" data-close>稍后再看</button><button class="btn btn-primary" id="goReport">${icon('file', 14)} 查看面试报告</button>`,
      onMount(el, close) {
        el.querySelector('#goReport').addEventListener('click', () => { close(); finishInterview(); });
      }
    });
  }

  function handleAnswer(text, timedOut) {
    const s = S.interview;
    if (!s || s.pending || s.answered >= s.count) return;
    s.messages.push({ role: 'me', text, time: P.nowTime() });
    s.pending = true;
    saveSession();
    drawSession();
    [480, 960].forEach((delay, i) => setTimeout(() => {
      const el = document.getElementById('ivPhase');
      if (el) el.textContent = ['正在评分...', '面试官正在思考下一题...'][i];
    }, delay));

    setTimeout(() => {
      if (!S.interview || S.interview.id !== s.id) return;
      const idx = s.answered;
      const len = text.length;
      let score = len >= 120 ? 8 : len >= 70 ? 7 : len >= 30 ? 6 : 5;
      score += (DB.hash(text + s.id + idx) % 3) - 1;
      score = Math.max(3, Math.min(10, score));
      const feedback = score >= 8
        ? '回答完整、逻辑清晰，关键点覆盖到位。'
        : score >= 6
          ? '思路基本正确，但细节与结构化表达还有提升空间。'
          : '回答偏简略，建议围绕问题核心展开，并补充具体例子。';
      s.scores[idx] = score;
      s.answered++;
      s.messages.push({ role: 'ai', type: 'eval', score, text: `好的，本题得分 ${score} / 10。${feedback}`, time: P.nowTime() });
      let speakText = `本题得分 ${score} 分。${feedback}`;
      if (s.answered < s.count) {
        const nq = s.questions[s.answered];
        s.messages.push({ role: 'ai', type: 'question', qIndex: s.answered, text: `第 ${s.answered + 1} 题（${nq.kind}）：${nq.text}`, time: P.nowTime() });
        speakText += `下一题：${nq.text}`;
      } else {
        const closing = '好的，今天的面试就到这里。感谢你的参与，我正在为你整理面试报告，稍后可以查看各维度的能力分析与提升建议。';
        s.messages.push({ role: 'ai', type: 'closing', text: closing, time: P.nowTime() });
        speakText += closing;
      }
      s.pending = false;
      s.answerLeft = 300;
      s.timeoutHandled = false;
      saveSession();
      drawSession();
      P.speak(speakText);
      if (s.answered >= s.count && !s.completionShown) {
        s.completionShown = true;
        saveSession();
        setTimeout(showCompletion, 900);
      }
    }, 1250 + Math.random() * 500);
  }

  function startMic(input) {
    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    const btn = document.getElementById('micBtn');
    if (SR) {
      try {
        const rec = new SR();
        rec.lang = 'zh-CN';
        rec.interimResults = false;
        rec.maxAlternatives = 1;
        btn.classList.add('mic-on');
        input.placeholder = '正在聆听…请说出你的回答';
        rec.onresult = (e) => {
          const t = e.results[0][0].transcript;
          input.value = (input.value ? input.value + ' ' : '') + t;
          input.dispatchEvent(new Event('input'));
        };
        rec.onerror = () => { toast('语音识别失败，请检查麦克风权限', 'error'); };
        rec.onend = () => { btn.classList.remove('mic-on'); input.placeholder = '输入你的回答…（Enter 发送，Shift + Enter 换行）'; };
        rec.start();
        toast('正在聆听，请开始说话', 'info');
      } catch (e) { toast('当前浏览器无法启用语音识别', 'warning'); }
    } else {
      btn.classList.add('mic-on');
      input.placeholder = '正在模拟语音识别…';
      toast('当前浏览器不支持语音识别，已为你模拟输入', 'warning');
      setTimeout(() => {
        input.value = '我认为可以从方案设计、实现步骤和效果评估三个层面来说明。首先明确问题约束，再选择合适的方案并验证效果。';
        btn.classList.remove('mic-on');
        input.placeholder = '输入你的回答…（Enter 发送，Shift + Enter 换行）';
        input.dispatchEvent(new Event('input'));
        input.focus();
      }, 1200);
    }
  }

  /* ---------- 生成报告 ---------- */
  function computeTrend(overall, direction, id) {
    const pool = [...S.extraReports, ...DB.interviewHistory].filter((r) => r.id !== id && r.direction === direction);
    if (!pool.length) return null;
    const prev = pool[0];
    const diff = Math.round((overall - prev.score) * 10) / 10;
    return { dir: diff > 0.05 ? 'up' : diff < -0.05 ? 'down' : 'flat', diff, prevScore: prev.score };
  }

  function deriveReport(meta) {
    const overall = Math.round((meta.overall || 0) * 10) / 10;
    const abilities = (meta.abilities && meta.abilities.length === 6 ? meta.abilities : ABILITY_NAMES.map((_, i) => {
      const off = [0.4, 0.1, 0.6, -0.5, -0.1, 0.2][i];
      return Math.max(4, Math.min(10, Math.round((overall + off) * 10) / 10));
    }));
    const ranked = abilities.map((v, i) => ({ v, name: ABILITY_NAMES[i], i })).sort((a, b) => b.v - a.v);
    const pros = ranked.slice(0, 2).map((r) => ({ name: r.name, text: STRENGTH_TEXT[r.name] }));
    const cons = ranked.slice(-2).reverse().map((r) => ({ name: r.name, problem: WEAK_TEXT[r.name][0], advice: WEAK_TEXT[r.name][1] }));
    const direction = meta.direction;
    const trend = meta.trend !== undefined ? meta.trend : computeTrend(overall, direction, meta.id);
    return {
      ...meta,
      overall,
      abilities,
      pros,
      cons,
      trend,
      accuracy: Math.round(overall * 10),
      suggestions: [
        `优先补强「${ranked[ranked.length - 1].name}」，围绕${direction}整理 10 个高频问题的答题提纲。`,
        '回答时采用 STAR 结构：先讲背景与任务，再说明你的行动，最后用数据或结果收尾。',
        '把本次报告中的待提升项带回到真实项目或练习中验证，形成「练习 → 复盘 → 再练」的闭环。'
      ],
      recommendations: [
        { icon: 'book', title: '推荐题目', text: `回到题库完成「${direction}」相关的 2 个阶段练习，重点复盘错题。` },
        { icon: 'graduation', title: '推荐课程', text: '在学习路线中挑一门匹配薄弱维度的课程，学完并标记进度。' },
        { icon: 'mic', title: '推荐再次面试', text: '建议 3 天后以「中等」难度再测一次，与本报告对比成长趋势。' }
      ]
    };
  }

  function buildReportFromSession(session) {
    const scores = (session.scores || []).filter((n) => typeof n === 'number');
    const overall = scores.length ? avgScore(scores) : 0;
    const abilities = ABILITY_NAMES.map((_, i) => {
      const off = [0.5, 0.1, 0.7, -0.5, 0, 0.3][i];
      const jitter = ((DB.hash(session.id + i) % 7) - 3) / 10;
      return Math.max(3, Math.min(10, Math.round((overall + off + jitter) * 10) / 10));
    });
    return deriveReport({
      id: session.id,
      direction: session.direction,
      difficulty: session.difficulty,
      count: session.count,
      answered: session.answered,
      duration: session.elapsed,
      date: session.date || (P.TODAY + ' ' + P.nowTime()),
      overall,
      abilities,
      messages: session.messages,
      fromSession: true
    });
  }

  function buildReportFromRecord(rec) {
    return deriveReport({
      id: rec.id, direction: rec.direction, difficulty: rec.difficulty,
      count: rec.count, answered: rec.answered, duration: rec.duration,
      date: rec.date, overall: rec.score, abilities: rec.abilities,
      messages: rec.messages || null, fromSession: false
    });
  }

  function finishInterview() {
    const s = S.interview;
    if (!s) { P.go('#/interview/records'); return; }
    const report = buildReportFromSession(s);
    U.store.del('interview_session');
    S.interview = null;
    S.report = report;
    const meta = { ...report, messages: report.messages, fromSession: true };
    S.extraReports = [meta, ...S.extraReports.filter((r) => r.id !== report.id)].slice(0, 8);
    U.store.set('extra_reports', S.extraReports);
    U.store.set('last_report', report);
    toast('面试报告已生成', 'success');
    P.go('#/interview/report');
  }

  /* ================= 面试报告 ================= */
  P.page('iv-report', function () {
    if (!S.report) {
      S.report = U.store.get('last_report', null);
      if (!S.report && DB.interviewHistory.length) S.report = buildReportFromRecord(DB.interviewHistory[0]);
    }
    if (!S.report) { toast('暂无可查看的报告', 'info'); P.go('#/interview/records'); return; }
    const r = S.report;
    const color = scoreColorOf(r.overall);
    const trendPill = r.trend ? `<span class="trend-pill ${r.trend.dir === 'up' ? 'trend-up' : r.trend.dir === 'down' ? 'trend-down' : 'trend-flat'}">
      ${icon(r.trend.dir === 'up' ? 'arrowUp' : r.trend.dir === 'down' ? 'arrowDown' : 'minus', 12)}
      相比上次 ${r.trend.diff > 0 ? '+' : ''}${r.trend.diff.toFixed(1)}</span>` : '';

    const content = `
    <div class="page-body" style="padding-top:24px"><div class="container">
      <div class="report-head">
        <div class="rh-inner">
          <div class="rh-txt">
            <div class="eyebrow">AI INTERVIEW REPORT</div>
            <h1>${esc(r.direction)} · 面试报告</h1>
            <div class="rh-meta">
              <span>${icon('target', 13)} ${esc(r.difficulty)}难度</span>
              <span>${icon('calendar', 13)} ${esc(r.date)}</span>
              <span>${icon('list', 13)} ${r.count} 题 · 完成 ${r.answered} 题</span>
              <span>${icon('clock', 13)} 用时 ${U.fmtTime(r.duration)}</span>
              ${trendPill}
            </div>
          </div>
          <div class="report-score">
            ${U.ring(r.overall * 10, 142, 10, color, '#26304a', `<div style="text-align:center"><div style="font-size:36px;font-weight:800;color:#fff;line-height:1.1">${r.overall.toFixed(1)}</div><div style="font-size:10px;color:#94a3b8;margin-top:2px">综合评分 / 10</div></div>`)}
            <div class="rs-detail">
              <div class="rs-row">回答准确度 <b>${r.accuracy}%</b></div>
              <div class="rs-row">面试时长 <b>${U.fmtTime(r.duration)}</b></div>
              <div class="rs-row">答题数量 <b>${r.answered} / ${r.count}</b></div>
            </div>
          </div>
        </div>
      </div>

      <div class="report-grid">
        <div>
          <div class="card report-card">
            <div class="rc-title">${icon('chart', 17)} 能力分析 <span class="text-3 small" style="font-weight:500;margin-left:auto">共 6 个维度</span></div>
            <div class="ability-grid">
              ${ABILITY_NAMES.map((name, i) => {
                const v = r.abilities[i];
                const cls = v >= 8 ? 's8' : v >= 6 ? 's6' : 's0';
                return `<div class="ability-item ${cls}">
                  <div class="ab-top"><span>${name}</span><b>${v.toFixed(1)}</b></div>
                  <div class="progress"><span style="width:${v * 10}%"></span></div>
                </div>`;
              }).join('')}
            </div>
          </div>

          <div class="card report-card">
            <div class="rc-title">${icon('award', 17)} 优点与待提升</div>
            <div class="pros-cons">
              <div class="pc-block good">
                <h5>${icon('checkCircle', 14)} 你的优点</h5>
                <ul class="pc-list">${r.pros.map((p) => `<li><span><b style="color:#047857">${p.name}：</b>${p.text}</span></li>`).join('')}</ul>
              </div>
              <div class="pc-block imp">
                <h5>${icon('arrowUp', 14)} 待提升</h5>
                <ul class="pc-list">${r.cons.map((c) => `<li><span><b>${c.name}：</b>${c.problem}<br><span>建议：${c.advice}</span></span></li>`).join('')}</ul>
              </div>
            </div>
          </div>

          <div class="card report-card" style="margin-bottom:0">
            <div class="rc-title">${icon('sparkles', 17)} 改进建议</div>
            <div class="advice-list">${r.suggestions.map((s) => `<div class="advice-item">${s}</div>`).join('')}</div>
          </div>
        </div>

        <aside class="report-side">
          <div class="card report-card">
            <div class="rc-title">${icon('file', 17)} 面试数据</div>
            <div class="mini-stat"><span>技术方向</span><b style="font-size:12px">${esc(r.direction)}</b></div>
            <div class="mini-stat"><span>面试难度</span><b style="font-size:12px">${r.difficulty}</b></div>
            <div class="mini-stat"><span>答题数量</span><b>${r.answered} / ${r.count}</b></div>
            <div class="mini-stat"><span>综合评分</span><b style="color:${color}">${r.overall.toFixed(1)} / 10</b></div>
            <div class="mini-stat"><span>面试用时</span><b>${U.fmtTime(r.duration)}</b></div>
            <div class="side-tip">${icon('info', 12)} 报告基于本次作答内容生成，分数越高代表该维度表现越稳定。</div>
          </div>

          <div class="card report-card">
            <div class="rc-title">${icon('zap', 17)} 能力提升建议</div>
            <div class="reco-grid">
              ${r.recommendations.map((rc) => `<div class="reco-card">
                <span class="rc-ic">${icon(rc.icon, 16)}</span>
                <div><b>${rc.title}</b><p>${rc.text}</p></div>
              </div>`).join('')}
            </div>
          </div>

          <div class="card report-card" style="margin-bottom:0">
            <div class="rc-title">${icon('settings', 17)} 操作</div>
            <div class="report-actions">
              <a class="btn btn-ghost btn-block" href="#/interview/records">${icon('clock', 15)} 查看历史记录</a>
              <button class="btn btn-ghost btn-block" id="viewReplay">${icon('play', 15)} 查看面试回放</button>
              <button class="btn btn-primary btn-block" id="againBtn">${icon('refresh', 15)} 再来一次</button>
            </div>
          </div>
        </aside>
      </div>
    </div></div>`;

    P.mount(content, 'interview');
    U.animateRings(app);

    document.getElementById('viewReplay').addEventListener('click', () => showReplay(r));
    document.getElementById('againBtn').addEventListener('click', () => {
      beginInterview({ direction: r.direction, difficulty: r.difficulty, count: r.count }, false);
    });
  });

  function showReplay(r) {
    let body;
    if (r.messages && r.messages.length) {
      body = `<div style="display:flex;flex-direction:column;gap:14px;max-height:52vh;overflow-y:auto;padding-right:4px">
        ${r.messages.map((m) => m.role === 'ai'
          ? `<div class="chat-row ai" style="max-width:100%"><span class="chat-av">AI</span><div class="chat-content"><div class="chat-name">AI 面试官 · ${esc(m.time || '')}</div><div class="chat-bubble">${esc(m.text)}</div></div></div>`
          : `<div class="chat-row me" style="max-width:100%"><span class="chat-av">林</span><div class="chat-content"><div class="chat-name">我 · ${esc(m.time || '')}</div><div class="chat-bubble">${esc(m.text)}</div></div></div>`).join('')}
      </div>`;
    } else {
      const qs = DB.interviewPool(r.direction).slice(0, r.count);
      body = `<div class="tip" style="margin-bottom:14px">${icon('info', 15)}<span>该场面试为历史记录，未保存逐题对话明细，以下为题目回顾。</span></div>
        <div style="display:flex;flex-direction:column;gap:8px">
          ${qs.map((q, i) => `<div class="row gap-10" style="padding:11px 13px;background:var(--bg);border-radius:9px">
            <span class="badge badge-primary">${i + 1}</span><span style="font-size:12.5px;color:var(--text-2)">${esc(q.text)}</span>
          </div>`).join('')}
        </div>`;
    }
    U.openModal({
      title: '面试回放',
      desc: `${r.direction} · ${r.difficulty} · ${r.date}`,
      size: 'modal-lg',
      body,
      footer: `<button class="btn btn-ghost" data-close>关闭</button>`
    });
  }

  /* ================= 面试记录 ================= */
  P.page('iv-records', function () {
    if (!P.requireLogin()) return;
    P.clearIntervals();
    const extra = S.extraReports || [];
    const records = [
      ...extra.map((r) => ({ ...r, score: r.overall, fromExtra: true })),
      ...DB.interviewHistory.map((r) => ({ ...r, fromExtra: false }))
    ];
    const total = records.length;
    const avg = total ? Math.round(records.reduce((a, b) => a + b.score, 0) / total * 10) / 10 : 0;
    const max = total ? Math.max(...records.map((r) => r.score)) : 0;
    const totalMin = Math.round(records.reduce((a, b) => a + (b.duration || 0), 0) / 60);

    const pageSize = 4;
    const pages = Math.max(1, Math.ceil(total / pageSize));
    if (S.ivPage > pages) S.ivPage = 1;
    const pageItems = records.slice((S.ivPage - 1) * pageSize, S.ivPage * pageSize);

    const content = P.pageHead('面试记录', '回看每一次面试的表现', '复盘历史面试的评分与能力变化，让下一次的准备更有针对性。') + `
    <div class="page-body" style="padding-top:26px"><div class="container">
      <div class="iv-rec-stats">
        <div class="ms-card"><span class="ms-ic" style="background:var(--primary-soft);color:var(--primary)">${icon('mic', 19)}</span><div><div class="v">${total} <small>次</small></div><div class="k">面试总次数</div></div></div>
        <div class="ms-card"><span class="ms-ic" style="background:var(--info-soft);color:var(--info)">${icon('target', 19)}</span><div><div class="v">${avg.toFixed(1)}</div><div class="k">平均分数</div></div></div>
        <div class="ms-card"><span class="ms-ic" style="background:var(--success-soft);color:var(--success)">${icon('award', 19)}</span><div><div class="v">${max.toFixed(1)}</div><div class="k">最高分数</div></div></div>
        <div class="ms-card"><span class="ms-ic" style="background:var(--warning-soft);color:var(--warning)">${icon('clock', 19)}</span><div><div class="v">${totalMin} <small>分钟</small></div><div class="k">累计面试时长</div></div></div>
      </div>

      <div class="iv-rec-list">
        ${pageItems.length ? pageItems.map((r) => {
          const color = r.score >= 8 ? '#10b981' : r.score >= 6 ? '#f59e0b' : '#ef4444';
          return `<div class="iv-rec-item">
            <div class="rec-score">${U.ring(r.score * 10, 56, 5, color, '#eef1f6', `<span class="n" style="color:${color}">${r.score.toFixed(1)}</span>`)}</div>
            <div class="rec-main">
              <h4>${esc(r.direction)}</h4>
              <div class="meta">
                <span>${icon('target', 12)} ${r.difficulty}难度</span>
                <span>${icon('clock', 12)} ${U.fmtTime(r.duration)}</span>
                <span>${icon('list', 12)} ${r.count} 题</span>
                <span>${icon('checkCircle', 12)} 完成 ${r.answered} 题</span>
              </div>
            </div>
            <div class="rec-date">${esc(r.date)}</div>
            <div class="rec-actions">
              <button class="btn btn-ghost btn-sm" data-view="${r.id}">查看报告</button>
              <button class="btn btn-soft btn-sm" data-again="${r.id}">再来一次</button>
            </div>
          </div>`;
        }).join('') : U.emptyState('还没有面试记录', '完成第一场 AI 面试后，报告会保存在这里', `<a class="btn btn-primary btn-sm" href="#/interview">开始 AI 面试</a>`)}
      </div>
      <div class="pager-wrap" style="${total ? '' : 'display:none'}">
        <span class="total">共 ${total} 条记录</span>
        <div id="recPager"></div>
      </div>
    </div></div>`;

    P.mount(content, 'interview');
    U.mountPager(document.getElementById('recPager'), total, S.ivPage, pageSize, (p) => { S.ivPage = p; P.render(); });

    app.querySelectorAll('[data-view]').forEach((b) => b.addEventListener('click', () => {
      const rec = records.find((r) => r.id === b.dataset.view);
      if (!rec) return;
      S.report = rec.fromExtra
        ? deriveReport({ ...rec, overall: rec.score, messages: rec.messages || null })
        : buildReportFromRecord(rec);
      P.go('#/interview/report');
    }));
    app.querySelectorAll('[data-again]').forEach((b) => b.addEventListener('click', () => {
      const rec = records.find((r) => r.id === b.dataset.again);
      if (!rec) return;
      beginInterview({ direction: rec.direction, difficulty: rec.difficulty, count: rec.count }, false);
    }));

    U.animateRings(app);
  });

  /* 网络状态 */
  function refreshNet() {
    const el = document.querySelector('.iv-top .net');
    if (!el) return;
    const online = navigator.onLine;
    el.classList.toggle('offline', !online);
    el.innerHTML = `<span class="dot"></span><span>${online ? '在线' : '离线'}</span>`;
  }
  window.addEventListener('online', refreshNet);
  window.addEventListener('offline', refreshNet);
})();
