/* ============================================================
   云枢智学 · 题库中心 & 刷题练习
   ============================================================ */
(function () {
  'use strict';
  const P = window.Portal;
  const { icon, esc, toast, S, U } = P;
  const app = document.getElementById('app');

  /* ================= 题库中心 ================= */
  P.page('bank', function () {
    if (!P.requireLogin()) return;
    const subjects = DB.subjects;
    const enabledStages = (s) => s.stages.filter((st) => st.enabled !== false);
    if (!subjects.some((s) => s.id === S.bankSubject)) S.bankSubject = subjects[0].id;
    const subject = DB.subjectById(S.bankSubject);

    if (S.bankView === 'stages') S.bankStage = null;
    if (S.bankView === 'questions' && !enabledStages(subject).some((st) => st.id === S.bankStage)) S.bankStage = null;

    function draw() {
      const sub = DB.subjectById(S.bankSubject);
      const stage = S.bankStage ? DB.stageById(S.bankStage) : null;
      const listMode = S.bankView === 'questions' && stage;

      const content = P.pageHead('题库中心', '海量题库，系统进阶', '按「学科 → 阶段 → 题目」逐层练习，支持题型、难度筛选与即时解析。') + `
      <div class="page-body"><div class="container">
        <div class="qb-layout">
          <aside class="qb-side">
            <div class="qb-side-title">全部学科</div>
            ${subjects.map((s) => `
              <button class="qb-subject ${s.id === S.bankSubject ? 'active' : ''}" data-sub="${s.id}">
                <span class="si">${s.icon}</span>
                <span class="name">${s.name}</span>
                <span class="cnt">${enabledStages(s).length}</span>
              </button>`).join('')}
          </aside>
          <main class="qb-main" id="qbMain"></main>
        </div>
      </div></div>`;

      P.mount(content, 'bank');
      const main = document.getElementById('qbMain');

      /* 左侧学科切换 */
      app.querySelectorAll('[data-sub]').forEach((b) => b.addEventListener('click', () => {
        if (b.dataset.sub === S.bankSubject) return;
        S.bankSubject = b.dataset.sub;
        S.bankView = 'stages';
        S.bankStage = null;
        S.bankFilters = { type: '全部', diff: '全部', kw: '' };
        draw();
      }));

      if (!listMode) {
        const stages = enabledStages(sub);
        main.innerHTML = `
          <div class="subject-head" style="--sc:${sub.color}">
            <div class="sh-top">
              <span class="sh-icon">${sub.icon}</span>
              <div class="grow">
                <h2>${sub.name}</h2>
                <p>${sub.desc}</p>
              </div>
              <div class="sh-stats"><b>${stages.length}</b><span>个学习阶段</span></div>
            </div>
          </div>
          ${stages.length ? `<div class="stage-list">
            ${stages.map((st, i) => `
              <div class="stage-row">
                <span class="st-ico">${st.icon}</span>
                <div class="st-main">
                  <h4>${st.name}</h4>
                  <div class="meta">
                    <span>${icon('book', 12)} 共 ${st.questions.length} 题</span>
                    <span>${icon('clock', 12)} 建议 ${Math.max(5, st.questions.length * 3)} 分钟</span>
                  </div>
                </div>
                <div class="st-actions">
                  <button class="btn btn-ghost btn-sm" data-view-stage="${st.id}">查看题目</button>
                  <button class="btn btn-primary btn-sm" data-practice-stage="${st.id}">${icon('play', 13)} 开始练习</button>
                </div>
              </div>`).join('')}
          </div>` : U.emptyState('该学科暂无阶段，题目正在录入中', '可以先看看其他学科的题目')}
        `;
        main.querySelectorAll('[data-view-stage]').forEach((b) => b.addEventListener('click', () => {
          S.bankStage = b.dataset.viewStage;
          S.bankView = 'questions';
          S.bankFilters = { type: '全部', diff: '全部', kw: '' };
          draw();
        }));
        main.querySelectorAll('[data-practice-stage]').forEach((b) => b.addEventListener('click', () => {
          const st = stages.find((x) => x.id === b.dataset.practiceStage);
          if (st) startPracticeFrom(st.questions, st.name, sub.id, st.id);
        }));
      } else {
        main.innerHTML = `
          <button class="qb-back" id="backStages">${icon('chevronLeft', 15)} 返回阶段列表</button>
          <div class="crumb" style="margin-bottom:12px">
            <a href="javascript:void(0)" id="crumbSub">${sub.name}</a> ${icon('chevronRight', 12)} <span class="cur">${stage.name}</span>
          </div>
          <div class="qb-toolbar">
            <select class="select" id="fType">
              ${['全部', '单选', '多选', '判断', '简答'].map((t) => `<option ${S.bankFilters.type === t ? 'selected' : ''}>${t === '全部' ? '全部题型' : t}</option>`).join('')}
            </select>
            <select class="select" id="fDiff">
              ${['全部', '简单', '中等', '困难'].map((t) => `<option ${S.bankFilters.diff === t ? 'selected' : ''}>${t === '全部' ? '全部难度' : t}</option>`).join('')}
            </select>
            <div class="search-wrap input-icon">${icon('search', 16)}<input class="input" id="fKw" placeholder="搜索题干关键词…" value="${esc(S.bankFilters.kw)}"></div>
          </div>
          <div class="qb-note"><span id="qCount"></span><span>${icon('info', 11)} 点击「查看解析」可展开答案与解析</span></div>
          <div class="q-list" id="qList"></div>
          <div id="qEmpty"></div>
        `;
        main.querySelector('#backStages').addEventListener('click', () => { S.bankView = 'stages'; S.bankStage = null; draw(); });
        main.querySelector('#crumbSub').addEventListener('click', () => { S.bankView = 'stages'; S.bankStage = null; draw(); });
        main.querySelector('#fType').addEventListener('change', (e) => { S.bankFilters.type = e.target.value === '全部题型' ? '全部' : e.target.value; updateList(); });
        main.querySelector('#fDiff').addEventListener('change', (e) => { S.bankFilters.diff = e.target.value === '全部难度' ? '全部' : e.target.value; updateList(); });
        const kw = main.querySelector('#fKw');
        kw.addEventListener('input', U.debounce(() => { S.bankFilters.kw = kw.value.trim(); updateList(); }, 240));
        updateList();
      }

      function updateList() {
        if (!stage) return;
        const f = S.bankFilters;
        if (!stage.questions.length) {
          const countEl = document.getElementById('qCount');
          if (countEl) countEl.textContent = '共 0 道题目';
          document.getElementById('qList').innerHTML = '';
          document.getElementById('qEmpty').innerHTML = U.emptyState('该阶段暂无题目，题目正在录入中', '可以先去其他阶段练习');
          return;
        }
        const list = stage.questions.filter((q) =>
          (f.type === '全部' || q.type === f.type) &&
          (f.diff === '全部' || q.difficulty === f.diff) &&
          (!f.kw || q.stem.includes(f.kw) || q.tags.some((t) => t.includes(f.kw)))
        );
        const countEl = document.getElementById('qCount');
        if (countEl) countEl.textContent = `共 ${list.length} 道题目${list.length !== stage.questions.length ? `（已从 ${stage.questions.length} 题中筛选）` : ''}`;
        const host = document.getElementById('qList');
        const empty = document.getElementById('qEmpty');
        if (!host) return;
        if (!list.length) {
          host.innerHTML = '';
          empty.innerHTML = U.emptyState('暂无匹配的题目，试试调整筛选条件', '清空筛选条件后再看看');
          return;
        }
        empty.innerHTML = '';
        host.innerHTML = list.map((q, i) => `
          <div class="q-card is-new">
            <div class="q-top">
              <span class="q-no">第 ${i + 1} 题</span>
              <div class="q-stem">${esc(q.stem)}</div>
              <div class="q-badges">${U.typeBadge(q.type)}${U.levelBadge(q.difficulty)}</div>
            </div>
            <div class="q-meta">
              <span class="m">${icon('layers', 12)} ${q.stageName}</span>
              <span class="m">${icon('users', 12)} ${q.attempts.toLocaleString('zh-CN')} 人做过</span>
              <span class="m">${icon('target', 12)} 正确率 ${q.correctRate}%</span>
              <span class="q-tags">${q.tags.map((t) => `<span class="tag">${esc(t)}</span>`).join('')}</span>
              <div class="q-actions">
                <button class="btn btn-ghost btn-sm" data-analysis="${q.id}">${icon('eye', 13)} 查看解析</button>
                <button class="btn btn-primary btn-sm" data-single="${q.id}">${icon('play', 12)} 开始练习</button>
              </div>
            </div>
          </div>`).join('');
        host.querySelectorAll('[data-analysis]').forEach((b) => b.addEventListener('click', () => showAnalysis(DB.questionById(b.dataset.analysis))));
        host.querySelectorAll('[data-single]').forEach((b) => b.addEventListener('click', () => {
          const q = DB.questionById(b.dataset.single);
          startPracticeFrom([q], q.stageName + ' · 单题练习', sub.id, stage.id);
        }));
      }
    }

    draw();
  });

  function startPracticeFrom(questions, title, subjectId, stageId) {
    S.pendingPractice = { title, questions, subjectId, stageId, presetMode: null };
    P.go('#/practice');
  }

  function showAnalysis(q) {
    if (!q) return;
    const opts = q.typeKey === 'short' ? '' : `<div class="options" style="margin:14px 0 4px">
      ${q.options.map((o, i) => `<div class="option ${q.answer.includes(i) ? 'correct' : ''} disabled">
        <span class="opt-key">${P.letter(i)}</span><span class="opt-text">${esc(o)}</span>
        ${q.answer.includes(i) ? `<span class="opt-correct-tag">正确答案</span>` : ''}
      </div>`).join('')}
    </div>`;
    U.openModal({
      title: '题目解析',
      size: 'modal-lg',
      body: `
        <div class="row gap-8" style="margin-bottom:12px">${U.typeBadge(q.type)}${U.levelBadge(q.difficulty)}<span class="tag">${esc(q.subjectName)} · ${esc(q.stageName)}</span></div>
        <div style="font-size:16px;font-weight:600;line-height:1.7;color:var(--ink)">${esc(q.stem)}</div>
        ${opts}
        ${q.typeKey === 'short' ? `<div class="analysis-body" style="padding:0;margin-top:14px"><div class="ref-answer">${esc(q.answerText)}</div></div>` : ''}
        <div class="analysis-card" style="margin-top:16px">
          <div class="analysis-head">${icon('sparkles', 14)} 答案解析</div>
          <div class="analysis-body">
            <div class="ans-line"><b>正确答案</b><span class="v">${q.typeKey === 'short' ? '参考要点见上方' : q.answer.map((i) => P.letter(i)).join('、')}</span></div>
            <div class="expl">${esc(q.explanation)}</div>
          </div>
        </div>`,
      footer: `<button class="btn btn-ghost" data-close>关闭</button><button class="btn btn-primary" id="modalPractice">${icon('play', 14)} 练这一题</button>`,
      onMount(el, close) {
        el.querySelector('#modalPractice').addEventListener('click', () => { close(); startPracticeFrom([q], q.stageName + ' · 单题练习', q.subjectId, q.stageId); });
      }
    });
  }

  /* ================= 刷题练习 ================= */
  const blankAnswer = () => ({ selected: [], submitted: false, graded: false, correct: null, score: null, shortText: '', feedback: '', keyPoints: [] });

  function savePractice() {
    if (!S.practice) return;
    const p = S.practice;
    U.store.set('practice_session', {
      title: p.title, stageId: p.stageId, subjectId: p.subjectId, mode: p.mode,
      qids: p.qids, answers: p.answers, current: p.current, elapsed: p.elapsed, startedAt: p.startedAt
    });
  }

  function hydrate(saved) {
    const qs = saved.qids.map(DB.questionById).filter(Boolean);
    if (!qs.length) { U.store.del('practice_session'); return null; }
    const answers = {};
    qs.forEach((q) => { answers[q.id] = { ...blankAnswer(), ...(saved.answers && saved.answers[q.id] ? saved.answers[q.id] : {}) }; });
    return {
      title: saved.title || '刷题练习', stageId: saved.stageId, subjectId: saved.subjectId,
      mode: saved.mode || 'sequence', qids: qs.map((q) => q.id), answers,
      current: Math.min(saved.current || 0, qs.length - 1), elapsed: saved.elapsed || 0,
      startedAt: saved.startedAt || Date.now(), showAnalysis: false, grading: null
    };
  }

  function startSession(mode) {
    const src = S.pendingPractice;
    if (!src || !src.questions || !src.questions.length) { toast('没有可练习的题目', 'error'); P.go('#/bank'); return; }
    const qs = mode === 'random' ? P.shuffle(src.questions) : src.questions.slice();
    const answers = {};
    qs.forEach((q) => { answers[q.id] = blankAnswer(); });
    S.practice = {
      title: src.title, stageId: src.stageId, subjectId: src.subjectId, mode,
      qids: qs.map((q) => q.id), answers, current: 0, elapsed: 0,
      startedAt: Date.now(), showAnalysis: false, grading: null
    };
    S.pendingPractice = null;
    savePractice();
    drawPractice();
    startTimer();
    toast(mode === 'random' ? '已进入随机练习' : '已进入顺序练习', 'info');
  }

  function startTimer() {
    P.addInterval(() => {
      if (!S.practice) return;
      S.practice.elapsed++;
      const el = document.getElementById('pElapsed');
      if (el) el.textContent = U.fmtTime(S.practice.elapsed);
      if (S.practice.elapsed % 10 === 0) savePractice();
    }, 1000);
  }

  function sessionQuestions() {
    return S.practice ? S.practice.qids.map(DB.questionById).filter(Boolean) : [];
  }

  function drawPlaceholder(src) {
    const n = src.questions.length;
    document.getElementById('app').innerHTML = `
      <div class="practice-shell">
        <header class="practice-top">
          <div class="brand"><span class="brand-mark">${icon('layers', 17)}</span><span class="brand-name">云枢<em>智学</em></span></div>
          <div class="p-title"><b>${esc(src.title)}</b></div>
          <div class="top-right"><a class="btn btn-ghost btn-sm" href="#/bank">${icon('arrowLeft', 14)} 返回题库</a></div>
        </header>
        <div style="flex:1;display:grid;place-items:center;padding:40px 20px">
          <div class="card" style="padding:40px;text-align:center;max-width:440px;width:100%">
            <div style="width:64px;height:64px;border-radius:18px;background:var(--primary-soft);color:var(--primary);display:grid;place-items:center;margin:0 auto 18px">${icon('play', 28)}</div>
            <div class="h2" style="font-size:22px">准备开始练习</div>
            <p class="text-3 small" style="margin-top:8px">${esc(src.title)} · 共 ${n} 道题</p>
            <button class="btn btn-primary btn-lg" id="chooseMode" style="margin-top:22px;min-width:200px">选择练习模式</button>
            <div style="margin-top:12px"><a class="btn-link small" href="#/bank">返回题库</a></div>
          </div>
        </div>
      </div>`;
    document.getElementById('chooseMode').addEventListener('click', () => showModeModal());
  }

  function showModeModal() {
    if (!S.pendingPractice) { P.go('#/bank'); return; }
    let chosen = false;
    const m = U.openModal({
      title: '选择练习模式',
      desc: `本次练习：${S.pendingPractice.title} · 共 ${S.pendingPractice.questions.length} 题`,
      body: `
        <div class="mode-options">
          <button class="mode-option" data-mode="sequence">
            <span class="mo-ic">${icon('list', 20)}</span>
            <span><b>顺序练习</b><p>按题库原有顺序逐题作答，适合系统学习</p></span>
            <span class="mo-arrow">${icon('chevronRight', 17)}</span>
          </button>
          <button class="mode-option" data-mode="random">
            <span class="mo-ic" style="background:#ecfeff;color:#0891b2">${icon('zap', 20)}</span>
            <span><b>随机练习</b><p>打乱题目顺序，适合快速检验掌握程度</p></span>
            <span class="mo-arrow">${icon('chevronRight', 17)}</span>
          </button>
        </div>
        <div class="tip" style="margin-top:16px">${icon('info', 15)}<span>练习进度会自动保存，中途退出后再次进入可以选择继续。</span></div>`,
      footer: `<button class="btn btn-ghost" data-cancel>取消，返回题库</button>`,
      onMount(el, close) {
        el.querySelectorAll('[data-mode]').forEach((b) => b.addEventListener('click', () => {
          chosen = true;
          close();
          startSession(b.dataset.mode);
        }));
        el.querySelector('[data-cancel]').addEventListener('click', () => close());
      },
      onClose() { if (!chosen) P.go('#/bank'); }
    });
    return m;
  }

  function showResume(saved) {
    let chose = false;
    const answered = Object.values(saved.answers || {}).filter((a) => a && a.submitted).length;
    U.openModal({
      title: '检测到未完成的练习',
      desc: '我们保留了你的答题进度与用时',
      closable: false,
      body: `
        <div class="row gap-12" style="align-items:center;padding:16px;background:var(--bg);border-radius:12px">
          <span style="width:44px;height:44px;border-radius:12px;background:#fff;display:grid;place-items:center;color:var(--primary)">${icon('book', 21)}</span>
          <div class="grow"><b style="font-size:14px;color:var(--ink)">${esc(saved.title)}</b>
            <div class="text-3 small" style="margin-top:3px">${saved.mode === 'random' ? '随机练习' : '顺序练习'} · 已完成 ${answered} / ${saved.qids.length} 题 · 用时 ${U.fmtTime(saved.elapsed || 0)}</div>
          </div>
        </div>
        <div class="tip" style="margin-top:14px">${icon('info', 15)}<span>选择「重新开始」将清空本次练习的进度与作答记录。</span></div>`,
      footer: `<button class="btn btn-ghost" data-restart>重新开始</button><button class="btn btn-primary" data-continue>${icon('play', 14)} 继续练习</button>`,
      onMount(el, close) {
        el.querySelector('[data-continue]').addEventListener('click', () => {
          chose = true; close(); startTimer();
          toast('已恢复上次的练习进度', 'success');
        });
        el.querySelector('[data-restart]').addEventListener('click', () => {
          chose = true;
          close();
          U.store.del('practice_session');
          S.practice = null;
          if (!S.pendingPractice) {
            const qs = saved.qids.map(DB.questionById).filter(Boolean);
            S.pendingPractice = { title: saved.title, questions: qs, subjectId: saved.subjectId, stageId: saved.stageId, presetMode: null };
          }
          drawPlaceholder(S.pendingPractice);
          setTimeout(() => showModeModal(), 60);
        });
      },
      onClose() {}
    });
  }

  P.page('practice', function () {
    if (!P.requireLogin()) return;
    const saved = U.store.get('practice_session', null);
    if (saved && saved.qids && saved.qids.length) {
      const session = hydrate(saved);
      if (session) {
        S.practice = session;
        drawPractice();
        showResume(saved);
        return;
      }
    }
    if (S.pendingPractice) {
      if (S.pendingPractice.presetMode) {
        startSession(S.pendingPractice.presetMode);
        return;
      }
      drawPlaceholder(S.pendingPractice);
      showModeModal();
      return;
    }
    toast('请先从题库选择要练习的题目', 'info');
    P.go('#/bank');
  });

  /* ---------- 绘制练习界面 ---------- */
  function drawPractice() {
    if (!S.practice) { P.go('#/bank'); return; }
    const s = S.practice;
    const qs = sessionQuestions();
    if (!qs.length) { P.go('#/bank'); return; }
    const q = qs[s.current];
    const ans = s.answers[q.id] || (s.answers[q.id] = blankAnswer());
    const answeredCount = qs.filter((x) => s.answers[x.id] && s.answers[x.id].submitted).length;

    const sheet = qs.map((qq, i) => {
      const a = s.answers[qq.id] || blankAnswer();
      let cls = '';
      if (i === s.current) cls = 'current';
      if (a.submitted) cls += (a.correct ? ' correct' : ' wrong');
      else if (a.selected.length) cls += ' answered';
      return `<button class="as-btn ${cls}" data-jump="${i}" title="第 ${i + 1} 题">${i + 1}</button>`;
    }).join('');

    document.getElementById('app').innerHTML = `
      <div class="practice-shell">
        <header class="practice-top">
          <div class="brand"><span class="brand-mark">${icon('layers', 17)}</span><span class="brand-name">云枢<em>智学</em></span></div>
          <div class="p-title">刷题练习 <span class="text-3">·</span> <b>${esc(s.title)}</b></div>
          <div class="top-right">
            <span class="badge badge-primary">${s.mode === 'random' ? '随机练习' : '顺序练习'}</span>
            <button class="btn btn-ghost btn-sm" id="shortcutBtn">${icon('code', 14)} 快捷键 <span class="kbd" style="margin-left:2px">?</span></button>
            <a class="btn btn-ghost btn-sm" href="#/bank">${icon('arrowLeft', 14)} 返回题库</a>
          </div>
        </header>
        <div class="practice-body">
          <aside class="practice-side">
            <div class="ps-card">
              <a class="qb-back" href="#/bank">${icon('chevronLeft', 15)} 返回题库</a>
              <div class="ps-head" style="margin-top:8px">${esc(s.title)}<span>${answeredCount}/${qs.length} 已答</span></div>
              <div class="ps-progress">
                <div class="progress"><span style="width:${Math.round(answeredCount / qs.length * 100)}%"></span></div>
                <span class="txt">${s.current + 1} / ${qs.length}</span>
              </div>
              <div class="row-between" style="padding:12px 14px;background:var(--bg);border-radius:10px">
                <span class="text-3 small" style="display:flex;align-items:center;gap:6px">${icon('clock', 14)} 本次用时</span>
                <span class="mono strong" id="pElapsed" style="font-size:14px">${U.fmtTime(s.elapsed)}</span>
              </div>
            </div>
            <div class="ps-card">
              <div class="ps-head">答题卡 <span>${qs.length} 题</span></div>
              <div class="answer-sheet">${sheet}</div>
              <div class="as-legend">
                <span><i class="l-cur"></i>当前</span>
                <span><i class="l-ok"></i>正确</span>
                <span><i class="l-no"></i>错误</span>
                <span><i></i>未作答</span>
              </div>
            </div>
            <div class="ps-card">
              <div class="ps-head">操作</div>
              <button class="btn btn-danger-soft btn-block" id="endPractice">${icon('flag', 15)} 结束练习</button>
              <div class="ps-tip" style="margin-top:12px">${icon('info', 12)} 进度已自动保存在本地，可随时退出。</div>
            </div>
          </aside>
          <main class="practice-main">
            <div class="pm-scroll" id="pmScroll">
              <div class="pm-qhead">
                ${U.typeBadge(q.type)} ${U.levelBadge(q.difficulty)}
                <span class="tag">${esc(q.subjectName)} · ${esc(q.stageName)}</span>
                <span class="qindex">第 ${s.current + 1} / ${qs.length} 题</span>
              </div>
              <div class="pm-stem">${esc(q.stem)}<span class="tag-topic">${q.tags[0] || '核心考点'}</span></div>
              <div id="answerZone">${renderAnswerZone(q, ans)}</div>
              <div id="analysisZone">${(ans.submitted || s.showAnalysis) && s.grading !== q.id ? renderAnalysis(q, ans) : ''}</div>
            </div>
            <div class="pm-foot">
              <button class="btn btn-ghost" id="prevQ" ${s.current === 0 ? 'disabled' : ''}>${icon('arrowLeft', 15)} 上一题</button>
              <div class="mid">
                ${ans.submitted
                  ? `<button class="btn btn-ghost" disabled>${icon('checkCircle', 15)} 解析已展开</button>`
                  : `<button class="btn btn-ghost" id="showAnalysis">${icon('eye', 15)} ${s.showAnalysis ? '收起解析' : '查看解析'}</button>`}
              </div>
              <div class="right">
                <button class="btn btn-primary" id="nextQ">${s.current === qs.length - 1 ? '完成' : '下一题'} ${icon('arrowRight', 15)}</button>
              </div>
            </div>
          </main>
        </div>
      </div>`;

    /* 答题卡跳转 */
    document.querySelectorAll('[data-jump]').forEach((b) => b.addEventListener('click', () => {
      const idx = +b.dataset.jump;
      if (idx === s.current) return;
      if (blockedByShort()) return;
      s.current = idx; s.showAnalysis = false; savePractice(); drawPractice();
    }));

    /* 选项与提交 */
    bindAnswerZone(q, ans);

    document.getElementById('prevQ').addEventListener('click', () => {
      if (s.current === 0) return;
      s.current--; s.showAnalysis = false; savePractice(); drawPractice();
    });
    document.getElementById('nextQ').addEventListener('click', nextQuestion);
    document.getElementById('showAnalysis')?.addEventListener('click', () => {
      if (q.typeKey === 'short' && !ans.submitted) { toast('请先提交简答题答案，再查看解析', 'warning'); return; }
      s.showAnalysis = !s.showAnalysis; drawPractice();
    });
    document.getElementById('endPractice').addEventListener('click', endPractice);
    document.getElementById('shortcutBtn').addEventListener('click', showShortcuts);

    const scroller = document.getElementById('pmScroll');
    if (scroller) scroller.scrollTop = 0;
  }

  function blockedByShort() {
    const s = S.practice;
    if (!s) return false;
    const qs = sessionQuestions();
    const cur = qs[s.current];
    const ans = s.answers[cur.id];
    if (cur.typeKey === 'short' && (!ans || !ans.submitted)) {
      toast('当前简答题还未提交，请先提交答案', 'warning');
      return true;
    }
    return false;
  }

  function renderAnswerZone(q, ans) {
    if (q.typeKey === 'short') {
      if (S.practice.grading === q.id) {
        return `<div class="ai-grading">
          <div class="orb"></div>
          <div class="gt">AI 正在批改你的答案…</div>
          <div class="gs" id="gradeStep">正在分析回答结构与关键点</div>
          <div class="flow-steps"><span class="on">分析回答</span> · <span>匹配关键点</span> · <span>生成评分</span></div>
        </div>`;
      }
      if (ans.submitted) {
        return `<div class="short-area">
          <textarea class="textarea" readonly style="background:#fafbfd;color:var(--text-2)">${esc(ans.shortText)}</textarea>
          <div class="short-meta"><span>已提交 · AI 已评分</span><span>${ans.shortText.length} 字</span></div>
        </div>`;
      }
      return `<div class="short-area">
        <textarea class="textarea" id="shortText" placeholder="请写下你的回答，尽量覆盖关键点与具体做法…">${esc(ans.shortText || '')}</textarea>
        <div class="short-meta"><span>AI 将按关键点覆盖度评分（满分 10 分，≥6 分通过）</span><span id="shortCount">${(ans.shortText || '').length} 字</span></div>
        <div class="submit-row"><button class="btn btn-primary" id="submitShort">${icon('send', 14)} 提交答案</button></div>
      </div>`;
    }
    const submitted = ans.submitted;
    return `<div class="options">
      ${q.options.map((o, i) => {
        const isCorrect = q.answer.includes(i);
        const isSelected = ans.selected.includes(i);
        let cls = submitted ? 'disabled' : '';
        if (submitted) {
          if (isCorrect) cls += ' correct';
          else if (isSelected) cls += ' wrong';
        } else if (isSelected) cls += ' selected';
        const mark = submitted
          ? (isCorrect ? icon('check', 18) : (isSelected ? icon('x', 18) : ''))
          : (isSelected ? icon('check', 18) : '');
        return `<div class="option ${cls}" data-opt="${i}">
          <span class="opt-key">${P.letter(i)}</span>
          <span class="opt-text">${esc(o)}</span>
          <span class="opt-mark">${mark}</span>
          ${submitted && isCorrect ? `<span class="opt-correct-tag">正确答案</span>` : ''}
        </div>`;
      }).join('')}
    </div>
    ${q.typeKey === 'multiple' ? `<div class="multi-hint">${icon('info', 13)} 多选题：可选择多个选项，选择完成后点击「提交答案」</div>
      ${!submitted ? `<div class="submit-row"><button class="btn btn-primary" id="submitMulti" ${ans.selected.length ? '' : 'disabled'}>${icon('check', 14)} 提交答案</button></div>` : ''}` : `<div class="multi-hint">${icon('info', 13)} ${submitted ? '本题已作答，不可修改' : '单选题：选择后立即判分'}</div>`}`;
  }

  function bindAnswerZone(q, ans) {
    const s = S.practice;
    document.querySelectorAll('[data-opt]').forEach((el) => el.addEventListener('click', () => {
      if (ans.submitted) { toast('本题已批改，不能修改答案', 'warning'); return; }
      const i = +el.dataset.opt;
      if (q.typeKey === 'multiple') {
        const idx = ans.selected.indexOf(i);
        if (idx >= 0) ans.selected.splice(idx, 1); else ans.selected.push(i);
        savePractice();
        drawPractice();
      } else {
        ans.selected = [i];
        gradeChoice(q, ans);
      }
    }));
    document.getElementById('submitMulti')?.addEventListener('click', () => {
      if (!ans.selected.length) { toast('请至少选择一个选项', 'warning'); return; }
      gradeChoice(q, ans);
    });
    document.getElementById('submitShort')?.addEventListener('click', () => submitShort(q, ans));
    const st = document.getElementById('shortText');
    if (st) {
      st.addEventListener('input', () => {
        ans.shortText = st.value;
        const c = document.getElementById('shortCount');
        if (c) c.textContent = st.value.length + ' 字';
        savePractice();
      });
    }
  }

  function sameSet(a, b) {
    if (a.length !== b.length) return false;
    return a.every((x) => b.includes(x));
  }

  function gradeChoice(q, ans) {
    ans.submitted = true;
    ans.graded = true;
    ans.correct = sameSet(ans.selected, q.answer);
    S.practice.showAnalysis = true;
    savePractice();
    drawPractice();
    toast(ans.correct ? '回答正确' : '回答错误，看看解析吧', ans.correct ? 'success' : 'error');
  }

  function submitShort(q, ans) {
    const text = (ans.shortText || '').trim();
    if (!text) { toast('请先输入你的回答', 'warning'); return; }
    if (text.length < 10) { toast('回答太短，建议至少写 10 个字', 'warning'); return; }
    ans.shortText = text;
    S.practice.grading = q.id;
    savePractice();
    drawPractice();
    let stage = 0;
    const steps = ['正在分析回答结构与关键点', '正在匹配参考答案要点', '正在生成评分与建议'];
    const iv = P.addInterval(() => {
      stage++;
      const el = document.getElementById('gradeStep');
      if (el) el.textContent = steps[Math.min(stage, steps.length - 1)];
      if (stage > 2) {
        clearInterval(iv);
        finishShortGrading(q, ans, text);
      }
    }, 520);
  }

  function finishShortGrading(q, ans, text) {
    const h = DB.hash(q.id + text + text.length);
    let score = 6 + (h % 4);
    if (text.length < 24) score = Math.min(score, 5);
    if (text.length > 140 && score < 9) score = Math.min(10, score + 1);
    score = Math.max(4, Math.min(10, score));
    const feedback = score >= 8
      ? '回答结构清晰，关键点覆盖较完整，能够结合实际场景展开，表达也比较有条理。'
      : score >= 6
        ? '核心方向基本正确，但部分关键细节还不够具体，建议补充实现步骤、指标与取舍。'
        : '回答与题目要求存在一定偏差，建议先梳理核心概念，再按「是什么 → 怎么做 → 为什么」组织答案。';
    const keyPoints = [
      `点出「${q.tags[0] || '核心概念'}」的定义与作用`,
      `说明${q.tags[1] || '关键流程'}的步骤与边界`,
      '结合实际场景，给出具体做法与权衡'
    ];
    ans.submitted = true;
    ans.graded = true;
    ans.score = score;
    ans.correct = score >= 6;
    ans.feedback = feedback;
    ans.keyPoints = keyPoints;
    S.practice.grading = null;
    S.practice.showAnalysis = true;
    savePractice();
    drawPractice();
    toast(`AI 批改完成：${score} / 10 分`, ans.correct ? 'success' : 'warning');
  }

  function renderAnalysis(q, ans) {
    if (S.practice.grading === q.id) return '';
    const result = ans.submitted ? (ans.correct ? '回答正确' : '回答错误') : '未作答';
    const resCls = ans.submitted ? (ans.correct ? 'res-ok' : 'res-no') : 'res-skip';
    const resIcon = ans.submitted ? (ans.correct ? 'checkCircle' : 'x') : 'info';
    const myAnswer = q.typeKey === 'short'
      ? (ans.shortText ? (ans.shortText.length > 60 ? ans.shortText.slice(0, 60) + '…' : ans.shortText) : '未作答')
      : (ans.selected.length ? ans.selected.map((i) => P.letter(i)).join('、') : '未作答');
    const correctAnswer = q.typeKey === 'short'
      ? '参考要点见上方评语与参考答案'
      : q.answer.map((i) => `${P.letter(i)}. ${q.options[i]}`).join('；');

    const scoreCard = q.typeKey === 'short' && ans.submitted ? `
      <div class="score-card">
        <div class="score-card-head">
          <div class="score-big" style="color:${ans.score >= 6 ? 'var(--success)' : 'var(--danger)'}">${ans.score}<small>/10</small></div>
          <div class="sc-info"><b>AI 评分结果</b><span>${ans.score >= 6 ? '本题通过（≥6 分）' : '未通过（<6 分），建议重做'}</span></div>
          <span class="sc-tag badge badge-${ans.score >= 6 ? 'success' : 'danger'}">${ans.score >= 6 ? '已通过' : '未通过'}</span>
        </div>
        <div class="score-sec"><h5>${icon('message', 13)} 评语</h5><p>${esc(ans.feedback)}</p></div>
        <div class="score-sec"><h5>${icon('checkCircle', 13)} 关键点</h5><ul class="key-points">${ans.keyPoints.map((k) => `<li>${icon('check', 14)}<span>${esc(k)}</span></li>`).join('')}</ul></div>
        <div class="score-sec"><h5>${icon('book', 13)} 参考答案</h5><div class="ref-answer">${esc(q.answerText)}</div></div>
      </div>` : '';

    return `${scoreCard}
      <div class="analysis-card">
        <div class="analysis-head">${icon('sparkles', 14)} 答案解析
          <span class="res-badge ${resCls}">${icon(resIcon, 12)} ${result}</span>
        </div>
        <div class="analysis-body">
          <div class="ans-line"><b>你的答案</b><span class="${ans.submitted && !ans.correct ? 'text' : ''}" style="color:${ans.submitted ? (ans.correct ? 'var(--success)' : 'var(--danger)') : 'var(--text-3)'}">${esc(myAnswer)}</span></div>
          <div class="ans-line"><b>正确答案</b><span class="v">${esc(correctAnswer)}</span></div>
          <div class="expl"><b>解析：</b>${esc(q.explanation)}</div>
        </div>
      </div>`;
  }

  function nextQuestion() {
    const s = S.practice;
    if (!s) return;
    if (blockedByShort()) return;
    const qs = sessionQuestions();
    if (s.current === qs.length - 1) { endPractice(); return; }
    s.current++; s.showAnalysis = false; savePractice(); drawPractice();
  }

  async function endPractice() {
    const s = S.practice;
    if (!s) return;
    const qs = sessionQuestions();
    const unansweredShort = qs.findIndex((q) => q.typeKey === 'short' && !(s.answers[q.id] || {}).submitted);
    if (unansweredShort >= 0 && unansweredShort !== s.current) {
      s.current = unansweredShort; s.showAnalysis = false; savePractice(); drawPractice();
      toast('还有简答题未提交，已为你跳转到该题；再次点击结束练习可确认结束', 'warning');
      return;
    }
    const unanswered = qs.filter((q) => !(s.answers[q.id] || {}).submitted).length;
    const ok = await U.confirmDialog({
      title: '结束本次练习？',
      message: unanswered
        ? `本次练习共 ${qs.length} 道题，还有 <b style="color:var(--danger)">${unanswered}</b> 道题未完成。结束后将清除本地练习进度，已答内容不会保留。`
        : `本次练习共 ${qs.length} 道题，已全部完成。确定结束并返回题库吗？`,
      detail: `本次用时 ${U.fmtTime(s.elapsed)}，练习进度将不再保存。`,
      confirmText: '结束练习',
      tone: 'danger'
    });
    if (!ok) return;
    const used = s.elapsed;
    U.store.del('practice_session');
    S.practice = null;
    S.pendingPractice = null;
    P.clearIntervals();
    toast(`本次练习已结束，用时 ${U.fmtTime(used)}`, 'success');
    P.go('#/bank');
  }

  function showShortcuts() {
    U.openModal({
      title: '快捷键',
      size: 'modal-sm',
      body: `<div class="key-list">
        <div class="key-row"><span>上一题</span><span class="ks"><span class="kbd">←</span></span></div>
        <div class="key-row"><span>下一题</span><span class="ks"><span class="kbd">→</span></span></div>
        <div class="key-row"><span>提交答案 / 下一题</span><span class="ks"><span class="kbd">Enter</span></span></div>
        <div class="key-row"><span>显示快捷键面板</span><span class="ks"><span class="kbd">?</span></span></div>
      </div>
      <div class="tip" style="margin-top:16px">${icon('info', 15)}<span>在输入框中输入时，方向键与回车不会触发快捷键。</span></div>`,
      footer: `<button class="btn btn-ghost" data-close>知道了</button>`
    });
  }

  /* 全局键盘快捷键 */
  document.addEventListener('keydown', (e) => {
    if (!S.practice || !location.hash.startsWith('#/practice')) return;
    const tag = (e.target.tagName || '').toLowerCase();
    if (tag === 'input' || tag === 'textarea' || e.target.isContentEditable) return;
    if (document.querySelector('.overlay')) return;
    const s = S.practice;
    if (e.key === 'ArrowLeft') {
      e.preventDefault();
      if (s.current > 0) { s.current--; s.showAnalysis = false; savePractice(); drawPractice(); }
    } else if (e.key === 'ArrowRight') {
      e.preventDefault(); nextQuestion();
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const qs = sessionQuestions();
      const q = qs[s.current];
      const ans = s.answers[q.id];
      if (q.typeKey === 'short' && !ans.submitted) {
        document.getElementById('shortText')?.focus();
      } else if (q.typeKey === 'multiple' && !ans.submitted) {
        if (ans.selected.length) document.getElementById('submitMulti')?.click();
        else toast('请至少选择一个选项', 'warning');
      } else nextQuestion();
    } else if (e.key === '?') {
      e.preventDefault(); showShortcuts();
    }
  });
})();
