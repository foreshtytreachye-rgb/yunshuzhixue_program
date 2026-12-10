/* ============================================================
   云枢智学 · 管理端 · 题库管理 & 面试题库管理
   ============================================================ */
(function () {
  'use strict';
  const A = window.Admin;
  const { S, icon, esc, toast, U, app } = A;

  function markErr(el, msg) {
    if (!el) return;
    el.classList.add('is-error');
    el.focus();
    U.shake(el);
    toast(msg, 'warning');
    el.addEventListener('input', () => el.classList.remove('is-error'), { once: true });
  }
  function stageOptions(selected) {
    return `<option value="">请选择阶段</option>` + DB.subjects.map((s) =>
      `<optgroup label="${esc(s.name)}">${s.stages.map((st) => `<option value="${st.id}" ${selected === st.id ? 'selected' : ''}>${esc(s.name)} / ${esc(st.name)}</option>`).join('')}</optgroup>`
    ).join('');
  }
  function typeLabel(key) { return { single: '单选', multiple: '多选', judge: '判断', short: '简答' }[key] || key; }

  /* ================= 题库管理 ================= */
  if (!S.questions) {
    S.questions = DB.allQuestions.map((q, i) => {
      let status = '已上架';
      if (i % 5 === 0 && i < 60) status = '待审核';
      else if (i % 13 === 1) status = '已下架';
      else if (i % 17 === 2) status = '草稿';
      else if (i % 19 === 3) status = '已驳回';
      return { ...q, status };
    });
  }
  function displayQNo(q) { return 'Q' + String(10000 + (DB.hash(q.id) % 89999)); }
  if (!S.qFilter) S.qFilter = { kw: '', stage: '全部阶段', type: '全部题型', diff: '全部难度', status: '全部状态' };
  if (!S.qSelected) S.qSelected = new Set();
  S.qPage = S.qPage || 1;
  const Q_PAGE_SIZE = 10;

  A.page('questions', function () {
    document.title = '题库管理 · 云枢智学管理后台';
    drawQuestions();
  });

  function drawQuestions() {
    const all = S.questions;
    const stats = {
      total: all.length,
      published: all.filter((q) => q.status === '已上架').length,
      pending: all.filter((q) => q.status === '待审核').length,
      single: all.filter((q) => q.typeKey === 'single').length,
      multiple: all.filter((q) => q.typeKey === 'multiple').length,
      judge: all.filter((q) => q.typeKey === 'judge').length,
      short: all.filter((q) => q.typeKey === 'short').length
    };
    const f = S.qFilter;
    const content = `
      <div class="a-stats seven">
        ${[
          ['题目总数', stats.total, 'file', 'var(--primary-soft)', 'var(--primary)'],
          ['已上架', stats.published, 'checkCircle', 'var(--success-soft)', 'var(--success)'],
          ['待审核', stats.pending, 'clock', 'var(--warning-soft)', 'var(--warning)'],
          ['单选题', stats.single, 'target', 'var(--info-soft)', 'var(--info)'],
          ['多选题', stats.multiple, 'list', 'var(--primary-soft)', 'var(--primary)'],
          ['判断题', stats.judge, 'check', '#ecfeff', '#0891b2'],
          ['简答题', stats.short, 'message', '#fdf2f8', '#db2777']
        ].map(([l, v, ic, bg, fg]) => `
          <div class="a-stat"><div class="as-top"><span class="as-label">${l}</span><span class="as-ico" style="width:30px;height:30px;border-radius:8px;background:${bg};color:${fg}">${icon(ic, 15)}</span></div>
          <div class="as-num" style="font-size:24px">${v}</div></div>`).join('')}
      </div>

      <div class="a-filters">
        <div class="search">${icon('search', 15)}<input class="input" id="qKw" placeholder="搜索题目关键词…" value="${esc(f.kw)}"></div>
        <select class="select" id="qStage" style="min-width:170px">
          <option value="">全部阶段</option>
          ${DB.subjects.map((s) => `<optgroup label="${esc(s.name)}">${s.stages.map((st) => `<option value="${st.id}" ${f.stage === st.id ? 'selected' : ''}>${esc(st.name)}</option>`).join('')}</optgroup>`).join('')}
        </select>
        <select class="select" id="qType">${['全部题型', '单选', '多选', '判断', '简答'].map((t) => `<option ${f.type === t ? 'selected' : ''}>${t}</option>`).join('')}</select>
        <select class="select" id="qDiff">${['全部难度', '简单', '中等', '困难'].map((t) => `<option ${f.diff === t ? 'selected' : ''}>${t}</option>`).join('')}</select>
        <select class="select" id="qStatus">${['全部状态', '已上架', '已下架', '待审核', '草稿', '已驳回'].map((t) => `<option ${f.status === t ? 'selected' : ''}>${t}</option>`).join('')}</select>
        <span class="spacer"></span>
        <button class="btn btn-text btn-sm" id="qReset">重置</button>
      </div>

      <div class="a-table-card">
        <div class="a-table-head">
          <div class="t">${icon('file', 15)} 题目列表 <span id="qFilterCount"></span></div>
          <div class="row gap-8">
            <span class="text-3 tiny">审核流：新增 → 待审核 → 已上架</span>
          </div>
        </div>
        <div id="qBulkHost"></div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr>
              <th class="check-cell"><span class="checkbox" id="qAll">${icon('check', 11)}</span></th>
              <th style="width:76px">ID</th><th>题目</th><th style="width:150px">阶段</th><th style="width:68px">类型</th><th style="width:68px">难度</th><th style="width:86px">状态</th><th style="width:120px">创建时间</th><th style="width:210px">操作</th>
            </tr></thead>
            <tbody id="qRows"></tbody>
          </table>
        </div>
        <div class="a-table-foot">
          <span class="total" id="qFoot"></span>
          <div id="qPager"></div>
        </div>
      </div>`;

    A.layout({
      title: '题库管理', subtitle: '题目的录入、审核、上下架与批量维护，支持 Excel 导入导出。', active: 'questions', content,
      actions: `<button class="btn btn-ghost" id="qImport">${icon('upload', 15)} 导入 Excel</button><button class="btn btn-ghost" id="qExport">${icon('download', 15)} 导出 Excel</button><button class="btn btn-primary" id="qAdd">${icon('plus', 15)} 新增题目</button>`
    });

    function applyFilter() {
      const f = S.qFilter;
      return S.questions.filter((q) => {
        if (f.kw && !q.stem.includes(f.kw) && !q.tags.some((t) => t.includes(f.kw))) return false;
        if (f.stage !== '全部阶段' && q.stageId !== f.stage) return false;
        if (f.type !== '全部题型' && q.type !== f.type) return false;
        if (f.diff !== '全部难度' && q.difficulty !== f.diff) return false;
        if (f.status !== '全部状态' && q.status !== f.status) return false;
        return true;
      });
    }

    function renderTable() {
      const list = applyFilter();
      const pages = Math.max(1, Math.ceil(list.length / Q_PAGE_SIZE));
      if (S.qPage > pages) S.qPage = 1;
      const cur = list.slice((S.qPage - 1) * Q_PAGE_SIZE, S.qPage * Q_PAGE_SIZE);
      const host = document.getElementById('qRows');
      if (!host) return;
      document.getElementById('qFilterCount').textContent = `筛选出 ${list.length} 道`;
      document.getElementById('qFoot').textContent = `共 ${list.length} 道题目 · 第 ${S.qPage} / ${pages} 页`;
      if (!list.length) {
        host.innerHTML = `<tr class="empty-row"><td colspan="9">${U.emptyState('暂无匹配的题目，试试调整筛选条件', '导入或新增题目后会显示在这里')}</td></tr>`;
        document.getElementById('qBulkHost').innerHTML = '';
        document.getElementById('qPager').innerHTML = '';
        return;
      }
      host.innerHTML = cur.map((q) => `
        <tr data-row="${q.id}">
          <td class="check-cell"><span class="checkbox ${S.qSelected.has(q.id) ? 'checked' : ''}" data-qcheck="${q.id}">${icon('check', 11)}</span></td>
          <td class="mono tiny" style="color:var(--text-3)">${displayQNo(q)}</td>
          <td><div class="stem-cell" data-qdetail="${q.id}" title="${esc(q.stem)}">${esc(q.stem)}</div><div class="cell-sub">${q.tags.map((t) => '#' + t).join(' ')}</div></td>
          <td class="small text-2">${esc(q.stageName)}</td>
          <td>${U.typeBadge(q.type)}</td>
          <td>${U.levelBadge(q.difficulty)}</td>
          <td>${A.statusBadge(q.status)}</td>
          <td class="small text-3">${esc(q.createdAt)}</td>
          <td>${qActions(q)}</td>
        </tr>`).join('');

      /* 批量条 */
      const bulk = document.getElementById('qBulkHost');
      if (S.qSelected.size) {
        bulk.innerHTML = `<div class="a-bulk"><span>已选择 <b>${S.qSelected.size}</b> 道题目</span>
          <button class="btn btn-soft" data-bulk="上架">${icon('arrowUp', 12)} 批量上架</button>
          <button class="btn btn-ghost" data-bulk="下架">${icon('arrowDown', 12)} 批量下架</button>
          <button class="btn btn-danger-soft" data-bulk="删除">${icon('trash', 12)} 批量删除</button>
          <button class="clear" data-bulk="清空">取消选择</button></div>`;
        bulk.querySelectorAll('[data-bulk]').forEach((b) => b.addEventListener('click', () => handleBulk(b.dataset.bulk)));
      } else bulk.innerHTML = '';

      /* 全选当前页 */
      const allBox = document.getElementById('qAll');
      const allChecked = cur.length > 0 && cur.every((q) => S.qSelected.has(q.id));
      allBox.classList.toggle('checked', allChecked);
      allBox.onclick = () => {
        if (allChecked) cur.forEach((q) => S.qSelected.delete(q.id));
        else cur.forEach((q) => S.qSelected.add(q.id));
        renderTable();
      };

      /* 勾选 */
      host.querySelectorAll('[data-qcheck]').forEach((b) => b.addEventListener('click', (e) => {
        e.stopPropagation();
        const id = b.dataset.qcheck;
        if (S.qSelected.has(id)) S.qSelected.delete(id); else S.qSelected.add(id);
        renderTable();
      }));
      /* 详情 */
      host.querySelectorAll('[data-qdetail]').forEach((b) => b.addEventListener('click', () => openQuestionDetail(b.dataset.qdetail)));
      /* 行操作 */
      host.querySelectorAll('[data-act]').forEach((b) => b.addEventListener('click', (e) => {
        e.stopPropagation();
        const q = S.questions.find((x) => x.id === b.dataset.id);
        if (!q) return;
        const act = b.dataset.act;
        if (act === 'edit') openQuestionForm(q);
        else if (act === 'delete') deleteQuestion(q);
        else changeStatus([q], act);
      }));

      /* 分页 */
      document.getElementById('qPager').innerHTML = '';
      U.mountPager(document.getElementById('qPager'), list.length, S.qPage, Q_PAGE_SIZE, (p) => { S.qPage = p; renderTable(); });
    }

    function qActions(q) {
      const id = q.id;
      const btns = [];
      if (q.status === '待审核') {
        btns.push(`<button class="btn ok" data-act="通过" data-id="${id}">${icon('check', 12)} 通过</button>`);
        btns.push(`<button class="btn warn" data-act="不通过" data-id="${id}">${icon('x', 12)} 不通过</button>`);
      } else if (q.status === '已驳回' || q.status === '草稿') {
        btns.push(`<button class="btn ok" data-act="重新提交" data-id="${id}">${icon('refresh', 12)} ${q.status === '草稿' ? '提交审核' : '重新提交'}</button>`);
      } else if (q.status === '已上架') {
        btns.push(`<button class="btn warn" data-act="下架" data-id="${id}">${icon('arrowDown', 12)} 下架</button>`);
      } else if (q.status === '已下架') {
        btns.push(`<button class="btn ok" data-act="上架" data-id="${id}">${icon('arrowUp', 12)} 上架</button>`);
      }
      btns.push(`<button class="btn" data-act="edit" data-id="${id}">${icon('edit', 12)} 编辑</button>`);
      btns.push(`<button class="btn danger" data-act="delete" data-id="${id}">${icon('trash', 12)} 删除</button>`);
      return `<div class="row-actions">${btns.join('')}</div>`;
    }

    function changeStatus(items, act) {
      if (!items.length) return;
      if (act === '删除') return deleteQuestion(items[0]);
      const confirmNeeded = ['通过', '不通过', '下架', '上架', '重新提交'].includes(act);
      const doIt = () => {
        items.forEach((q) => {
          if (act === '下架') q.status = '已下架';
          else if (act === '上架') q.status = '待审核';
          else if (act === '通过') q.status = '已上架';
          else if (act === '不通过') q.status = '已驳回';
          else if (act === '重新提交') q.status = '待审核';
        });
        toast(`已${act === '上架' ? '提交上架审核' : act} ${items.length} 道题目`, 'success');
        drawQuestions();
      };
      if (confirmNeeded) {
        U.confirmDialog({
          title: `确认${act}？`,
          message: `将对选中的 <b>${items.length}</b> 道题目执行「${act}」操作。`,
          confirmText: act, tone: act === '下架' || act === '不通过' ? 'danger' : 'warning'
        }).then((ok) => { if (ok) doIt(); });
      } else doIt();
    }

    async function handleBulk(act) {
      const items = S.questions.filter((q) => S.qSelected.has(q.id));
      if (!items.length) { toast('请先勾选题目', 'warning'); return; }
      if (act === '清空') { S.qSelected.clear(); renderTable(); return; }
      if (act === '删除') {
        const ok = await U.confirmDialog({
          title: `批量删除 ${items.length} 道题目？`, message: '删除为逻辑删除，题目将从列表移除。请确认这些题目不再需要被学习路线或阶段引用。',
          confirmText: '批量删除'
        });
        if (!ok) return;
        S.questions = S.questions.filter((q) => !S.qSelected.has(q.id));
        S.qSelected.clear();
        toast('已批量删除题目', 'success');
        drawQuestions();
        return;
      }
      const target = act === '上架' ? '已上架' : '已下架';
      const ok = await U.confirmDialog({
        title: `批量${act} ${items.length} 道题目？`,
        message: `操作后题目状态将更新为「${target}」。`,
        confirmText: `批量${act}`, tone: act === '下架' ? 'danger' : 'warning'
      });
      if (!ok) return;
      items.forEach((q) => { q.status = target; });
      S.qSelected.clear();
      toast(`已批量${act} ${items.length} 道题目`, 'success');
      drawQuestions();
    }

    function deleteQuestion(q) {
      U.confirmDialog({
        title: '删除题目？', message: `题目「${esc(q.stem.slice(0, 36))}…」将从题库中移除（逻辑删除），相关答题统计不再展示。`,
        confirmText: '删除题目'
      }).then((ok) => {
        if (!ok) return;
        S.questions = S.questions.filter((x) => x.id !== q.id);
        S.qSelected.delete(q.id);
        toast('题目已删除', 'success');
        drawQuestions();
      });
    }

    /* 筛选 */
    const kw = document.getElementById('qKw');
    kw.addEventListener('input', U.debounce(() => { S.qFilter.kw = kw.value.trim(); S.qPage = 1; renderTable(); }, 240));
    document.getElementById('qStage').addEventListener('change', (e) => { S.qFilter.stage = e.target.value || '全部阶段'; S.qPage = 1; renderTable(); });
    document.getElementById('qType').addEventListener('change', (e) => { S.qFilter.type = e.target.value; S.qPage = 1; renderTable(); });
    document.getElementById('qDiff').addEventListener('change', (e) => { S.qFilter.diff = e.target.value; S.qPage = 1; renderTable(); });
    document.getElementById('qStatus').addEventListener('change', (e) => { S.qFilter.status = e.target.value; S.qPage = 1; renderTable(); });
    document.getElementById('qReset').addEventListener('click', () => {
      S.qFilter = { kw: '', stage: '全部阶段', type: '全部题型', diff: '全部难度', status: '全部状态' };
      S.qPage = 1; drawQuestions();
    });

    document.getElementById('qAdd').addEventListener('click', () => openQuestionForm(null));
    document.getElementById('qImport').addEventListener('click', openQuestionImport);
    document.getElementById('qExport').addEventListener('click', () => {
      const list = applyFilter();
      const headers = ['学科', '阶段', '题干', '题型', '难度', '选项A', '选项B', '选项C', '选项D', '选项E', '选项F', '正确答案', '解析', '标签'];
      const rows = list.map((q) => [
        q.subjectName, q.stageName, q.stem, q.type, q.difficulty,
        ...Array.from({ length: 6 }).map((_, i) => q.options[i] || ''),
        q.typeKey === 'short' ? q.answerText : q.typeKey === 'judge' ? q.options[q.answer[0]] : q.answer.map((i) => 'ABCDEF'[i]).join(','),
        q.explanation, q.tags.join(',')
      ]);
      A.exportCsv('云枢智学-题库导出.csv', headers, rows);
      toast(`已导出 ${list.length} 道题目（上限 1 万行）`, 'success');
    });

    renderTable();
  }

  /* ---------- 题目详情 ---------- */
  function openQuestionDetail(qid) {
    const q = S.questions.find((x) => x.id === qid);
    if (!q) return;
    const opts = q.typeKey === 'short' ? '' : `<div class="q-detail-opts">
      ${q.options.map((o, i) => `<div class="q-detail-opt ${q.answer.includes(i) ? 'correct' : ''}"><span class="k">${'ABCDEF'[i]}</span><span>${esc(o)}</span>${q.answer.includes(i) ? `<span style="margin-left:auto;font-size:10px">正确答案</span>` : ''}</div>`).join('')}
    </div>`;
    const footerActions = [];
    if (q.status === '待审核') footerActions.push(`<button class="btn btn-danger-soft" data-dact="不通过">不通过</button><button class="btn btn-success" data-dact="通过">审核通过</button>`);
    if (q.status === '已上架') footerActions.push(`<button class="btn btn-ghost" data-dact="下架">下架</button>`);
    if (q.status === '已下架') footerActions.push(`<button class="btn btn-soft" data-dact="上架">上架（进入审核）</button>`);
    if (q.status === '已驳回' || q.status === '草稿') footerActions.push(`<button class="btn btn-soft" data-dact="重新提交">${q.status === '草稿' ? '提交审核' : '重新提交'}</button>`);
    footerActions.push(`<button class="btn btn-ghost" data-dact="edit">${icon('edit', 14)} 编辑</button>`);
    footerActions.push(`<button class="btn btn-danger-soft" data-dact="delete">${icon('trash', 14)} 删除</button>`);

    const d = U.openDrawer({
      title: '题目详情', desc: `${q.subjectName} · ${q.stageName}`,
      wide: true,
      body: `
        <div class="row gap-8" style="margin-bottom:12px">${U.typeBadge(q.type)}${U.levelBadge(q.difficulty)}${A.statusBadge(q.status)}</div>
        <div class="q-detail-stem">${esc(q.stem)}</div>
        ${opts}
        ${q.typeKey === 'short' ? `<div class="detail-section-title">${icon('book', 14)} 参考答案</div><div class="ref-answer">${esc(q.answerText || '（未填写）')}</div>` : ''}
        <div class="detail-section-title">${icon('info', 14)} 解析</div>
        <div style="font-size:12.5px;line-height:1.8;color:var(--text-2)">${esc(q.explanation || '暂无解析')}</div>
        <div class="detail-section-title">${icon('target', 14)} 答题统计</div>
        <div class="q-stats-box">
          <div class="q-stat-box"><b>${q.attempts}</b><span>答题次数</span></div>
          <div class="q-stat-box"><b>${Math.round(q.attempts * q.correctRate / 100)}</b><span>正确次数</span></div>
          <div class="q-stat-box"><b style="color:var(--success)">${q.correctRate}%</b><span>正确率</span></div>
        </div>
        <div class="detail-section-title">${icon('file', 14)} 基本信息</div>
        <div class="detail-meta-grid">
          <div class="detail-meta"><span class="k">题目 ID</span><span class="v">${esc(q.id)}</span></div>
          <div class="detail-meta"><span class="k">创建时间</span><span class="v">${esc(q.createdAt)}</span></div>
          <div class="detail-meta"><span class="k">题目标签</span><span class="v">${q.tags.join('、') || '—'}</span></div>
          <div class="detail-meta"><span class="k">状态</span><span class="v">${q.status}</span></div>
        </div>`,
      footer: footerActions.join('')
    });
    d.el.querySelectorAll('[data-dact]').forEach((b) => b.addEventListener('click', () => {
      const act = b.dataset.dact;
      if (act === 'edit') { d.close(); openQuestionForm(q); return; }
      if (act === 'delete') {
        d.close();
        U.confirmDialog({ title: '删除题目？', message: '删除后题目将从列表移除（逻辑删除）。', confirmText: '删除题目' }).then((ok) => {
          if (!ok) return;
          S.questions = S.questions.filter((x) => x.id !== q.id);
          toast('题目已删除', 'success');
          A.render();
        });
        return;
      }
      d.close();
      U.confirmDialog({
        title: `确认${act}？`, message: `题目「${esc(q.stem.slice(0, 30))}…」将执行「${act}」。`,
        confirmText: act, tone: act === '不通过' || act === '下架' ? 'danger' : 'warning'
      }).then((ok) => {
        if (!ok) return;
        if (act === '通过') q.status = '已上架';
        else if (act === '不通过') q.status = '已驳回';
        else if (act === '下架') q.status = '已下架';
        else if (act === '上架') q.status = '待审核';
        else q.status = '待审核';
        toast(`题目已${act}`, 'success');
        A.render();
      });
    }));
  }

  /* ---------- 题目新增 / 编辑 ---------- */
  function openQuestionForm(q) {
    const isEdit = !!q;
    let type = q ? q.typeKey : 'single';
    let options = q && q.typeKey !== 'short' ? q.options.slice() : ['', '', '', ''];
    let correct = q ? q.answer.slice() : [];
    let judgeCorrect = q && q.typeKey === 'judge' ? q.answer[0] === 0 : true;

    const answerZone = (el) => {
      if (type === 'short') {
        return `<div class="field"><label>参考答案</label><textarea class="textarea" id="qRef" placeholder="选填，可留空">${q && q.typeKey === 'short' ? esc(q.answerText) : ''}</textarea></div>`;
      }
      if (type === 'judge') {
        return `<div class="field"><label>正确答案 <span class="req">*</span></label>
          <div class="row gap-16" style="height:38px">
            ${[0, 1].map((v) => `<label class="check-line" data-judge="${v}"><span class="radio ${judgeCorrect === (v === 0) ? 'checked' : ''}"></span>${v === 0 ? '正确' : '错误'}</label>`).join('')}
          </div></div>`;
      }
      return `<div class="field"><label>选项管理 <span class="req">*</span></label>
        <div class="opt-editor" id="optEditor">
          ${options.map((o, i) => `<div class="opt-row">
            <span class="opt-letter">${'ABCDEF'[i]}</span>
            <input class="input" data-opt-in="${i}" value="${esc(o)}" placeholder="选项 ${'ABCDEF'[i]} 内容">
            <button type="button" class="opt-correct ${correct.includes(i) ? 'on' : ''}" data-opt-correct="${i}" title="设为正确答案">${icon('check', 12)}</button>
            <button type="button" class="opt-del" data-opt-del="${i}" title="删除选项">${icon('trash', 14)}</button>
          </div>`).join('')}
        </div>
        ${options.length < 6 ? `<button type="button" class="opt-add" id="optAdd">${icon('plus', 12)} 添加选项</button>` : ''}
        <div class="hint">选项 2-6 个；${type === 'single' ? '单选题仅可设置 1 个正确答案' : '多选题可设置多个正确答案'}</div>
      </div>`;
    };

    U.openModal({
      title: isEdit ? '编辑题目' : '新增题目', size: 'modal-lg',
      desc: isEdit ? `题目 ID：${q.id}` : '新增题目保存后进入「待审核」状态',
      body: `<form id="qForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>所属阶段 <span class="req">*</span></label><select class="select" id="qStageSel">${stageOptions(q ? q.stageId : '')}</select></div>
          <div class="field"><label>难度 <span class="req">*</span></label><select class="select" id="qDiffSel">${['简单', '中等', '困难'].map((d) => `<option ${q && q.difficulty === d ? 'selected' : ''}>${d}</option>`).join('')}</select></div>
        </div>
        <div class="field"><label>题目类型 <span class="req">*</span></label>
          <div class="q-type-seg" id="qTypeSeg">
            ${[['single', '单选', 'target'], ['multiple', '多选', 'list'], ['judge', '判断', 'check'], ['short', '简答', 'message']].map(([k, l, ic]) => `<button type="button" data-qtype="${k}" class="${type === k ? 'active' : ''}">${icon(ic, 13)} ${l}</button>`).join('')}
          </div>
        </div>
        <div class="field"><label>题目内容 <span class="req">*</span></label><textarea class="textarea" id="qStem" placeholder="请输入题干" style="min-height:88px">${q ? esc(q.stem) : ''}</textarea></div>
        <div id="qAnswerZone">${answerZone()}</div>
        <div class="field"><label>答案解析</label><textarea class="textarea" id="qExpl" placeholder="说明为什么选这个答案，或补充知识点" style="min-height:72px">${q ? esc(q.explanation) : ''}</textarea></div>
        <div class="form-grid">
          <div class="field"><label>标签</label><input class="input" id="qTags" placeholder="多个标签用逗号分隔，如：RAG, 检索" value="${q ? esc(q.tags.join(', ')) : ''}"></div>
          <div class="field"><label>状态</label><input class="input" value="${isEdit ? q.status : '待审核（保存后自动进入）'}" readonly style="background:#fafbfd;color:var(--text-3)"></div>
        </div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveQ">${isEdit ? '保存修改' : '保存并提交审核'}</button>`,
      onMount(el, close) {
        const zone = el.querySelector('#qAnswerZone');
        const drawZone = () => {
          zone.innerHTML = answerZone();
          bindZone();
        };
        function bindZone() {
          el.querySelectorAll('[data-opt-in]').forEach((inp) => inp.addEventListener('input', () => { options[+inp.dataset.optIn] = inp.value; }));
          el.querySelectorAll('[data-opt-correct]').forEach((b) => b.addEventListener('click', () => {
            const i = +b.dataset.optCorrect;
            if (type === 'single') correct = [i];
            else {
              const k = correct.indexOf(i);
              if (k >= 0) correct.splice(k, 1); else correct.push(i);
            }
            drawZone();
          }));
          el.querySelectorAll('[data-opt-del]').forEach((b) => b.addEventListener('click', () => {
            const i = +b.dataset.optDel;
            if (options.length <= 2) { toast('至少保留 2 个选项', 'warning'); return; }
            options.splice(i, 1);
            correct = correct.filter((x) => x !== i).map((x) => x > i ? x - 1 : x);
            drawZone();
          }));
          el.querySelector('#optAdd')?.addEventListener('click', () => {
            if (options.length >= 6) return;
            options.push('');
            drawZone();
          });
          el.querySelectorAll('[data-judge]').forEach((lab) => lab.addEventListener('click', () => {
            judgeCorrect = +lab.dataset.judge === 0;
            el.querySelectorAll('[data-judge] .radio').forEach((r, i) => r.classList.toggle('checked', (i === 0) === judgeCorrect));
          }));
        }
        bindZone();
        el.querySelectorAll('[data-qtype]').forEach((b) => b.addEventListener('click', () => {
          type = b.dataset.qtype;
          if ((type === 'single' || type === 'multiple') && (!options.length || options.every((o) => !o))) options = ['', '', '', ''];
          if (type === 'single' && correct.length > 1) correct = correct.slice(0, 1);
          el.querySelectorAll('[data-qtype]').forEach((x) => x.classList.toggle('active', x === b));
          drawZone();
        }));

        el.querySelector('#saveQ').addEventListener('click', () => {
          const stem = el.querySelector('#qStem').value.trim();
          const stageId = el.querySelector('#qStageSel').value;
          if (!stem) return markErr(el.querySelector('#qStem'), '请输入题目内容');
          if (!stageId) return markErr(el.querySelector('#qStageSel'), '请选择所属阶段');
          const stage = DB.stageById(stageId);
          let answer = [], answerText = '', finalOptions = [], typeText = typeLabel(type);
          if (type === 'short') {
            answerText = el.querySelector('#qRef').value.trim();
          } else if (type === 'judge') {
            finalOptions = ['正确', '错误'];
            answer = [judgeCorrect ? 0 : 1];
          } else {
            const clean = options.map((o) => o.trim());
            if (clean.length < 2 || clean.length > 6) return toast('选项数量需为 2-6 个', 'warning');
            if (clean.some((o) => !o)) { toast('请填写完整的选项内容', 'warning'); return; }
            if (!correct.length) { toast('请至少设置 1 个正确答案', 'warning'); return; }
            if (type === 'single' && correct.length !== 1) { toast('单选题只能设置 1 个正确答案', 'warning'); return; }
            finalOptions = clean;
            answer = correct.slice().sort((a, b) => a - b);
          }
          const data = {
            stem, stageId, stageName: stage ? stage.name : '', subjectId: stage ? stage.subject.id : '',
            subjectName: stage ? stage.subject.name : '', type: typeText, typeKey: type,
            difficulty: el.querySelector('#qDiffSel').value,
            options: finalOptions, answer, answerText,
            explanation: el.querySelector('#qExpl').value.trim(),
            tags: el.querySelector('#qTags').value.split(/[,，]/).map((x) => x.trim()).filter(Boolean)
          };
          if (isEdit) {
            Object.assign(q, data);
            toast('题目已更新', 'success');
          } else {
            S.questions.unshift({
              id: 'Q' + Date.now(), ...data, status: '待审核', createdAt: '2026-12-09 10:30',
              attempts: 0, correctRate: 0
            });
            toast('题目已保存，进入待审核队列', 'success');
          }
          close();
          drawQuestions();
        });
      }
    });
  }

  function openQuestionImport() {
    let fileName = '';
    let step = 1;
    const modal = U.openModal({
      title: '导入题库', size: 'modal-lg', desc: '支持 .xlsx / .xls，单次最多 500 道题目',
      body: `<div id="qImportBody"></div>`,
      onMount(el, close) {
        const host = el.querySelector('#qImportBody');
        function draw() {
          if (step === 1) {
            host.innerHTML = `
              <div class="template-row"><span>${icon('file', 13)} 模板含四种题型各 1 行示例</span><button id="qDlTpl">${icon('download', 13)} 下载导入模板</button></div>
              <div class="dropzone" id="qDz"><div class="dz-ic">${icon('upload', 21)}</div><b>点击选择或拖拽 Excel 文件</b><p>单张工作表 · 可混排单选 / 多选 / 判断 / 简答 · ≤ 500 道</p><input type="file" id="qFile" accept=".xlsx,.xls" hidden>
              ${fileName ? `<div class="dz-file">${icon('checkCircle', 17)}<div><b>${esc(fileName)}</b><span>已选择 · 等待解析</span></div></div>` : ''}</div>
              <div class="import-note">表头按名称识别、列顺序可变：学科、阶段、题干、题型、难度、选项A~F、正确答案、解析、标签。<br>阶段按「学科 + 阶段」两级定位，查不到即整份拒绝；任一无效行将拒绝整份文件，不写入任何数据。</div>
              <div class="row" style="justify-content:flex-end;gap:8px;margin-top:16px">
                <button class="btn btn-ghost" data-cancel>取消</button>
                <button class="btn btn-soft" id="qSample">使用示例文件</button>
                <button class="btn btn-primary" id="qParse" ${fileName ? '' : 'disabled'}>解析并预览</button>
              </div>`;
            const dz = host.querySelector('#qDz');
            const input = host.querySelector('#qFile');
            dz.addEventListener('click', (e) => { if (e.target.closest('input')) return; input.click(); });
            input.addEventListener('change', () => { if (input.files[0]) { fileName = input.files[0].name; draw(); } });
            ['dragover', 'dragenter'].forEach((ev) => dz.addEventListener(ev, (e) => { e.preventDefault(); dz.classList.add('drag'); }));
            ['dragleave', 'drop'].forEach((ev) => dz.addEventListener(ev, (e) => { e.preventDefault(); dz.classList.remove('drag'); }));
            dz.addEventListener('drop', (e) => { const f = e.dataTransfer.files[0]; if (f) { fileName = f.name; draw(); } });
            host.querySelector('#qDlTpl').addEventListener('click', () => {
              A.exportCsv('云枢智学-题库导入模板.csv',
                ['学科', '阶段', '题干', '题型', '难度', '选项A', '选项B', '选项C', '选项D', '选项E', '选项F', '正确答案', '解析', '标签'],
                [
                  ['AI应用与智能体开发', '智能体基础', '以下哪些属于 ReAct 范式要素？', '多选', '简单', '推理', '行动', '观察', '微调', '', '', 'A,B,C', 'ReAct 三要素', 'ReAct,范式'],
                  ['AI大模型开发', '大模型基础', 'Transformer 中自注意力机制的核心作用是？', '单选', '简单', '建立任意位置依赖', '降低词表大小', '替代激活函数', '压缩参数', '', '', 'A', '自注意力用于建模长距离依赖', 'Transformer'],
                  ['AI运维', 'AIOps 实践', '告警风暴时应优先增加告警条数。', '判断', '中等', '', '', '', '', '', '', '错误', '应先做告警收敛与降噪', '告警治理'],
                  ['AI测试', '测试基础', '请简述等价类划分的适用场景。', '简答', '中等', '', '', '', '', '', '', '根据输入或输出划分有效与无效等价类，并为每类设计代表性用例。', '黑盒测试方法', '用例设计']
                ]);
              toast('导入模板已下载（含四种题型示例）', 'success');
            });
            host.querySelector('#qSample').addEventListener('click', () => { fileName = '题库导入_示例.xlsx'; draw(); });
            host.querySelector('[data-cancel]').addEventListener('click', close);
            host.querySelector('#qParse').addEventListener('click', () => { step = 2; draw(); });
          } else {
            host.innerHTML = `
              <div class="row gap-10"><span style="color:var(--success)">${icon('checkCircle', 18)}</span><b style="font-size:13px">${esc(fileName)}</b><span class="badge badge-success">校验通过</span></div>
              <div class="import-stats">
                <div class="import-stat"><b style="color:var(--success)">4</b><span>有效题目</span></div>
                <div class="import-stat"><b>4</b><span>题型</span></div>
                <div class="import-stat"><b>3</b><span>涉及学科</span></div>
                <div class="import-stat"><b>0</b><span>无效行</span></div>
              </div>
              <div class="import-preview">
                <table class="table"><thead><tr><th>行号</th><th>学科 / 阶段</th><th>题干</th><th>题型</th><th>难度</th><th>结果</th></tr></thead><tbody>
                  <tr><td>2</td><td>AI应用与智能体开发 / 智能体基础</td><td>以下哪些属于 ReAct 范式要素？</td><td>多选</td><td>简单</td><td><span class="badge badge-success">有效</span></td></tr>
                  <tr><td>3</td><td>AI大模型开发 / 大模型基础</td><td>LoRA 微调的原理是什么？</td><td>简答</td><td>中等</td><td><span class="badge badge-success">有效</span></td></tr>
                  <tr><td>4</td><td>AI测试 / 测试基础</td><td>等价类划分属于哪类方法？</td><td>单选</td><td>简单</td><td><span class="badge badge-success">有效</span></td></tr>
                  <tr><td>5</td><td>AI运维 / AIOps 实践</td><td>告警风暴时应优先增加告警条数。</td><td>判断</td><td>中等</td><td><span class="badge badge-success">有效</span></td></tr>
                </tbody></table>
              </div>
              <div class="import-note">导入后全部题目进入「待审核」状态；确认导入为一次性写入，不可撤销。</div>
              <div class="row" style="justify-content:flex-end;gap:8px;margin-top:16px">
                <button class="btn btn-ghost" id="qReupload">重新上传</button>
                <button class="btn btn-primary" id="qConfirm">${icon('check', 14)} 确认导入 4 道题目</button>
              </div>`;
            host.querySelector('#qReupload').addEventListener('click', () => { step = 1; fileName = ''; draw(); });
            host.querySelector('#qConfirm').addEventListener('click', () => {
              const demo = [
                { stem: '以下哪些属于 ReAct 范式要素？', type: '多选', typeKey: 'multiple', options: ['推理', '行动', '观察', '微调'], answer: [0, 1, 2], stage: 'ai-agent-st1', difficulty: '简单', tags: ['ReAct'] },
                { stem: 'LoRA 微调的原理是什么？', type: '简答', typeKey: 'short', options: [], answer: [], answerText: '冻结原始权重，注入低秩矩阵进行训练。', stage: 'llm-st1', difficulty: '中等', tags: ['LoRA'] },
                { stem: '等价类划分属于哪类测试方法？', type: '单选', typeKey: 'single', options: ['黑盒测试', '白盒测试', '性能测试', '安全测试'], answer: [0], stage: 'testing-st1', difficulty: '简单', tags: ['黑盒'] },
                { stem: '告警风暴时应优先增加告警条数。', type: '判断', typeKey: 'judge', options: ['正确', '错误'], answer: [1], stage: 'ops-st2', difficulty: '中等', tags: ['告警'] }
              ];
              demo.forEach((d, i) => {
                const st = DB.stageById(d.stage) || { name: '导入阶段', subject: { id: '', name: '' } };
                S.questions.unshift({
                  id: 'Qimp' + Date.now() + i, subjectId: st.subject.id, subjectName: st.subject.name,
                  stageId: d.stage, stageName: st.name, type: d.type, typeKey: d.typeKey,
                  difficulty: d.difficulty, stem: d.stem, options: d.options, answer: d.answer,
                  answerText: d.answerText || '', explanation: '由批量导入写入的题目解析。', tags: d.tags,
                  status: '待审核', createdAt: '2026-12-09 10:35', attempts: 0, correctRate: 0
                });
              });
              close();
              toast('导入成功：4 道题目已进入待审核', 'success');
              drawQuestions();
            });
          }
        }
        draw();
      }
    });
  }

  /* ================= 面试题库管理（以 04 D4-16~D4-22 为准） ================= */
  // 口径：归属维度为「学科」；主题为自由文本输入；列表主题按 LIKE 模糊匹配；
  // 编辑放开为全字段；「词表外」标注与主题维护/检索测试本轮不落地（D4-21）。
  if (!S.iqFilter) S.iqFilter = { kw: '', subject: '全部学科', topic: '', diff: '全部难度', unclassified: false };
  S.iqPage = S.iqPage || 1;
  S.iqPageSize = S.iqPageSize || 10;

  A.page('interview-questions', function () {
    document.title = '面试题库管理 · 云枢智学管理后台';
    drawInterviewQuestions();
  });

  function isUnclassified(q) { return !q.theme || q.theme === '未分类'; }

  function subjectOptions(selected, placeholder) {
    return (placeholder ? `<option value="">${esc(placeholder)}</option>` : '') +
      DB.directions.map((d) => `<option ${selected === d ? 'selected' : ''}>${esc(d)}</option>`).join('');
  }

  function drawInterviewQuestions() {
    const all = DB.interviewQuestionsAdmin;
    const f = S.iqFilter;

    const content = `
      <div class="a-filters">
        <div class="search">${icon('search', 15)}<input class="input" id="iqKw" placeholder="搜索题干…" value="${esc(f.kw)}"></div>
        <select class="select" id="iqSubject">
          <option>全部学科</option>
          ${DB.directions.map((d) => `<option ${f.subject === d ? 'selected' : ''}>${esc(d)}</option>`).join('')}
        </select>
        <input class="input" id="iqTopic" placeholder="主题（模糊匹配）" maxlength="50"
          style="max-width:180px" value="${esc(f.topic)}" ${f.unclassified ? 'disabled' : ''}>
        <select class="select" id="iqDiff">${['全部难度', '简单', '中等', '困难'].map((d) => `<option ${f.diff === d ? 'selected' : ''}>${d}</option>`).join('')}</select>
        <label class="check-line" style="margin-left:2px"><span class="checkbox ${f.unclassified ? 'checked' : ''}" id="iqUnclassified">${icon('check', 11)}</span>只看未分类</label>
        <button class="btn btn-soft btn-sm" id="iqSearch">${icon('search', 13)} 查询</button>
        <button class="btn btn-ghost btn-sm" id="iqReset">重置</button>
      </div>

      <div class="a-table-card">
        <div class="a-table-head">
          <div class="t">${icon('message', 15)} 面试题目总览 <span id="iqCount"></span></div>
          <span class="text-3 tiny">题干与参考答案全字段可编辑，来源信息保持不变</span>
        </div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th>题目</th><th style="width:200px">来源</th><th style="width:80px">难度</th><th style="width:120px">主题</th><th style="width:150px">操作</th></tr></thead>
            <tbody id="iqRows"></tbody>
          </table>
        </div>
        <div class="a-table-foot">
          <span class="total" id="iqFoot"></span>
          <div class="row gap-12">
            <span class="page-size">每页
              <select class="select" id="iqPageSize">${[10, 20, 50].map((n) => `<option ${S.iqPageSize === n ? 'selected' : ''}>${n}</option>`).join('')}</select> 条
            </span>
            <div id="iqPagerHost"></div>
          </div>
        </div>
      </div>`;

    A.layout({
      title: '面试题库管理', subtitle: '跨学科的面试题总览，支持按学科、主题、难度筛选。', active: 'interview-questions', content,
      actions: `<button class="btn btn-ghost" id="iqImport">${icon('upload', 15)} 手动导入</button><button class="btn btn-primary" id="iqAdd">${icon('plus', 15)} 录入题目</button>`
    });

    function applyFilter() {
      return all.filter((q) => {
        if (f.kw && !q.stem.includes(f.kw)) return false;
        if (f.subject !== '全部学科' && q.direction !== f.subject) return false;
        if (f.unclassified) { if (!isUnclassified(q)) return false; }
        else if (f.topic && !(q.theme || '').includes(f.topic)) return false;
        if (f.diff !== '全部难度' && q.difficulty !== f.diff) return false;
        return true;
      });
    }

    function renderTable() {
      const list = applyFilter();
      const pages = Math.max(1, Math.ceil(list.length / S.iqPageSize));
      if (S.iqPage > pages) S.iqPage = 1;
      const cur = list.slice((S.iqPage - 1) * S.iqPageSize, S.iqPage * S.iqPageSize);
      const host = document.getElementById('iqRows');
      if (!host) return;
      document.getElementById('iqCount').textContent = `筛选出 ${list.length} 道`;
      document.getElementById('iqFoot').textContent = `共 ${list.length} 道题目 · 第 ${S.iqPage} / ${pages} 页`;
      if (!list.length) {
        host.innerHTML = `<tr class="empty-row"><td colspan="5">${U.emptyState(f.unclassified ? '没有未分类的题目 —— 题库里的题都标好主题了' : '没有符合条件的题目', '试试调整筛选条件')}</td></tr>`;
        document.getElementById('iqPagerHost').innerHTML = '';
        return;
      }
      host.innerHTML = cur.map((q) => `<tr>
          <td>
            <div style="font-size:12.5px;color:var(--text);line-height:1.6;max-width:680px">
              <span class="source-tag ${q.source === '手动导入' ? 'import' : ''}">${q.source === '手动导入' ? '导入' : '手工'}</span>${esc(q.stem)}
            </div>
            <div class="cell-sub">${esc(q.direction)} · ${esc(q.tags.join(' / '))}</div>
          </td>
          <td class="source-cell"><span class="fname" title="${esc(q.sourceFile)}">${esc(q.sourceFile)}</span></td>
          <td>${U.levelBadge(q.difficulty)}</td>
          <td>${isUnclassified(q)
            ? `<span class="theme-tag none">未分类</span>`
            : `<span class="theme-tag">${esc(q.theme)}</span>`}</td>
          <td><div class="row-actions">
            <button class="btn" data-iq-view="${q.id}">${icon('eye', 13)} 详情</button>
            <button class="btn" data-iq-edit="${q.id}">${icon('edit', 13)} 编辑</button>
            <button class="btn danger" data-iq-del="${q.id}">${icon('trash', 13)} 删除</button>
          </div></td>
        </tr>`).join('');

      host.querySelectorAll('[data-iq-view]').forEach((b) => b.addEventListener('click', () => viewInterviewQ(b.dataset.iqView)));
      host.querySelectorAll('[data-iq-edit]').forEach((b) => b.addEventListener('click', () => editInterviewQ(b.dataset.iqEdit)));
      host.querySelectorAll('[data-iq-del]').forEach((b) => b.addEventListener('click', () => deleteInterviewQ(b.dataset.iqDel)));

      document.getElementById('iqPagerHost').innerHTML = '';
      U.mountPager(document.getElementById('iqPagerHost'), list.length, S.iqPage, S.iqPageSize, (p) => { S.iqPage = p; renderTable(); });
    }

    const kw = document.getElementById('iqKw');
    kw.addEventListener('input', U.debounce(() => { f.kw = kw.value.trim(); S.iqPage = 1; renderTable(); }, 260));
    kw.addEventListener('keydown', (e) => { if (e.key === 'Enter') { f.kw = kw.value.trim(); S.iqPage = 1; renderTable(); } });
    document.getElementById('iqSubject').addEventListener('change', (e) => { f.subject = e.target.value; S.iqPage = 1; renderTable(); });
    const topic = document.getElementById('iqTopic');
    topic.addEventListener('input', U.debounce(() => { f.topic = topic.value.trim(); S.iqPage = 1; renderTable(); }, 260));
    topic.addEventListener('keydown', (e) => { if (e.key === 'Enter') { f.topic = topic.value.trim(); S.iqPage = 1; renderTable(); } });
    document.getElementById('iqDiff').addEventListener('change', (e) => { f.diff = e.target.value; S.iqPage = 1; renderTable(); });
    document.getElementById('iqUnclassified').addEventListener('click', (e) => {
      f.unclassified = !f.unclassified;
      e.currentTarget.classList.toggle('checked', f.unclassified);
      // 与主题筛选互斥（A-I01：同传 topic 与 unclassified 以参数错误处理，页面层直接禁用）
      if (f.unclassified) { f.topic = ''; topic.value = ''; }
      topic.disabled = f.unclassified;
      S.iqPage = 1; renderTable();
    });
    document.getElementById('iqSearch').addEventListener('click', () => { f.kw = kw.value.trim(); f.topic = topic.value.trim(); S.iqPage = 1; renderTable(); toast('查询完成', 'info', 1400); });
    document.getElementById('iqReset').addEventListener('click', () => {
      S.iqFilter = { kw: '', subject: '全部学科', topic: '', diff: '全部难度', unclassified: false };
      S.iqPage = 1; drawInterviewQuestions();
    });
    document.getElementById('iqPageSize').addEventListener('change', (e) => { S.iqPageSize = +e.target.value; S.iqPage = 1; renderTable(); });
    document.getElementById('iqAdd').addEventListener('click', addInterviewQ);
    document.getElementById('iqImport').addEventListener('click', importInterviewQ);

    renderTable();
  }

  function viewInterviewQ(id) {
    const q = DB.interviewQuestionsAdmin.find((x) => x.id === id);
    if (!q) return;
    U.openDrawer({
      title: '面试题详情', desc: `${q.direction} · ${q.difficulty}`,
      body: `
        <div class="row gap-8" style="margin-bottom:12px">${U.levelBadge(q.difficulty)}
          ${isUnclassified(q) ? `<span class="theme-tag none">未分类</span>` : `<span class="theme-tag">${esc(q.theme)}</span>`}
        </div>
        <div class="q-detail-stem">${esc(q.stem)}</div>
        <div class="detail-section-title">${icon('book', 14)} 参考答案</div>
        <div class="ref-answer">${esc(q.ref || '—')}</div>
        <div class="detail-section-title">${icon('file', 14)} 来源信息</div>
        <div class="detail-meta"><span class="k">来源方式</span><span class="v">${esc(q.source)}</span></div>
        <div class="detail-meta"><span class="k">来源文件</span><span class="v">${esc(q.sourceFile)}</span></div>
        <div class="detail-meta"><span class="k">所属学科</span><span class="v">${esc(q.direction)}</span></div>
        <div class="detail-meta"><span class="k">标签</span><span class="v">${q.tags.join('、') || '—'}</span></div>
        <div class="detail-meta"><span class="k">录入时间</span><span class="v">${esc(q.createdAt)}</span></div>`,
      footer: `<button class="btn btn-ghost" data-close>关闭</button><button class="btn btn-primary" id="iqDrawerEdit">${icon('edit', 14)} 编辑</button>`,
      onMount(el, close) {
        el.querySelector('#iqDrawerEdit').addEventListener('click', () => { close(); editInterviewQ(id); });
      }
    });
  }

  function editInterviewQ(id) {
    const q = DB.interviewQuestionsAdmin.find((x) => x.id === id);
    if (!q) return;
    U.openModal({
      title: '编辑面试题目', desc: '全字段编辑；保存后题目来源信息保持不变',
      body: `<form id="iqEditForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>所属学科 <span class="req">*</span></label><select class="select" id="iqEditSubject">${subjectOptions(q.direction, '请选择学科')}</select></div>
          <div class="field"><label>难度</label><select class="select" id="iqEditDiff">${['简单', '中等', '困难'].map((d) => `<option ${q.difficulty === d ? 'selected' : ''}>${d}</option>`).join('')}</select></div>
        </div>
        <div class="field"><label>题干 <span class="req">*</span></label><textarea class="textarea" id="iqEditStem" style="min-height:84px">${esc(q.stem)}</textarea></div>
        <div class="field"><label>参考答案</label><textarea class="textarea" id="iqEditRef" placeholder="选填，可留空" style="min-height:70px">${esc(q.ref || '')}</textarea></div>
        <div class="form-grid">
          <div class="field"><label>主题</label><input class="input" id="iqEditTopic" maxlength="50" placeholder="选填，留空为未分类" value="${esc(isUnclassified(q) ? '' : q.theme)}"></div>
          <div class="field"><label>标签</label><input class="input" id="iqEditTags" placeholder="逗号分隔" value="${esc(q.tags.join(', '))}"></div>
        </div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="iqEditSave">保存</button>`,
      onMount(el, close) {
        el.querySelector('#iqEditSave').addEventListener('click', () => {
          const subject = el.querySelector('#iqEditSubject').value;
          const stem = el.querySelector('#iqEditStem').value.trim();
          if (!subject) return markErr(el.querySelector('#iqEditSubject'), '请选择所属学科');
          if (!stem) return markErr(el.querySelector('#iqEditStem'), '请输入题干');
          q.direction = subject;
          q.stem = stem;
          q.ref = el.querySelector('#iqEditRef').value.trim();
          q.theme = el.querySelector('#iqEditTopic').value.trim();
          q.difficulty = el.querySelector('#iqEditDiff').value;
          q.tags = el.querySelector('#iqEditTags').value.split(/[,，]/).map((x) => x.trim()).filter(Boolean);
          toast('题目已更新', 'success');
          close();
          A.render();
        });
      }
    });
  }

  function deleteInterviewQ(id) {
    const q = DB.interviewQuestionsAdmin.find((x) => x.id === id);
    if (!q) return;
    const manual = q.source === '手工录入';
    U.confirmDialog({
      title: '删除题目？',
      message: manual
        ? '该题目为手工录入，没有源文档，删除后不可恢复（逻辑删除）。确定删除吗？'
        : `该题目来自导入文件「${esc(q.sourceFile)}」，删除后将从题库移除，可通过重新导入恢复。`,
      confirmText: '删除题目'
    }).then((ok) => {
      if (!ok) return;
      const i = DB.interviewQuestionsAdmin.findIndex((x) => x.id === id);
      if (i >= 0) DB.interviewQuestionsAdmin.splice(i, 1);
      toast('题目已删除（逻辑删除）', 'success');
      A.render();
    });
  }

  function addInterviewQ() {
    U.openModal({
      title: '录入面试题目', desc: '按学科归属录入；主题为自由文本，留空即未分类',
      body: `<form id="iqForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>所属学科 <span class="req">*</span></label><select class="select" id="iqSubjectSel">${subjectOptions('', '请选择学科')}</select></div>
          <div class="field"><label>难度</label><select class="select" id="iqDiffSel">${['简单', '中等', '困难'].map((d) => `<option ${d === '中等' ? 'selected' : ''}>${d}</option>`).join('')}</select></div>
        </div>
        <div class="field"><label>题干 <span class="req">*</span></label><textarea class="textarea" id="iqStem" placeholder="请输入面试题目" style="min-height:84px"></textarea></div>
        <div class="field"><label>参考答案</label><textarea class="textarea" id="iqRef" placeholder="选填，可留空" style="min-height:70px"></textarea></div>
        <div class="form-grid">
          <div class="field"><label>主题</label><input class="input" id="iqThemeInput" maxlength="50" placeholder="选填，留空为未分类"></div>
          <div class="field"><label>标签</label><input class="input" id="iqTags" placeholder="逗号分隔，如：agent, 架构"></div>
        </div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="iqSave">保存题目</button>`,
      onMount(el, close) {
        el.querySelector('#iqSave').addEventListener('click', () => {
          const stem = el.querySelector('#iqStem').value.trim();
          const subject = el.querySelector('#iqSubjectSel').value;
          if (!subject) return markErr(el.querySelector('#iqSubjectSel'), '请选择所属学科');
          if (!stem) return markErr(el.querySelector('#iqStem'), '请输入题干');
          DB.interviewQuestionsAdmin.unshift({
            id: 'iq' + Date.now(), direction: subject, stem,
            ref: el.querySelector('#iqRef').value.trim(),
            theme: el.querySelector('#iqThemeInput').value.trim(),
            difficulty: el.querySelector('#iqDiffSel').value,
            tags: el.querySelector('#iqTags').value.split(/[,，]/).map((x) => x.trim()).filter(Boolean),
            source: '手工录入', sourceFile: '手工录入', createdAt: '2026-12-10'
          });
          toast('题目已录入', 'success');
          close();
          A.render();
        });
      }
    });
  }

  function importInterviewQ() {
    let fileName = '';
    let step = 1;
    U.openModal({
      title: '手动导入面试题', size: 'modal-lg', desc: '单个 Excel 文件 · ≤ 5MB · ≤ 500 行 · 仅读第一张工作表',
      body: `<div id="iqImportBody"></div>`,
      onMount(el, close) {
        const host = el.querySelector('#iqImportBody');
        function draw() {
          if (step === 1) {
            host.innerHTML = `
              <div class="template-row"><span>${icon('file', 13)} 表头按名称识别，共 6 列：所属学科、题干、难度、主题、标签、参考答案</span><button id="iqDlTpl">${icon('download', 13)} 下载导入模板</button></div>
              <div class="dropzone" id="iqDz"><div class="dz-ic">${icon('upload', 21)}</div><b>点击选择或拖拽 Excel 文件</b><p>一个文件可包含多个学科，以文件中的「所属学科」列为准</p><input type="file" id="iqFile" accept=".xlsx,.xls" hidden>
              ${fileName ? `<div class="dz-file">${icon('checkCircle', 17)}<div><b>${esc(fileName)}</b><span>已选择 · 等待校验</span></div></div>` : ''}</div>
              <div class="import-note">所属学科、题干为必填列；任一行无效（含学科不存在）即整份拒绝并报出行号与原因。难度留空按「中等」入库，主题与标签原样保存（不与词表比对）。</div>
              <div class="row" style="justify-content:flex-end;gap:8px;margin-top:16px">
                <button class="btn btn-ghost" data-cancel>取消</button>
                <button class="btn btn-soft" id="iqSample">使用示例文件</button>
                <button class="btn btn-primary" id="iqParse" ${fileName ? '' : 'disabled'}>校验并预览</button>
              </div>`;
            const dz = host.querySelector('#iqDz');
            const input = host.querySelector('#iqFile');
            dz.addEventListener('click', (e) => { if (e.target.closest('input')) return; input.click(); });
            input.addEventListener('change', () => { if (input.files[0]) { fileName = input.files[0].name; draw(); } });
            ['dragover', 'dragenter'].forEach((ev) => dz.addEventListener(ev, (e) => { e.preventDefault(); dz.classList.add('drag'); }));
            ['dragleave', 'drop'].forEach((ev) => dz.addEventListener(ev, (e) => { e.preventDefault(); dz.classList.remove('drag'); }));
            dz.addEventListener('drop', (e) => { const f = e.dataTransfer.files[0]; if (f) { fileName = f.name; draw(); } });
            host.querySelector('#iqDlTpl').addEventListener('click', () => {
              A.exportCsv('云枢智学-面试题导入模板.csv', ['所属学科', '题干', '难度', '主题', '标签', '参考答案'],
                [['AI应用与智能体开发', '如何设计多工具调用的智能体？', '中等', '方案设计', 'agent,工具调用', '']]);
              toast('导入模板已下载', 'success');
            });
            host.querySelector('#iqSample').addEventListener('click', () => { fileName = '面试题补充_1208.xlsx'; draw(); });
            host.querySelector('[data-cancel]').addEventListener('click', close);
            host.querySelector('#iqParse').addEventListener('click', () => { step = 2; draw(); });
          } else {
            host.innerHTML = `
              <div class="row gap-10"><span style="color:var(--success)">${icon('checkCircle', 18)}</span><b style="font-size:13px">${esc(fileName)}</b><span class="badge badge-success">校验通过</span></div>
              <div class="import-stats">
                <div class="import-stat"><b style="color:var(--success)">12</b><span>有效数据行</span></div>
                <div class="import-stat"><b>3</b><span>涉及学科</span></div>
                <div class="import-stat"><b>0</b><span>难度留空</span></div>
                <div class="import-stat"><b>0</b><span>无效行</span></div>
              </div>
              <div class="import-note">涉及学科：AI应用与智能体开发、AI大模型开发、AI测试。难度留空的行按「中等」入库；主题按文件原值保存，侧边栏可按主题模糊搜索。</div>
              <div class="import-preview">
                <table class="table"><thead><tr><th>行号</th><th>所属学科</th><th>题干</th><th>难度</th><th>主题</th><th>结果</th></tr></thead><tbody>
                  <tr><td>2</td><td>AI应用与智能体开发</td><td>如何评估一个 Agent 的效果？</td><td>中等</td><td>方案设计</td><td><span class="badge badge-success">有效</span></td></tr>
                  <tr><td>3</td><td>AI大模型开发</td><td>长上下文场景如何优化？</td><td>困难</td><td>智能体运营</td><td><span class="badge badge-success">有效</span></td></tr>
                  <tr><td>4</td><td>AI测试</td><td>如何设计大模型评测方案？</td><td>中等</td><td>项目实践</td><td><span class="badge badge-success">有效</span></td></tr>
                </tbody></table>
              </div>
              <div class="row" style="justify-content:flex-end;gap:8px;margin-top:16px">
                <button class="btn btn-ghost" id="iqReupload">重新上传</button>
                <button class="btn btn-primary" id="iqConfirm">${icon('check', 14)} 确认导入 12 道题</button>
              </div>`;
            host.querySelector('#iqReupload').addEventListener('click', () => { step = 1; fileName = ''; draw(); });
            host.querySelector('#iqConfirm').addEventListener('click', () => {
              const samples = [
                ['AI应用与智能体开发', '如何评估一个 Agent 的效果？', '中等', '方案设计'],
                ['AI大模型开发', '长上下文场景如何优化？', '困难', '智能体运营'],
                ['AI测试', '如何设计大模型评测方案？', '中等', '项目实践']
              ];
              for (let i = 0; i < 12; i++) {
                const [direction, stem, difficulty, theme] = samples[i % samples.length];
                DB.interviewQuestionsAdmin.unshift({
                  id: 'iqimp' + Date.now() + i, direction, stem: stem.replace('？', i >= 3 ? `（变体 ${i + 1}）？` : '？'),
                  ref: '参考回答：结合项目实践，说明背景、方案与结果。',
                  theme, difficulty, tags: ['导入'], source: '手动导入',
                  sourceFile: fileName + ' · 第 ' + (i + 2) + ' 行', createdAt: '2026-12-10'
                });
              }
              close();
              toast('导入完成：12 道题目入库', 'success');
              A.render();
            });
          }
        }
        draw();
      }
    });
  }
})();
