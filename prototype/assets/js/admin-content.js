/* ============================================================
   云枢智学 · 管理端 · 学科管理 & B站课程库
   ============================================================ */
(function () {
  'use strict';
  const A = window.Admin;
  const { S, icon, esc, toast, U, app } = A;
  const COLORS = ['#6366f1', '#8b5cf6', '#0ea5e9', '#14b8a6', '#f59e0b', '#ef4444', '#ec4899', '#64748b'];

  function markErr(el, msg) {
    if (!el) return;
    el.classList.add('is-error');
    el.focus();
    U.shake(el);
    toast(msg, 'warning');
    el.addEventListener('input', () => el.classList.remove('is-error'), { once: true });
  }

  /* ================= 学科管理 ================= */
  A.page('subjects', function () {
    document.title = '学科管理 · 云枢智学管理后台';
    const subjects = DB.subjects;
    const stageTotal = subjects.reduce((s, x) => s + x.stages.length, 0);
    const qTotal = subjects.reduce((s, x) => s + x.questionCount, 0);
    const withStages = subjects.filter((x) => x.stages.length).length;

    const content = `
      <div class="a-stats">
        ${[
          ['总学科数', subjects.length, '个', 'layers', 'var(--primary-soft)', 'var(--primary)'],
          ['有阶段的学科', withStages, '个', 'checkCircle', 'var(--success-soft)', 'var(--success)'],
          ['阶段总数', stageTotal, '个', 'list', 'var(--info-soft)', 'var(--info)'],
          ['题目总数', qTotal, '道', 'file', '#fff7ed', '#ea580c']
        ].map(([l, v, u, ic, bg, fg]) => `
          <div class="a-stat"><div class="as-top"><span class="as-label">${l}</span><span class="as-ico" style="background:${bg};color:${fg}">${icon(ic, 18)}</span></div>
          <div class="as-num">${v}<small>${u}</small></div>
          <div class="as-trend flat">${icon('info', 11)} <span>按排序号展示</span></div></div>`).join('')}
      </div>

      <div class="subj-grid">
        ${subjects.map((s, si) => `
          <div class="subj-card" data-subject="${s.id}">
            <div class="subj-card-head">
              <span class="s-ico" style="background:${s.color}18">${s.icon}</span>
              <div style="min-width:0;flex:1">
                <div class="s-name">${esc(s.name)} <span class="sort-badge">排序 ${s.sort}</span></div>
                <div class="s-desc">${esc(s.desc)}</div>
              </div>
              <div class="s-tools">
                <button class="btn-icon" title="上移" data-sub-move="${s.id}" data-dir="-1" ${si === 0 ? 'disabled' : ''}>${icon('arrowUp', 14)}</button>
                <button class="btn-icon" title="下移" data-sub-move="${s.id}" data-dir="1" ${si === subjects.length - 1 ? 'disabled' : ''}>${icon('arrowDown', 14)}</button>
                <button class="btn-icon" title="编辑学科" data-sub-edit="${s.id}">${icon('edit', 14)}</button>
                <button class="btn-icon" title="删除学科" data-sub-del="${s.id}" style="color:var(--danger)">${icon('trash', 14)}</button>
              </div>
            </div>
            <div class="subj-stats">
              <div class="subj-stat"><b>${s.courseCount}</b><span>课程数</span></div>
              <div class="subj-stat"><b>${s.routeCount}</b><span>路线数</span></div>
              <div class="subj-stat"><b>${s.questionCount}</b><span>题目数</span></div>
            </div>
            <div class="stage-admin-list">
              ${s.stages.length ? s.stages.map((st, sti) => `
                <div class="stage-admin-row">
                  <span class="st-ic">${st.icon}</span>
                  <span class="st-n ${st.enabled === false ? 'disabled' : ''}">${esc(st.name)}</span>
                  <span class="st-c">${st.questions.length} 题</span>
                  <button class="switch ${st.enabled === false ? '' : 'on'}" data-stage-toggle="${s.id}|${st.id}" title="${st.enabled === false ? '启用阶段' : '禁用阶段'}"></button>
                  <span class="st-a">
                    <button title="上移" data-stage-move="${s.id}|${st.id}|-1" ${sti === 0 ? 'disabled' : ''}>${icon('arrowUp', 12)}</button>
                    <button title="下移" data-stage-move="${s.id}|${st.id}|1" ${sti === s.stages.length - 1 ? 'disabled' : ''}>${icon('arrowDown', 12)}</button>
                    <button title="编辑" data-stage-edit="${s.id}|${st.id}">${icon('edit', 12)}</button>
                    <button title="删除" data-stage-del="${s.id}|${st.id}" style="color:var(--danger)">${icon('trash', 12)}</button>
                  </span>
                </div>`).join('') : `<div class="empty" style="padding:16px;font-size:11px">该学科暂无阶段</div>`}
              <button class="add-stage-btn" data-stage-add="${s.id}">${icon('plus', 12)} 添加阶段</button>
            </div>
          </div>`).join('')}
      </div>`;

    A.layout({
      title: '学科管理', subtitle: '维护学科、阶段与排序，搭建内容体系的基础结构。', active: 'subjects', content,
      actions: `<button class="btn btn-ghost btn-sm" id="refreshSubjects">${icon('refresh', 14)} 刷新</button><button class="btn btn-primary" id="addSubject">${icon('plus', 15)} 新增学科</button>`
    });

    const draw = () => A.render();

    if (subjects.length === 0) {
      document.querySelector('.subj-grid').innerHTML = U.emptyState('暂无学科数据', '点击右上角新增学科开始搭建内容体系');
    }

    document.getElementById('addSubject').addEventListener('click', () => openSubjectForm(null));
    document.getElementById('refreshSubjects').addEventListener('click', () => { toast('已刷新', 'success'); draw(); });
    app.querySelectorAll('[data-sub-move]').forEach((b) => b.addEventListener('click', () => moveItem(DB.subjects, b.dataset.subMove, +b.dataset.dir, draw)));
    app.querySelectorAll('[data-sub-edit]').forEach((b) => b.addEventListener('click', () => openSubjectForm(DB.subjectById(b.dataset.subEdit))));
    app.querySelectorAll('[data-sub-del]').forEach((b) => b.addEventListener('click', () => deleteSubject(DB.subjectById(b.dataset.subDel), draw)));
    app.querySelectorAll('[data-stage-add]').forEach((b) => b.addEventListener('click', () => openStageForm(DB.subjectById(b.dataset.stageAdd), null)));
    app.querySelectorAll('[data-stage-edit]').forEach((b) => {
      const [sid, stid] = b.dataset.stageEdit.split('|');
      b.addEventListener('click', () => {
        const sub = DB.subjectById(sid);
        openStageForm(sub, sub.stages.find((x) => x.id === stid));
      });
    });
    app.querySelectorAll('[data-stage-del]').forEach((b) => {
      const [sid, stid] = b.dataset.stageDel.split('|');
      b.addEventListener('click', () => deleteStage(sid, stid, draw));
    });
    app.querySelectorAll('[data-stage-move]').forEach((b) => {
      const [sid, stid, dir] = b.dataset.stageMove.split('|');
      b.addEventListener('click', () => {
        const sub = DB.subjectById(sid);
        moveItem(sub.stages, stid, +dir, () => { A.render(); });
      });
    });
    app.querySelectorAll('[data-stage-toggle]').forEach((b) => {
      const [sid, stid] = b.dataset.stageToggle.split('|');
      b.addEventListener('click', () => {
        const sub = DB.subjectById(sid);
        const st = sub.stages.find((x) => x.id === stid);
        st.enabled = st.enabled === false;
        toast(`阶段「${st.name}」已${st.enabled === false ? '禁用' : '启用'}`, 'success');
        A.render();
      });
    });
  });

  function moveItem(arr, id, dir, done) {
    const i = arr.findIndex((x) => x.id === id);
    const j = i + dir;
    if (i < 0 || j < 0 || j >= arr.length) return;
    [arr[i], arr[j]] = [arr[j], arr[i]];
    if (arr[i].sort !== undefined) arr.forEach((x, k) => { x.sort = k + 1; });
    done();
  }

  function openSubjectForm(subject) {
    const isEdit = !!subject;
    let color = subject ? subject.color : COLORS[0];
    const body = `
      <form id="subjectForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>学科名称 <span class="req">*</span></label><input class="input" id="sName" placeholder="如：AI 大模型开发" value="${subject ? esc(subject.name) : ''}" maxlength="30"></div>
          <div class="field"><label>学科图标 Emoji <span class="req">*</span></label><input class="input" id="sIcon" placeholder="如：🧠" value="${subject ? esc(subject.icon) : ''}" maxlength="4"></div>
        </div>
        <div class="field"><label>学科描述 <span class="req">*</span></label><textarea class="textarea" id="sDesc" placeholder="一句话说明该学科的学习内容与目标" style="min-height:70px" maxlength="120">${subject ? esc(subject.desc) : ''}</textarea></div>
        <div class="form-grid">
          <div class="field"><label>排序号</label><input class="input" id="sSort" type="number" min="1" value="${subject ? subject.sort : DB.subjects.length + 1}"><div class="hint">数字越小越靠前</div></div>
          <div class="field"><label>主题颜色</label>
            <div class="color-palette" id="colorPalette">
              ${COLORS.map((c) => `<button type="button" class="color-swatch ${color === c ? 'active' : ''}" data-color="${c}" style="background:${c}"></button>`).join('')}
            </div>
          </div>
        </div>
      </form>`;
    U.openModal({
      title: isEdit ? '编辑学科' : '新增学科', desc: isEdit ? '修改后立即生效' : '创建学科后即可添加阶段与题目',
      body,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveSubject">${isEdit ? '保存修改' : '创建学科'}</button>`,
      onMount(el, close) {
        el.querySelectorAll('[data-color]').forEach((b) => b.addEventListener('click', () => {
          color = b.dataset.color;
          el.querySelectorAll('[data-color]').forEach((x) => x.classList.toggle('active', x === b));
        }));
        el.querySelector('#saveSubject').addEventListener('click', () => {
          const name = el.querySelector('#sName').value.trim();
          const ic = el.querySelector('#sIcon').value.trim();
          const desc = el.querySelector('#sDesc').value.trim();
          const sort = Math.max(1, +el.querySelector('#sSort').value || DB.subjects.length + 1);
          if (!name) return markErr(el.querySelector('#sName'), '请输入学科名称');
          if (!ic) return markErr(el.querySelector('#sIcon'), '请输入学科图标 Emoji');
          if (!desc) return markErr(el.querySelector('#sDesc'), '请输入学科描述');
          if (isEdit) {
            Object.assign(subject, { name, icon: ic, desc, sort, color });
            toast('学科已更新', 'success');
          } else {
            DB.subjects.push({
              id: 'subj_' + Date.now(), name, icon: ic, desc, sort, color,
              tag: '新学科', stages: [], courseCount: 0, routeCount: 0, questionCount: 0,
              createdAt: '2026-12-09'
            });
            toast('学科已创建', 'success');
          }
          DB.subjects.sort((a, b) => a.sort - b.sort);
          close();
          A.render();
        });
      }
    });
  }

  function deleteSubject(subject, done) {
    if (!subject) return;
    const withQ = subject.stages.filter((st) => st.questions.length);
    let message;
    if (subject.stages.length && withQ.length) {
      message = `学科「${subject.name}」下有 <b>${subject.stages.length}</b> 个阶段，共 <b>${subject.questionCount}</b> 道题目。删除后这些阶段与题目将不再展示。`;
    } else if (subject.stages.length) {
      message = `学科「${subject.name}」下有 <b>${subject.stages.length}</b> 个阶段（暂无题目）。删除后阶段信息将一并移除。`;
    } else {
      message = `学科「${subject.name}」暂无阶段与题目，删除后该学科将从内容体系中移除。`;
    }
    const extra = subject.courseCount || subject.routeCount
      ? `<div class="tip" style="margin-top:12px">${icon('info', 15)}<span>该学科关联 ${subject.courseCount} 门课程、${subject.routeCount} 条学习路线，删除前请确认相关内容的归属。</span></div>` : '';
    U.confirmDialog({
      title: '删除学科？', message: message + extra, confirmText: '删除学科', tone: 'danger'
    }).then((ok) => {
      if (!ok) return;
      const i = DB.subjects.findIndex((s) => s.id === subject.id);
      if (i >= 0) DB.subjects.splice(i, 1);
      toast('学科已删除（逻辑删除）', 'success');
      done();
    });
  }

  function openStageForm(subject, stage) {
    if (!subject) return;
    const isEdit = !!stage;
    U.openModal({
      title: isEdit ? '编辑阶段' : '添加阶段', desc: `所属学科：${subject.name}`,
      body: `<form id="stageForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>阶段图标</label><input class="input" id="stIcon" placeholder="留空默认 📘" value="${stage ? esc(stage.icon) : ''}" maxlength="4"><div class="hint">可输入一个 Emoji</div></div>
          <div class="field"><label>排序号</label><input class="input" id="stSort" type="number" min="1" value="${stage ? stage.sort : subject.stages.length + 1}"></div>
        </div>
        <div class="field"><label>阶段名称 <span class="req">*</span></label><input class="input" id="stName" placeholder="如：RAG 与知识库" value="${stage ? esc(stage.name) : ''}" maxlength="30"></div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveStage">${isEdit ? '保存修改' : '添加阶段'}</button>`,
      onMount(el, close) {
        el.querySelector('#saveStage').addEventListener('click', () => {
          const name = el.querySelector('#stName').value.trim();
          if (!name) return markErr(el.querySelector('#stName'), '请输入阶段名称');
          const ic = el.querySelector('#stIcon').value.trim() || '📘';
          const sort = Math.max(1, +el.querySelector('#stSort').value || subject.stages.length + 1);
          if (isEdit) {
            Object.assign(stage, { name, icon: ic, sort });
            toast('阶段已更新', 'success');
          } else {
            subject.stages.push({ id: subject.id + '-st' + Date.now(), name, icon: ic, subjectId: subject.id, enabled: true, sort, questions: [] });
            toast('阶段已添加', 'success');
          }
          subject.stages.sort((a, b) => a.sort - b.sort);
          close();
          A.render();
        });
      }
    });
  }

  function deleteStage(sid, stid, done) {
    const sub = DB.subjectById(sid);
    if (!sub) return;
    const st = sub.stages.find((x) => x.id === stid);
    if (!st) return;
    U.confirmDialog({
      title: '删除阶段？',
      message: `阶段「${st.name}」下关联 <b>${st.questions.length}</b> 道题目，删除后阶段与题目将不再展示。`,
      confirmText: '删除阶段', tone: 'danger'
    }).then((ok) => {
      if (!ok) return;
      sub.stages = sub.stages.filter((x) => x.id !== stid);
      sub.questionCount = sub.stages.reduce((s, x) => s + x.questions.length, 0);
      toast('阶段已删除（逻辑删除）', 'success');
      done();
    });
  }

  /* ================= B 站课程库 ================= */
  A.page('courses', function () {
    document.title = 'B站课程库 · 云枢智学管理后台';
    if (!S.courseFilter) S.courseFilter = { kw: '', subject: '全部学科', source: '全部来源' };
    const f = S.courseFilter;
    const allSubs = [...DB.subjects, DB.otherSubject];
    const totalHours = Math.round(DB.courses.reduce((s, c) => s + c.duration, 0) / 60 * 10) / 10;
    const relatedSubjects = new Set(DB.courses.flatMap((c) => c.subjectIds).filter((id) => id !== 'other')).size;

    const content = `
      <div class="a-mini-stats">
        <div class="a-mini-stat"><span class="mi" style="background:var(--primary-soft);color:var(--primary)">${icon('play', 18)}</span><div><b>${DB.courses.length} <small>门</small></b><span>课程总数</span></div></div>
        <div class="a-mini-stat"><span class="mi" style="background:var(--info-soft);color:var(--info)">${icon('clock', 18)}</span><div><b>${totalHours} <small>小时</small></b><span>总时长</span></div></div>
        <div class="a-mini-stat"><span class="mi" style="background:var(--success-soft);color:var(--success)">${icon('layers', 18)}</span><div><b>${relatedSubjects} <small>个</small></b><span>关联学科数</span></div></div>
      </div>

      <div class="a-filters">
        <div class="search">${icon('search', 15)}<input class="input" id="courseKw" placeholder="搜索课程标题…" value="${esc(f.kw)}"></div>
        <select class="select" id="courseSubject">
          ${['全部学科', ...allSubs.map((s) => s.name)].map((n) => `<option ${f.subject === n ? 'selected' : ''}>${n === '全部学科' ? '全部学科' : n}</option>`).join('')}
        </select>
        <select class="select" id="courseSource">
          ${['全部来源', 'B站', '其他'].map((n) => `<option ${f.source === n ? 'selected' : ''}>${n === '全部来源' ? '全部来源' : n}</option>`).join('')}
        </select>
        <span class="spacer"></span>
        <span class="text-3 small" id="courseCount"></span>
      </div>

      <div class="a-table-card">
        <div class="table-wrap">
          <table class="table">
            <thead><tr>
              <th style="width:52px">序号</th><th style="width:74px">封面</th><th>课程名称</th><th>BV 号</th><th>时长</th><th>学科</th><th>来源</th><th style="width:130px">操作</th>
            </tr></thead>
            <tbody id="courseRows"></tbody>
          </table>
        </div>
        <div class="a-table-foot"><span class="total" id="courseFoot"></span><span class="text-3 tiny">共 ${DB.courses.length} 门课程 · 单次批量导入上限 2000 行</span></div>
      </div>`;

    A.layout({
      title: 'B站课程库', subtitle: '统一维护 B 站课程资源，支持批量导入与多学科关联。', active: 'courses', content,
      actions: `<button class="btn btn-ghost" id="importCourses">${icon('upload', 15)} 批量导入</button><button class="btn btn-primary" id="addCourse">${icon('plus', 15)} 新增课程</button>`
    });

    function filtered() {
      return DB.courses.filter((c) => {
        if (f.kw && !c.name.includes(f.kw) && !(c.bv || '').includes(f.kw)) return false;
        if (f.subject !== '全部学科' && !c.subjectNames.includes(f.subject)) return false;
        if (f.source !== '全部来源' && c.source !== f.source) return false;
        return true;
      });
    }

    function renderRows() {
      const list = filtered();
      const host = document.getElementById('courseRows');
      if (!host) return;
      document.getElementById('courseCount').textContent = `筛选出 ${list.length} 门课程`;
      document.getElementById('courseFoot').textContent = `当前展示 ${list.length} / ${DB.courses.length} 门`;
      if (!list.length) {
        host.innerHTML = `<tr class="empty-row"><td colspan="8">${U.emptyState('暂无匹配的课程，试试调整筛选条件', '清空筛选条件或新增课程')}</td></tr>`;
        return;
      }
      host.innerHTML = list.map((c, i) => `
        <tr>
          <td class="text-3 num">${i + 1}</td>
          <td>${c.coverUrl
            ? `<span class="c-cover"><img src="${esc(c.coverUrl)}" alt="" style="width:100%;height:100%;object-fit:cover" onerror="this.style.display='none'"></span>`
            : `<span class="c-cover" style="background:${DB.coverMap[c.cover] || 'linear-gradient(135deg,#4f46e5,#7c3aed)'}">${DB.coverEmoji[c.cover] || '🎬'}</span>`}</td>
          <td>
            <div class="course-cell"><div class="cc-main">
              <b title="${esc(c.name)}">${esc(c.name)}</b>
              <span>${c.source === 'B站' ? '来自 B 站' : '外部课程'} · 创建于 ${esc(c.createdAt)}</span>
            </div></div>
          </td>
          <td class="mono small" style="color:var(--text-2)">${c.bv || '<span class="text-3">—</span>'}</td>
          <td class="nowrap small">${A.fmtMinutes(c.duration)}</td>
          <td><div class="subj-tags">${c.subjectNames.map((n, k) => `<span class="tag" ${k === 0 ? 'style="background:var(--primary-soft);color:var(--primary)"' : ''}>${esc(n)}</span>`).join('')}</div></td>
          <td><span class="badge ${c.source === 'B站' ? 'badge-info' : 'badge-outline'}">${esc(c.source)}</span></td>
          <td><div class="row-actions">
            <button class="btn" data-course-edit="${c.id}">${icon('edit', 13)} 编辑</button>
            <button class="btn danger" data-course-del="${c.id}">${icon('trash', 13)} 删除</button>
          </div></td>
        </tr>`).join('');
      host.querySelectorAll('[data-course-edit]').forEach((b) => b.addEventListener('click', () => openCourseForm(DB.courseById(b.dataset.courseEdit))));
      host.querySelectorAll('[data-course-del]').forEach((b) => b.addEventListener('click', () => {
        const c = DB.courseById(b.dataset.courseDel);
        if (!c) return;
        const refs = DB.routes.filter((r) => r.courseIds.includes(c.id));
        U.confirmDialog({
          title: '删除课程？',
          message: `课程「${c.name}」将从课程库中移除。${refs.length ? `该课程已被 <b>${refs.length}</b> 条学习路线引用，删除后会同步从这些路线中移除。` : ''}`,
          confirmText: '删除课程', tone: 'danger'
        }).then((ok) => {
          if (!ok) return;
          const idx = DB.courses.findIndex((x) => x.id === c.id);
          if (idx >= 0) DB.courses.splice(idx, 1);
          DB.routes.forEach((r) => { r.courseIds = r.courseIds.filter((id) => id !== c.id); });
          toast('课程已删除（逻辑删除）', 'success');
          A.render();
        });
      }));
    }

    renderRows();

    const kw = document.getElementById('courseKw');
    kw.addEventListener('input', U.debounce(() => { f.kw = kw.value.trim(); renderRows(); }, 240));
    document.getElementById('courseSubject').addEventListener('change', (e) => { f.subject = e.target.value === '全部学科' ? '全部学科' : e.target.value; renderRows(); });
    document.getElementById('courseSource').addEventListener('change', (e) => { f.source = e.target.value === '全部来源' ? '全部来源' : e.target.value; renderRows(); });
    document.getElementById('addCourse').addEventListener('click', () => openCourseForm(null));
    document.getElementById('importCourses').addEventListener('click', openCourseImport);
  });

  function openCourseForm(course) {
    const isEdit = !!course;
    const allSubs = [...DB.subjects, DB.otherSubject];
    let selected = course ? course.subjectIds.slice() : [];
    let coverUrl = course ? (course.coverUrl || '') : '';
    const mins = course ? course.duration : 0;
    U.openModal({
      title: isEdit ? '编辑课程' : '新增课程', size: 'modal-lg',
      desc: '所属学科可多选，第一个选中的学科将作为主学科',
      body: `<form id="courseForm" novalidate>
        <div class="field"><label>课程名称 <span class="req">*</span></label><input class="input" id="cName" placeholder="请输入课程名称" value="${course ? esc(course.name) : ''}" maxlength="80"></div>
        <div class="form-grid">
          <div class="field"><label>BV 号</label><input class="input" id="cBv" placeholder="选填，如 BV1xx411c7mD" value="${course ? esc(course.bv || '') : ''}"><div class="hint">全库唯一，选填</div></div>
          <div class="field"><label>课程来源 <span class="req">*</span></label>
            <select class="select" id="cSource">${['B站', '其他'].map((s) => `<option ${course && course.source === s ? 'selected' : ''}>${s}</option>`).join('')}</select>
          </div>
          <div class="field"><label>课程时长 <span class="req">*</span></label>
            <div class="row gap-8">
              <div class="input-icon" style="flex:1">${icon('clock', 15)}<input class="input" id="cDurH" type="number" min="0" max="99" placeholder="时" value="${mins ? Math.floor(mins / 60) : ''}"></div>
              <span class="text-3">:</span>
              <div class="input-icon" style="flex:1">${icon('clock', 15)}<input class="input" id="cDurM" type="number" min="0" max="59" placeholder="分" value="${mins ? mins % 60 : ''}"></div>
            </div>
          </div>
          <div class="field"><label>封面图片 URL</label><input class="input" id="cCover" placeholder="选填，留空使用默认封面" value="${esc(coverUrl)}"></div>
        </div>
        <div class="field"><label>所属学科 <span class="req">*</span></label>
          <div class="subj-pick" id="subjPick">
            ${allSubs.map((s) => `<label data-pick="${s.id}"><span class="checkbox ${selected.includes(s.id) ? 'checked' : ''}">${icon('check', 11)}</span>${s.icon} ${esc(s.name)}${s.id === 'other' ? '<span class="text-3 tiny" style="margin-left:auto">兜底项</span>' : ''}</label>`).join('')}
          </div>
          <div class="selected-order" id="selectedOrder"></div>
          <div class="hint">可同时关联多个学科；选择「其他学科」时不能与其他学科同时选中</div>
        </div>
        <div class="field"><label>课程链接</label><input class="input" id="cUrl" placeholder="选填，留空则按 BV 号生成 B 站链接" value="${course ? esc(course.url || '') : ''}"></div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveCourse">${isEdit ? '保存修改' : '创建课程'}</button>`,
      onMount(el, close) {
        const orderHost = el.querySelector('#selectedOrder');
        const drawOrder = () => {
          orderHost.innerHTML = selected.map((id, i) => {
            const s = allSubs.find((x) => x.id === id);
            return s ? `<span class="tag"><b>${i === 0 ? '主' : i + 1}</b>${esc(s.name)}</span>` : '';
          }).join('');
          el.querySelectorAll('[data-pick]').forEach((lab) => {
            lab.querySelector('.checkbox').classList.toggle('checked', selected.includes(lab.dataset.pick));
          });
        };
        drawOrder();
        el.querySelectorAll('[data-pick]').forEach((lab) => lab.addEventListener('click', (e) => {
          e.preventDefault();
          const id = lab.dataset.pick;
          if (id === 'other') {
            selected = selected.length === 1 && selected[0] === 'other' ? [] : ['other'];
          } else {
            selected = selected.filter((x) => x !== 'other');
            const i = selected.indexOf(id);
            if (i >= 0) selected.splice(i, 1); else selected.push(id);
          }
          drawOrder();
        }));
        el.querySelector('#saveCourse').addEventListener('click', () => {
          const name = el.querySelector('#cName').value.trim();
          const bv = el.querySelector('#cBv').value.trim();
          const h = +el.querySelector('#cDurH').value || 0;
          const m = +el.querySelector('#cDurM').value || 0;
          const duration = h * 60 + m;
          if (!name) return markErr(el.querySelector('#cName'), '请输入课程名称');
          if (!duration) return markErr(el.querySelector('#cDurM'), '请输入课程时长');
          if (!selected.length) { toast('请至少选择一个所属学科', 'warning'); U.shake(el.querySelector('#subjPick')); return; }
          if (bv && DB.courses.some((c) => c.bv === bv && (!isEdit || c.id !== course.id))) return markErr(el.querySelector('#cBv'), 'BV 号已存在，请检查');
          const source = el.querySelector('#cSource').value;
          const url = el.querySelector('#cUrl').value.trim() || (bv ? 'https://www.bilibili.com/video/' + bv : 'https://www.bilibili.com');
          const cover = el.querySelector('#cCover').value.trim();
          const data = {
            name, bv, duration, source, subjectIds: selected,
            subjectNames: selected.map((id) => id === 'other' ? '其他学科' : DB.subjectName(id)),
            primarySubject: selected[0] === 'other' ? '其他学科' : DB.subjectName(selected[0]),
            url, coverUrl: cover
          };
          if (isEdit) {
            Object.assign(course, data);
            toast('课程已更新', 'success');
          } else {
            DB.courses.unshift({
              id: 'c_' + Date.now(), ...data,
              cover: 'agent', createdAt: '2026-12-09'
            });
            toast('课程已创建', 'success');
          }
          close();
          A.render();
        });
      }
    });
  }

  function openCourseImport() {
    let fileName = '';
    let step = 1;
    const templateCsv = () => {
      A.exportCsv('云枢智学-课程导入模板.csv',
        ['课程名称', '时长（分钟）', '所属学科', '来源', 'BV号', '封面', '播放链接'],
        [['智能体开发实战', '320', 'AI应用与智能体开发', 'B站', 'BV1xx411c7mD', '', ''],
         ['大模型原理与微调', '420', 'AI大模型开发', 'B站', 'BV1ef4y1z7Wq', '', '']]);
      toast('导入模板已下载', 'success');
    };
    const modal = U.openModal({
      title: '批量导入课程', size: 'modal-lg', desc: '支持 .xlsx / .xls，单次最多 2000 行',
      body: `<div id="importBody"></div>`,
      onMount(el, close) {
        const host = el.querySelector('#importBody');
        function draw() {
          if (step === 1) {
            host.innerHTML = `
              <div class="template-row"><span>${icon('file', 13)} 首次导入？先下载标准模板填写</span><button id="dlTpl">${icon('download', 13)} 下载导入模板</button></div>
              <div class="dropzone" id="dropzone">
                <div class="dz-ic">${icon('upload', 21)}</div>
                <b>点击选择文件，或将 Excel 拖拽到此处</b>
                <p>支持 .xlsx / .xls，单文件 ≤ 5MB</p>
                <input type="file" id="courseFile" accept=".xlsx,.xls" hidden>
                <div id="fileBox">${fileName ? `<div class="dz-file">${icon('checkCircle', 17)}<div><b>${esc(fileName)}</b><span>已选择 · 等待解析</span></div></div>` : ''}</div>
              </div>
              <div class="import-note">表头按列名识别，列顺序可变。必需列：课程名称、时长（分钟）；可选列：所属学科、来源、BV号、封面、播放链接。<br>「所属学科」一格可写多个学科（中英文逗号分隔），第一个作为主学科。任一行无效时整份文件将被拒绝。</div>
              <div class="row" style="justify-content:flex-end;gap:8px;margin-top:16px">
                <button class="btn btn-ghost" data-cancel>取消</button>
                <button class="btn btn-soft" id="sampleFile">使用示例文件</button>
                <button class="btn btn-primary" id="parseFile" ${fileName ? '' : 'disabled'}>解析并预览</button>
              </div>`;
            const dz = host.querySelector('#dropzone');
            const input = host.querySelector('#courseFile');
            dz.addEventListener('click', (e) => { if (e.target.closest('input')) return; input.click(); });
            input.addEventListener('change', () => {
              if (input.files[0]) { fileName = input.files[0].name; draw(); }
            });
            ['dragover', 'dragenter'].forEach((ev) => dz.addEventListener(ev, (e) => { e.preventDefault(); dz.classList.add('drag'); }));
            ['dragleave', 'drop'].forEach((ev) => dz.addEventListener(ev, (e) => { e.preventDefault(); dz.classList.remove('drag'); }));
            dz.addEventListener('drop', (e) => {
              const f = e.dataTransfer.files[0];
              if (f) { fileName = f.name; draw(); }
            });
            host.querySelector('#dlTpl').addEventListener('click', templateCsv);
            host.querySelector('#sampleFile').addEventListener('click', () => { fileName = '课程批量导入_示例.xlsx'; draw(); });
            host.querySelector('[data-cancel]').addEventListener('click', close);
            host.querySelector('#parseFile').addEventListener('click', () => { step = 2; draw(); });
          } else {
            host.innerHTML = `
              <div class="row gap-10" style="margin-bottom:4px">${icon('checkCircle', 18)}<b style="font-size:13px;color:var(--text)">${esc(fileName)}</b><span class="badge badge-success">解析成功</span></div>
              <div class="import-stats">
                <div class="import-stat"><b style="color:var(--success)">3</b><span>新增</span></div>
                <div class="import-stat"><b style="color:var(--primary)">2</b><span>覆盖更新</span></div>
                <div class="import-stat"><b>0</b><span>警告</span></div>
                <div class="import-stat"><b>5</b><span>数据行</span></div>
              </div>
              <div class="tip" style="margin-bottom:12px">${icon('info', 15)}<span>其中 2 门课程已被 1 条学习路线引用，导入后将按 Excel 内容覆盖更新，关联学科整体替换。</span></div>
              <div class="import-preview">
                <table class="table"><thead><tr><th>行号</th><th>课程名称</th><th>时长</th><th>所属学科</th><th>结果</th></tr></thead><tbody>
                  <tr><td>2</td><td>AI 产品经理入门</td><td>180 分钟</td><td>AI应用与智能体开发</td><td><span class="badge badge-success">新增</span></td></tr>
                  <tr><td>3</td><td>多模态大模型应用</td><td>260 分钟</td><td>AI大模型开发</td><td><span class="badge badge-success">新增</span></td></tr>
                  <tr><td>4</td><td>AIGC 商业实战</td><td>210 分钟</td><td>AI视觉设计</td><td><span class="badge badge-success">新增</span></td></tr>
                  <tr><td>5</td><td>智能体开发实战：从 0 到 1 构建 AI Agent</td><td>320 分钟</td><td>AI应用与智能体开发</td><td><span class="badge badge-primary">覆盖更新</span></td></tr>
                  <tr><td>6</td><td>大模型原理与微调系统课</td><td>420 分钟</td><td>AI大模型开发</td><td><span class="badge badge-primary">覆盖更新</span></td></tr>
                </tbody></table>
              </div>
              <div class="import-note">校验口径：任一行无效（课程名称缺失、时长非数字等）即整份拒绝导入，不写入任何数据。确认后列表按 Excel 行序排列。</div>
              <div class="row" style="justify-content:flex-end;gap:8px;margin-top:16px">
                <button class="btn btn-ghost" id="reupload">重新上传</button>
                <button class="btn btn-primary" id="confirmImport">${icon('check', 14)} 确认导入 5 门课程</button>
              </div>`;
            host.querySelector('#reupload').addEventListener('click', () => { step = 1; fileName = ''; draw(); });
            host.querySelector('#confirmImport').addEventListener('click', () => {
              const newOnes = [
                ['AI 产品经理入门', 180, ['ai-agent'], 'agent'],
                ['多模态大模型应用', 260, ['llm'], 'llm'],
                ['AIGC 商业实战', 210, ['vision'], 'design']
              ];
              newOnes.forEach(([name, dur, sids, key], i) => {
                DB.courses.unshift({
                  id: 'cimp_' + Date.now() + i, name, bv: '', duration: dur,
                  cover: key, subjectIds: sids, source: 'B站',
                  subjectNames: sids.map((id) => DB.subjectName(id)), primarySubject: DB.subjectName(sids[0]),
                  url: 'https://www.bilibili.com', createdAt: '2026-12-09', coverUrl: ''
                });
              });
              close();
              toast('导入完成：新增 3 门、覆盖更新 2 门', 'success');
              A.render();
            });
          }
        }
        draw();
      }
    });
  }
})();
