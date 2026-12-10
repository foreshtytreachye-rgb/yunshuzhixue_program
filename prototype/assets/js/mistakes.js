/* ============================================================
   云枢智学 · 错题本
   ============================================================ */
(function () {
  'use strict';
  const P = window.Portal;
  const { icon, esc, toast, S, U } = P;
  const app = document.getElementById('app');

  function levelOf(count) {
    if (count >= 3) return { label: '高频易错', cls: 'danger' };
    if (count === 2) return { label: '多次错误', cls: 'warning' };
    return { label: '偶尔错误', cls: 'info' };
  }
  function answerText(item) {
    const q = item.question;
    if (q.typeKey === 'short') return item.myAnswerText || '未作答';
    return (item.myAnswer || []).map((i) => P.letter(i)).join('、') || '未作答';
  }
  function correctText(item) {
    const q = item.question;
    return q.typeKey === 'short' ? '参考要点见解析' : q.answer.map((i) => P.letter(i)).join('、');
  }
  function pendingList() {
    return S.mistakes.filter((m) => !m.mastered);
  }

  P.page('mistakes', function () {
    if (!P.requireLogin()) return;
    if (S.redo) { drawRedo(); return; }
    drawBrowse();
  });

  /* ================= 浏览模式 ================= */
  function drawBrowse() {
    const all = S.mistakes;
    const total = all.length;
    const pending = all.filter((m) => !m.mastered);
    const mastered = all.filter((m) => m.mastered);
    const rate = total ? Math.round(mastered.length / total * 100) : 0;
    const top3 = pending.slice().sort((a, b) => b.wrongCount - a.wrongCount).slice(0, 3);
    const f = S.mcFilter;
    const categories = [...new Set(all.map((m) => m.question.subjectName))];

    let list = all.filter((m) => {
      if (f.status === '待复习' && m.mastered) return false;
      if (f.status === '已掌握' && !m.mastered) return false;
      if (f.category !== '全部分类' && m.question.subjectName !== f.category) return false;
      if (f.time !== '全部') {
        const days = f.time === '近 7 天' ? 7 : 30;
        if (m.lastWrong < P.dateAdd(P.TODAY, -days)) return false;
      }
      return true;
    });
    list = list.slice().sort(f.sort === '错误次数最多'
      ? (a, b) => b.wrongCount - a.wrongCount
      : (a, b) => (a.lastWrong < b.lastWrong ? 1 : -1));

    const sel = S.mcSelected;

    const content = P.pageHead('错题本', '把错题，变成下一次的得分', '集中复习答错的题目，每答对一次纠正进度 +1，连续答对 3 次自动标记为已掌握。') + `
    <div class="page-body" style="padding-top:26px"><div class="container">
      <div class="mistake-stats">
        <div class="ms-card"><span class="ms-ic" style="background:var(--primary-soft);color:var(--primary)">${icon('book', 19)}</span><div><div class="v">${total} <small>道</small></div><div class="k">错题总数</div></div></div>
        <div class="ms-card"><span class="ms-ic" style="background:var(--warning-soft);color:var(--warning)">${icon('clock', 19)}</span><div><div class="v">${pending.length} <small>道</small></div><div class="k">待复习</div></div></div>
        <div class="ms-card"><span class="ms-ic" style="background:var(--success-soft);color:var(--success)">${icon('checkCircle', 19)}</span><div><div class="v">${mastered.length} <small>道</small></div><div class="k">已掌握</div></div></div>
        <div class="ms-card"><span class="ms-ic" style="background:var(--info-soft);color:var(--info)">${icon('target', 19)}</span><div><div class="v">${rate}<small>%</small></div><div class="k">掌握率</div></div></div>
      </div>

      ${top3.length ? `<div class="top-mistakes">
        <div class="tm-head">${icon('fire', 16)}<b>高频错题 Top 3</b><span class="badge">按错误次数排序</span>
          <button class="btn btn-ghost btn-sm" id="redoAll" style="margin-left:auto;background:rgba(255,255,255,.1);border-color:rgba(255,255,255,.18);color:#e2e8f0">${icon('refresh', 13)} 重做全部待复习（${pending.length}）</button>
        </div>
        <div class="tm-grid">
          ${top3.map((m, i) => `
            <div class="tm-card" data-tm="${m.qid}">
              <div class="tm-top"><span class="rank r${i + 1}">${i + 1}</span> ${esc(m.question.subjectName)}</div>
              <div class="tm-stem">${esc(m.question.stem)}</div>
              <div class="tm-foot"><span>错误 ${m.wrongCount} 次 · 已纠正 ${m.correctStreak}/3</span><span class="go">去重做 ${icon('arrowRight', 11)}</span></div>
            </div>`).join('')}
        </div>
      </div>` : ''}

      <div class="filter-bar">
        <div class="seg">
          ${['全部', '待复习', '已掌握'].map((t) => `<button class="${f.status === t ? 'active' : ''}" data-status="${t}">${t}</button>`).join('')}
        </div>
        <select class="select" id="fCategory">
          <option>全部分类</option>
          ${categories.map((c) => `<option ${f.category === c ? 'selected' : ''}>${esc(c)}</option>`).join('')}
        </select>
        <select class="select" id="fTime">
          ${['全部', '近 7 天', '近 30 天'].map((t) => `<option ${f.time === t ? 'selected' : ''}>${t === '全部' ? '全部时间' : t}</option>`).join('')}
        </select>
        <select class="select" id="fSort">
          ${['最近答错', '错误次数最多'].map((t) => `<option ${f.sort === t ? 'selected' : ''}>${t === '最近答错' ? '按最近答错' : '按错误次数'}</option>`).join('')}
        </select>
        <span class="count">共 ${list.length} 道错题</span>
      </div>

      <div class="mistake-list">
        ${list.length ? list.map((m) => {
          const q = m.question;
          const lv = levelOf(m.wrongCount);
          const isSel = sel.has(m.qid);
          return `<div class="mistake-card ${m.mastered ? 'mastered' : ''}">
            <div class="mc-top">
              <span class="mc-check"><span class="checkbox ${isSel ? 'checked' : ''}" data-check="${m.qid}">${icon('check', 11)}</span></span>
              <div class="mc-content">
                <div class="mc-badges">
                  ${m.mastered ? `<span class="badge badge-success">${icon('check', 11)} 已掌握</span>` : `<span class="badge badge-${lv.cls}">${lv.label}</span>`}
                  <span class="badge badge-outline">${esc(q.type)}</span>
                  ${U.levelBadge(q.difficulty)}
                </div>
                <div class="mc-stem">${esc(q.stem)}</div>
                <div class="mc-cat">
                  <span>${icon('layers', 12)} ${esc(q.subjectName)} · ${esc(q.stageName)}</span>
                  <span>${icon('calendar', 12)} 最近答错 ${m.lastWrong}</span>
                  <span>${icon('refresh', 12)} 错误 ${m.wrongCount} 次</span>
                </div>
                <div class="mc-answers">
                  <div class="mc-ans"><b>你的答案</b><span class="wrong-v">${esc(answerText(m))}</span></div>
                  <div class="mc-ans"><b>正确答案</b><span class="right-v">${esc(correctText(m))}</span></div>
                </div>
                <div class="mc-progress">
                  <span>纠正进度 ${m.correctStreak}/3 次</span>
                  <span class="mc-dots">${[1, 2, 3].map((i) => `<i class="${i <= m.correctStreak ? 'on' : ''}"></i>`).join('')}</span>
                  ${m.correctStreak >= 3 ? '<span style="color:var(--success)">已掌握</span>' : ''}
                </div>
              </div>
              <div class="mc-actions">
                <button class="btn btn-primary btn-sm" data-redo="${m.qid}">${icon('play', 12)} 重新做题</button>
                ${m.mastered ? '' : `<button class="btn btn-ghost btn-sm" data-master="${m.qid}">${icon('check', 12)} 标记已掌握</button>`}
                <div class="mc-tools">
                  <button class="btn btn-icon" title="移除错题" data-remove="${m.qid}">${icon('trash', 15)}</button>
                </div>
              </div>
            </div>
          </div>`;
        }).join('') : U.emptyState('暂无错题', '保持练习，错题会自动收录到这里', `<a class="btn btn-primary btn-sm" href="#/bank">去题库练习</a>`)}
      </div>
    </div></div>

    <div class="bulk-bar ${sel.size ? 'show' : ''}">
      <span class="sel-info">已选择 <b>${sel.size}</b> 项</span>
      <div class="bb-actions">
        <button class="btn btn-success btn-sm" data-batch-master>${icon('check', 13)} 批量标记已掌握</button>
        <button class="btn btn-danger-soft btn-sm" data-batch-remove>${icon('trash', 13)} 批量移除</button>
        <button class="btn btn-ghost btn-sm" data-batch-clear>取消选择</button>
      </div>
    </div>`;

    P.mount(content, 'mistakes');

    /* 筛选 */
    app.querySelectorAll('[data-status]').forEach((b) => b.addEventListener('click', () => {
      S.mcFilter.status = b.dataset.status; sel.clear(); drawBrowse();
    }));
    const fc = app.querySelector('#fCategory');
    fc.addEventListener('change', () => { S.mcFilter.category = fc.value === '全部分类' ? '全部分类' : fc.value; sel.clear(); drawBrowse(); });
    const ft = app.querySelector('#fTime');
    ft.addEventListener('change', () => { S.mcFilter.time = ft.value === '全部时间' ? '全部' : ft.value; sel.clear(); drawBrowse(); });
    const fs = app.querySelector('#fSort');
    fs.addEventListener('change', () => { S.mcFilter.sort = fs.value === '按最近答错' ? '最近答错' : '错误次数最多'; drawBrowse(); });

    /* 高频卡 */
    app.querySelectorAll('[data-tm]').forEach((b) => b.addEventListener('click', () => {
      const m = S.mistakes.find((x) => x.qid === b.dataset.tm);
      if (m) startRedo([m]);
    }));
    app.querySelector('#redoAll')?.addEventListener('click', () => {
      if (!pending.length) { toast('当前没有待复习的错题', 'info'); return; }
      startRedo(pending.slice().sort((a, b) => b.wrongCount - a.wrongCount));
    });

    /* 多选 */
    app.querySelectorAll('[data-check]').forEach((b) => b.addEventListener('click', (e) => {
      e.stopPropagation();
      const id = b.dataset.check;
      if (sel.has(id)) sel.delete(id); else sel.add(id);
      drawBrowse();
    }));

    /* 卡片操作 */
    app.querySelectorAll('[data-redo]').forEach((b) => b.addEventListener('click', () => {
      const m = S.mistakes.find((x) => x.qid === b.dataset.redo);
      if (m) startRedo([m]);
    }));
    app.querySelectorAll('[data-master]').forEach((b) => b.addEventListener('click', async () => {
      const m = S.mistakes.find((x) => x.qid === b.dataset.master);
      if (!m) return;
      const ok = await U.confirmDialog({
        title: '标记为已掌握？', message: '标记后该题将不再出现在待复习列表中，但仍保留在错题本内。',
        confirmText: '标记已掌握', tone: 'warning'
      });
      if (!ok) return;
      m.mastered = true;
      m.correctStreak = 3;
      toast('已标记为掌握', 'success');
      drawBrowse();
    }));
    app.querySelectorAll('[data-remove]').forEach((b) => b.addEventListener('click', async () => {
      const m = S.mistakes.find((x) => x.qid === b.dataset.remove);
      if (!m) return;
      const ok = await U.confirmDialog({
        title: '移除这道错题？', message: '移除后将不再出现在你的错题本中，此操作不可撤销。',
        confirmText: '移除错题'
      });
      if (!ok) return;
      S.mistakes = S.mistakes.filter((x) => x.qid !== m.qid);
      sel.delete(m.qid);
      toast('已从错题本移除');
      drawBrowse();
    }));

    /* 批量 */
    app.querySelector('[data-batch-master]')?.addEventListener('click', async () => {
      if (!sel.size) { toast('请先勾选错题', 'warning'); return; }
      const ok = await U.confirmDialog({
        title: `批量标记 ${sel.size} 道错题为已掌握？`, message: '标记后这些题目将移入「已掌握」，不再出现在待复习列表。',
        confirmText: '批量标记', tone: 'warning'
      });
      if (!ok) return;
      S.mistakes.forEach((m) => { if (sel.has(m.qid)) { m.mastered = true; m.correctStreak = 3; } });
      sel.clear(); toast('已批量标记为掌握'); drawBrowse();
    });
    app.querySelector('[data-batch-remove]')?.addEventListener('click', async () => {
      if (!sel.size) { toast('请先勾选错题', 'warning'); return; }
      const ok = await U.confirmDialog({
        title: `批量移除 ${sel.size} 道错题？`, message: '移除后这些题目将不再出现在错题本中，操作不可撤销。',
        confirmText: '批量移除'
      });
      if (!ok) return;
      S.mistakes = S.mistakes.filter((m) => !sel.has(m.qid));
      sel.clear(); toast('已批量移除'); drawBrowse();
    });
    app.querySelector('[data-batch-clear]')?.addEventListener('click', () => { sel.clear(); drawBrowse(); });
  }

  /* ================= 重做模式 ================= */
  function startRedo(items) {
    if (!items || !items.length) { toast('没有待复习的错题', 'info'); return; }
    S.mcSelected.clear();
    S.redo = { items, idx: 0, selected: [], submitted: false, correct: null, finished: false };
    drawRedo();
  }

  function drawRedo() {
    const r = S.redo;
    if (!r) { drawBrowse(); return; }
    const items = r.items;

    if (r.finished) {
      const content = `<div class="page-body"><div class="container" style="max-width:760px">
        <div class="card" style="padding:52px 30px;text-align:center">
          <div style="width:72px;height:72px;border-radius:50%;background:var(--success-soft);color:var(--success);display:grid;place-items:center;margin:0 auto 20px">${icon('checkCircle', 36)}</div>
          <div class="h2" style="font-size:24px">本轮错题重做完成</div>
          <p class="text-3" style="margin-top:8px">共重做 ${items.length} 道题，答对的题目已累计纠正次数，达到 3 次的题目已自动标记为已掌握。</p>
          <div class="row" style="justify-content:center;gap:10px;margin-top:24px">
            <button class="btn btn-ghost" id="backBrowse">返回错题本</button>
            <button class="btn btn-primary" id="redoAgain">${icon('refresh', 14)} 再练一轮</button>
          </div>
        </div>
      </div></div>`;
      P.mount(content, 'mistakes');
      document.getElementById('backBrowse').addEventListener('click', () => { S.redo = null; drawBrowse(); });
      document.getElementById('redoAgain').addEventListener('click', () => startRedo(items));
      return;
    }

    const item = items[r.idx];
    const q = item.question;
    const pct = Math.round((r.idx + 1) / items.length * 100);
    const noOptions = q.typeKey === 'short' || !q.options.length;

    const optionsHtml = noOptions
      ? `<div class="tip" style="margin-top:8px;font-size:13px;padding:16px">${icon('info', 17)}<span><b>此题暂无可选的答题选项，请自行复习。</b><br>正确答案：${esc(q.answerText || q.explanation)}</span></div>`
      : `<div class="options">
          ${q.options.map((o, i) => {
            const isCorrect = q.answer.includes(i);
            const isSelected = r.selected.includes(i);
            let cls = '';
            if (r.submitted) {
              cls = 'disabled';
              if (isCorrect) cls += ' correct';
              else if (isSelected) cls += ' wrong';
            } else if (isSelected) cls += ' selected';
            return `<div class="option ${cls}" data-ropt="${i}">
              <span class="opt-key">${P.letter(i)}</span>
              <span class="opt-text">${esc(o)}</span>
              <span class="opt-mark">${r.submitted ? (isCorrect ? icon('check', 18) : (isSelected ? icon('x', 18) : '')) : (isSelected ? icon('check', 18) : '')}</span>
              ${r.submitted && isCorrect ? `<span class="opt-correct-tag">正确答案</span>` : ''}
            </div>`;
          }).join('')}
        </div>
        ${q.typeKey === 'multiple' && !r.submitted ? `<div class="submit-row"><button class="btn btn-primary" id="redoSubmit" ${r.selected.length ? '' : 'disabled'}>${icon('check', 14)} 提交答案</button></div>` : ''}
        ${q.typeKey === 'single' || q.typeKey === 'judge' ? `<div class="multi-hint">${icon('info', 13)} 选择后立即判分</div>` : ''}`;

    const analysis = r.submitted ? `
      <div class="analysis-card">
        <div class="analysis-head">${icon('sparkles', 14)} 答案解析
          <span class="res-badge ${r.correct ? 'res-ok' : 'res-no'}">${icon(r.correct ? 'checkCircle' : 'x', 12)} ${r.correct ? '回答正确' : '回答错误'}</span>
        </div>
        <div class="analysis-body">
          <div class="ans-line"><b>你的答案</b><span style="color:${r.correct ? 'var(--success)' : 'var(--danger)'}">${r.selected.map((i) => P.letter(i)).join('、') || '未作答'}</span></div>
          <div class="ans-line"><b>正确答案</b><span class="v">${q.options.length ? q.answer.map((i) => P.letter(i)).join('、') : '见上方参考要点'}</span></div>
          <div class="expl"><b>解析：</b>${esc(q.explanation)}</div>
          ${r.correct ? `<div class="tip" style="margin-top:12px;background:var(--success-soft);color:#047857">${icon('checkCircle', 15)}<span>本题已纠正 ${item.correctStreak}/3 次${item.mastered ? '，已自动标记为已掌握 🎉' : '，继续加油'}</span></div>` : ''}
        </div>
      </div>` : '';

    const content = `
      <div class="page-hero"><div class="container" style="max-width:900px">
        <div class="row-between">
          <div><div class="eyebrow">错题重做</div><h1 style="font-size:27px">把这道题，真正弄懂</h1></div>
          <button class="btn btn-ghost btn-sm" id="exitRedo">${icon('chevronLeft', 14)} 退出练习</button>
        </div>
      </div></div>
      <div class="page-body"><div class="container redo-shell">
        <div class="redo-progress">
          <span class="small text-3" style="white-space:nowrap">第 ${r.idx + 1} / ${items.length} 题</span>
          <div class="progress"><span style="width:${pct}%"></span></div>
          <span class="small strong" style="color:var(--primary)">${pct}%</span>
        </div>
        <div class="card" style="overflow:hidden">
          <div class="pm-scroll" style="padding:26px 30px">
            <div class="pm-qhead">
              ${U.typeBadge(q.type)} ${U.levelBadge(q.difficulty)}
              <span class="tag">${esc(q.subjectName)} · ${esc(q.stageName)}</span>
              <span class="qindex">错误 ${item.wrongCount} 次 · 已纠正 ${item.correctStreak}/3</span>
            </div>
            <div class="pm-stem">${esc(q.stem)}</div>
            ${optionsHtml}
            ${analysis}
          </div>
          <div class="pm-foot">
            <button class="btn btn-ghost" id="redoPrev" ${r.idx === 0 ? 'disabled' : ''}>${icon('arrowLeft', 15)} 上一题</button>
            <div class="right">
              <button class="btn btn-primary" id="redoNext">${r.idx === items.length - 1 ? '完成' : '下一题'} ${icon('arrowRight', 15)}</button>
            </div>
          </div>
        </div>
      </div></div>`;

    P.mount(content, 'mistakes');

    document.getElementById('exitRedo').addEventListener('click', async () => {
      const ok = await U.confirmDialog({ title: '退出错题重做？', message: '本次未完成的重做进度将不会保留。', confirmText: '退出练习', tone: 'warning' });
      if (ok) { S.redo = null; drawBrowse(); }
    });
    document.getElementById('redoPrev').addEventListener('click', () => {
      if (r.idx === 0) return;
      r.idx--; r.selected = []; r.submitted = false; r.correct = null; drawRedo();
    });
    document.getElementById('redoNext').addEventListener('click', () => {
      if (!r.submitted && !noOptions) {
        // 未作答也允许跳过，保证浏览式复习流畅
      }
      if (r.idx === items.length - 1) { r.finished = true; drawRedo(); return; }
      r.idx++; r.selected = []; r.submitted = false; r.correct = null; drawRedo();
    });

    document.querySelectorAll('[data-ropt]').forEach((el) => el.addEventListener('click', () => {
      if (r.submitted) return;
      const i = +el.dataset.ropt;
      if (q.typeKey === 'multiple') {
        const k = r.selected.indexOf(i);
        if (k >= 0) r.selected.splice(k, 1); else r.selected.push(i);
        drawRedo();
      } else {
        r.selected = [i];
        submitRedo(true);
      }
    }));
    document.getElementById('redoSubmit')?.addEventListener('click', () => { if (r.selected.length) submitRedo(true); });

    function submitRedo() {
      r.submitted = true;
      r.correct = r.selected.length === q.answer.length && r.selected.every((x) => q.answer.includes(x));
      if (r.correct) {
        item.correctStreak = Math.min(3, (item.correctStreak || 0) + 1);
        if (item.correctStreak >= 3) item.mastered = true;
        toast(item.mastered ? '回答正确，已累计纠正 3 次，自动标记为已掌握 🎉' : `回答正确，已纠正 ${item.correctStreak}/3 次`, 'success');
      } else {
        toast('回答错误，看看解析再试一次', 'error');
      }
      drawRedo();
    }
  }
})();
