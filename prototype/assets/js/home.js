/* ============================================================
   云枢智学 · 学员端首页
   ============================================================ */
(function () {
  'use strict';
  const P = window.Portal;
  const { icon, esc, toast, S } = P;
  const U = P.U;
  const app = document.getElementById('app');

  const quickCards = [
    { ic: 'zap', bg: '#eef2ff', fg: '#4f46e5', title: '随机练习 10 题', desc: '从全题库随机抽取，快速热身', go: 'random' },
    { ic: 'sparkles', bg: '#ecfeff', fg: '#0891b2', title: '开始 AI 面试', desc: 'AI 面试官实时追问与评分', href: '#/interview' },
    { ic: 'play', bg: '#ecfdf5', fg: '#059669', title: '继续上次学习', desc: '从上次的进度继续，保持节奏', go: 'continue' },
    { ic: 'route', bg: '#fff7ed', fg: '#ea580c', title: '规划学习路线', desc: '按学科路线系统学习课程', href: '#/routes' }
  ];

  const features = [
    { ic: 'book', grad: 'linear-gradient(135deg,#6366f1,#8b5cf6)', title: '海量题库', desc: '8 大技术方向、阶段化题目，覆盖单选、多选、判断与简答。', href: '#/bank', link: '进入题库中心' },
    { ic: 'mic', grad: 'linear-gradient(135deg,#0ea5e9,#06b6d4)', title: 'AI 模拟面试', desc: '真实面试节奏，实时分析回答并给出多维度评分与建议。', href: '#/interview', link: '开始一场面试' },
    { ic: 'target', grad: 'linear-gradient(135deg,#f59e0b,#f97316)', title: '刷题练习', desc: '顺序 / 随机两种模式，即时判分、AI 批改简答与完整解析。', href: '#/bank', link: '去刷题练习' },
    { ic: 'graduation', grad: 'linear-gradient(135deg,#10b981,#14b8a6)', title: '学习路线', desc: '学科 → 路线 → 课程，跟着 B 站课程有序推进学习进度。', href: '#/routes', link: '查看学习路线' }
  ];

  function hotStages() {
    const picks = [
      ['ai-agent', 'st2'], ['llm', 'st1'], ['embodied', 'st2'], ['vision', 'st2']
    ];
    return picks.map(([sid, stid]) => {
      const sub = DB.subjectById(sid);
      const stage = sub.stages.find((x) => x.id.endsWith(stid)) || sub.stages[0];
      return { sub, stage };
    });
  }

  function startRandom() {
    const qs = P.shuffle(DB.allQuestions).slice(0, 10);
    S.pendingPractice = { title: '随机练习 · 10 题', questions: qs, presetMode: 'random', subjectId: null, stageId: null };
    P.go('#/practice');
  }

  function continueLearning() {
    const saved = U.store.get('practice_session');
    if (saved && saved.qids && saved.qids.length) { P.go('#/practice'); return; }
    const sub = DB.subjectById(S.bankSubject) || DB.subjects[0];
    const stage = sub.stages[0];
    if (!stage) { toast('暂无可用练习，请先浏览题库', 'info'); P.go('#/bank'); return; }
    S.pendingPractice = { title: stage.name, questions: stage.questions, presetMode: 'sequence', subjectId: sub.id, stageId: stage.id };
    P.go('#/practice');
  }

  function showGuide() {
    const dirs = DB.directions;
    const icons = P.dirIcons;
    let step = 1;
    let direction = S.ivConfig.direction;
    const mask = document.createElement('div');
    mask.className = 'guide-mask';
    document.body.appendChild(mask);

    function close(seen, goBank) {
      mask.remove();
      U.store.set('guide_seen', seen);
      S.guideSeen = seen;
      if (goBank) {
        const picked = DB.subjects.find((s) => s.name === direction);
        S.bankSubject = picked ? picked.id : 'ai-agent';
        S.bankView = 'stages';
        S.bankStage = null;
        S.bankFilters = { type: '全部', diff: '全部', kw: '' };
        P.go('#/bank');
      }
    }
    function draw() {
      const content = [
        {
          icon: '🧭', title: '选择你的技术方向', desc: '云枢智学覆盖 8 大 AI 技术方向。先选一个最感兴趣的方向，题目、路线与面试都会围绕它展开。',
          extra: `<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:18px">
            ${dirs.map((d) => `<button class="dir-option ${direction === d ? 'active' : ''}" data-dir="${d}" style="padding:9px 11px">
              <span class="di" style="width:25px;height:25px;font-size:13px">${icons[d]}</span><span class="dn" style="font-size:11.5px">${d}</span>
              <span class="dcheck">${icon('check', 9)}</span></button>`).join('')}
          </div>`
        },
        {
          icon: '📚', title: '开始刷题练习', desc: '题库按「学科 → 阶段 → 题目」组织。你可以顺序练习，也可以随机抽题；简答题会由 AI 批改并给出关键点。',
          extra: `<div class="guide-tip">${icon('info', 16)}<span>练习进度会自动保存在本地，下次进入可以继续上次的进度。</span></div>`
        },
        {
          icon: '🎙️', title: '用 AI 面试检验成果', desc: '完成一轮练习后，发起一场 AI 模拟面试。AI 面试官会围绕你的方向实时追问，并生成包含能力分析、优缺点与提升建议的报告。',
          extra: `<div class="guide-tip">${icon('sparkles', 16)}<span>每天有 5 次免费 AI 面试机会，建议先复习错题再来检验。</span></div>`
        }
      ][step - 1];
      mask.innerHTML = `<div class="guide-box" role="dialog" aria-modal="true">
        <button class="guide-skip" data-skip>跳过引导</button>
        <div class="guide-steps">${[1, 2, 3].map((i) => `<i class="${i <= step ? 'on' : ''}"></i>`).join('')}</div>
        <div class="guide-icon">${content.icon}</div>
        <h3>${content.title}</h3>
        <p>${content.desc}</p>
        ${content.extra}
        <div class="guide-foot">
          <span class="step-lbl">第 ${step} / 3 步</span>
          <div class="row gap-8">
            ${step > 1 ? `<button class="btn btn-ghost btn-sm" data-prev>上一步</button>` : ''}
            ${step < 3 ? `<button class="btn btn-primary" data-next>下一步 ${icon('arrowRight', 14)}</button>`
              : `<button class="btn btn-primary" data-finish>开始学习 ${icon('arrowRight', 14)}</button>`}
          </div>
        </div>
      </div>`;
      mask.querySelector('[data-skip]').addEventListener('click', () => close(true, false));
      mask.querySelector('[data-prev]')?.addEventListener('click', () => { step--; draw(); });
      mask.querySelector('[data-next]')?.addEventListener('click', () => { step++; draw(); });
      mask.querySelector('[data-finish]')?.addEventListener('click', () => close(true, true));
      mask.querySelectorAll('[data-dir]').forEach((b) => b.addEventListener('click', () => {
        direction = b.dataset.dir;
        S.ivConfig.direction = direction;
        U.store.set('iv_config', S.ivConfig);
        mask.querySelectorAll('[data-dir]').forEach((x) => x.classList.toggle('active', x === b));
      }));
    }
    draw();
  }

  P.page('home', function () {
    const p = DB.profile;
    const stages = hotStages();
    const maxCount = Math.max(...DB.weekPractice.map((w) => w.count));
    const todayCount = DB.weekPractice[DB.weekPractice.length - 1].count;

    const content = `
    <section class="hero">
      <div class="container">
        <div class="hero-grid">
          <div class="fade-up">
            <span class="hero-chip"><span class="mini">${icon('sparkles', 12)}</span> AI 模拟面试能力已上线 · 实时评分</span>
            <h1>把每一次练习<br>变成更接近 <span class="grad">Offer</span> 的底气</h1>
            <p class="lead">云枢智学用真实面试场景驱动训练：从系统刷题、错题纠偏，到 AI 模拟面试与能力报告，帮你清晰地看见每一步成长。</p>
            <div class="hero-actions">
              <a class="btn btn-primary btn-xl" href="#/bank">${icon('book', 18)} 海量题库</a>
              <a class="btn btn-ghost btn-xl" href="#/interview">${icon('mic', 18)} 开始 AI 面试</a>
            </div>
            <div class="hero-trust">
              <span>${icon('checkCircle', 14)} 无需下载，打开即练</span>
              <span>${icon('checkCircle', 14)} 每日更新精选题目</span>
              <span>${icon('checkCircle', 14)} AI 报告可回看</span>
            </div>
          </div>
          <div class="hero-visual">
            <span class="hero-ring-bg"></span>
            <div class="mock-interview">
              <div class="mi-head">
                <div class="mi-title"><span class="mi-live"></span> AI 模拟面试 · 进行中</div>
                <span class="mi-tag">中等难度</span>
              </div>
              <div class="mi-bubble"><span class="av">AI</span><div class="txt">请讲讲你在项目中如何优化 RAG 的召回效果？可以结合具体指标说明。</div></div>
              <div class="mi-bubble me"><span class="av">林</span><div class="txt">我先做了混合检索，引入 BM25 补充关键词召回，再用 Rerank 重排……</div></div>
              <div class="mi-bubble"><span class="av">AI</span><div class="txt">很好。如果知识库中存在大量过期文档，你会怎样处理？</div></div>
              <div class="mi-score">
                <div><div class="num">8.6</div><div class="lbl">本题评分</div></div>
                <div class="bars"><i style="--w:86%"></i><i style="--w:74%"></i><i style="--w:92%"></i></div>
              </div>
            </div>
            <div class="float-card fc-1">
              <div class="fc-top"><span style="color:#10b981">${icon('activity', 14)}</span> 能力提升</div>
              <div class="fc-num">+12.4<small>分</small></div>
            </div>
            <div class="float-card fc-2">
              <div class="fc-top"><span style="color:#4f46e5">${icon('target', 14)}</span> 今日练习</div>
              <div class="fc-num">${todayCount}<small>题</small></div>
            </div>
          </div>
        </div>
        <div class="hero-stats fade-up">
          ${[
            ['3,680', '+', '精选面试题'],
            ['12,860', '+', '注册学员'],
            ['36,420', '+', 'AI 面试次数'],
            ['98.6', '%', '学员好评率']
          ].map(([n, suf, label], i) => `<div class="hero-stat"><div class="n"><span data-count="${n.replace(/,/g, '')}" data-suffix="${suf}">0</span></div><div class="l">${label}</div></div>`).join('')}
        </div>
      </div>
    </section>

    <section class="p-section" style="padding-top:40px;padding-bottom:24px">
      <div class="container">
        <div class="section-head">
          <div><div class="eyebrow">快速开始</div><div class="h2">今天，从哪一步开始？</div></div>
          <span class="text-3 small">根据你的状态，选一个最顺手的入口</span>
        </div>
        <div class="quick-grid">
          ${quickCards.map((c) => `
            <a class="quick-card" href="${c.href || 'javascript:void(0)'}" ${c.go ? `data-quick="${c.go}"` : ''} style="--qc:${c.bg};--qcc:${c.fg}">
              <span class="quick-icon">${icon(c.ic, 21)}</span>
              <h4>${c.title}</h4>
              <p>${c.desc}</p>
              <span class="go">立即开始 ${icon('arrowRight', 13)}</span>
            </a>`).join('')}
        </div>
      </div>
    </section>

    <section class="p-section alt">
      <div class="container">
        <div class="section-head">
          <div><div class="eyebrow">核心功能</div><div class="h2">一套完整的面试训练闭环</div></div>
          <a class="btn btn-ghost btn-sm" href="#/bank">浏览全部内容 ${icon('arrowRight', 14)}</a>
        </div>
        <div class="feature-grid">
          ${features.map((f) => `
            <a class="feature-card" href="${f.href}">
              <span class="f-ico" style="background:${f.grad}">${icon(f.ic, 23)}</span>
              <h4>${f.title}</h4>
              <p>${f.desc}</p>
              <span class="f-link">${f.link} ${icon('arrowRight', 13)}</span>
            </a>`).join('')}
        </div>
      </div>
    </section>

    <section class="p-section">
      <div class="container">
        <div class="home-split">
          <div class="card stats-card">
            <div class="row-between" style="margin-bottom:4px">
              <div><div class="h3">学习统计</div><div class="text-3 small mt-8">保持节奏，积累会给你答案</div></div>
              <a class="btn btn-text btn-sm" href="#/profile">查看全部 ${icon('arrowRight', 13)}</a>
            </div>
            <div class="stat-mini-row">
              <div class="stat-mini"><div class="v" style="color:#f97316">${p.studyDays} <small>天</small></div><div class="k">连续学习</div></div>
              <div class="stat-mini"><div class="v" style="color:#10b981">${p.accuracy}<small>%</small></div><div class="k">平均正确率</div></div>
              <div class="stat-mini"><div class="v">${p.totalQuestions} <small>题</small></div><div class="k">总练习数</div></div>
            </div>
            <div class="tip">${icon('info', 15)}<span>你的正确率高于 78% 的同期学员，继续保持每日练习节奏。</span></div>
          </div>
          <div class="card stats-card">
            <div class="chart-head">
              <div><div class="h3">近 7 天练习</div><div class="text-3 small mt-8">每日完成题量</div></div>
              <span class="today-pill">${icon('zap', 13)} 今日已刷 ${todayCount} 题</span>
            </div>
            <div class="bars-chart">
              ${DB.weekPractice.map((w, i) => {
                const today = i === DB.weekPractice.length - 1;
                const h = Math.round(w.count / maxCount * 100);
                return `<div class="bar-col ${today ? 'today' : ''}">
                  <div class="bar" data-bar="${h}" style="height:0" title="${w.count} 题"><span class="v">${w.count}</span></div>
                  <span class="d">${today ? '今天' : w.day}</span>
                </div>`;
              }).join('')}
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="p-section" style="padding-top:0">
      <div class="container">
        <div class="section-head">
          <div><div class="eyebrow">热门阶段</div><div class="h2">大家正在练什么</div></div>
          <a class="text-3 small" href="#/bank" style="display:inline-flex;align-items:center;gap:4px">进入题库 ${icon('arrowRight', 13)}</a>
        </div>
        <div class="hot-grid">
          ${stages.map(({ sub, stage }) => `
            <button class="hot-card" data-stage="${stage.id}" data-subject="${sub.id}" style="--hc:${sub.color};--hbg:${sub.color}18;text-align:left">
              <div class="h-sub"><span class="hei">${sub.icon}</span> ${sub.name}</div>
              <h4>${stage.name}</h4>
              <div class="h-foot">
                <span class="h-count">${stage.questions.length} 道题目</span>
                <span class="h-arrow">${icon('arrowRight', 13)}</span>
              </div>
            </button>`).join('')}
        </div>
      </div>
    </section>

    <section class="p-section" style="padding-top:8px">
      <div class="container">
        <div class="ai-banner">
          <div>
            <div class="eyebrow">AI INTERVIEW</div>
            <h2>像真实面试一样，<br>被认真地问一次</h2>
            <p>AI 面试官会基于你的方向与难度动态出题，根据回答实时追问、评分，并在结束后给出能力分析、优缺点与可执行的提升建议。</p>
            <div class="ai-points">
              <span class="ai-point"><span class="ic">${icon('sparkles', 14)}</span> 智能出题</span>
              <span class="ai-point"><span class="ic">${icon('activity', 14)}</span> 实时评分</span>
              <span class="ai-point"><span class="ic">${icon('file', 14)}</span> 面试报告</span>
              <span class="ai-point"><span class="ic">${icon('book', 14)}</span> 海量知识</span>
            </div>
            <div class="row gap-12 mt-24">
              <a class="btn btn-primary btn-lg" href="#/interview">${icon('mic', 17)} 立即体验</a>
              <a class="btn btn-ghost btn-lg" href="#/interview/records" style="background:rgba(255,255,255,.06);border-color:rgba(255,255,255,.18);color:#e2e8f0">查看历史报告</a>
            </div>
          </div>
          <div class="ai-demo">
            <div class="demo-head"><span class="dot"></span> 面试进行中 · AI应用与智能体开发 · 中等</div>
            <div class="demo-msg"><span class="av">AI</span><div class="b">你好，我是本次的 AI 面试官。先请你简单介绍一下自己，以及你做过的智能体项目。</div></div>
            <div class="demo-msg me"><span class="av">林</span><div class="b">我有 2 年 Python 开发经验，最近做了一套基于 RAG 的企业知识库问答……</div></div>
            <div class="demo-msg"><span class="av">AI</span><div class="b">回答得不错。如果召回结果经常包含过期文档，你会如何设计过滤策略？</div></div>
            <div class="demo-score">${icon('award', 13)} 当前平均分 8.2 · 已答 3 / 10 题</div>
          </div>
        </div>
      </div>
    </section>`;

    P.mount(content, 'home');

    /* 数字递增 */
    app.querySelectorAll('[data-count]').forEach((el, i) => {
      const target = parseFloat(el.dataset.count);
      setTimeout(() => U.countUp(el, target, 1400, el.dataset.suffix || ''), 200 + i * 90);
    });
    /* 柱状图动画 */
    requestAnimationFrame(() => {
      setTimeout(() => {
        app.querySelectorAll('[data-bar]').forEach((b) => { b.style.height = b.dataset.bar + '%'; });
      }, 120);
    });
    /* 快速入口 */
    app.querySelectorAll('[data-quick]').forEach((a) => a.addEventListener('click', (e) => {
      e.preventDefault();
      if (a.dataset.quick === 'random') startRandom();
      else continueLearning();
    }));
    /* 热门阶段 */
    app.querySelectorAll('[data-stage]').forEach((b) => b.addEventListener('click', () => {
      S.bankSubject = b.dataset.subject;
      S.bankStage = b.dataset.stage;
      S.bankView = 'questions';
      P.go('#/bank');
    }));
    /* 新手引导 */
    if (!S.guideSeen) S.guideTimer = setTimeout(showGuide, 700);
  });

  /* 供其他页面快速发起随机练习 */
  P.startRandom = startRandom;
})();
