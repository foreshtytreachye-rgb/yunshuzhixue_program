/* ============================================================
   云枢智学 · 管理端 · 学习路线管理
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
  function routeCourses(route) { return route.courseIds.map(DB.courseById).filter(Boolean); }
  function routeDuration(route) { return routeCourses(route).reduce((s, c) => s + c.duration, 0); }
  const educationOf = (r) => r.education || (r.id === 'r6' ? '大专及以上' : '本科及以上');

  A.page('routes', function (parts) {
    document.title = '学习路线 · 云枢智学管理后台';
    if (S.routeDetailId) {
      const r = DB.routeById(S.routeDetailId);
      if (r) { drawRouteDetail(r); return; }
      S.routeDetailId = null;
    }
    drawRouteList(parts);
  });

  /* ---------- 路线列表 ---------- */
  function drawRouteList(parts) {
    const routes = DB.routes;
    const content = `
      <div class="route-admin-grid" id="routeGrid">
        ${routes.length ? routes.map((r) => {
          const courses = routeCourses(r);
          return `<div class="route-admin-card">
            <div class="rac-head">
              <div class="rac-top">
                <h4>${r.icon ? r.icon + ' ' : ''}${esc(r.name)}</h4>
                <span class="badge badge-${r.enabled !== false ? 'success' : 'outline'}">${r.enabled !== false ? '启用' : '禁用'}</span>
              </div>
              <div class="rac-meta">
                <span>${icon('layers', 11)} ${esc(DB.subjectName(r.subjectId))}</span>
                <span>${icon('graduation', 11)} 适合学历：${educationOf(r)}</span>
                <span>${icon('play', 11)} ${courses.length} 门课程</span>
                <span>${icon('clock', 11)} ${A.fmtMinutes(routeDuration(r))}</span>
              </div>
              <div class="rac-desc">${esc(r.desc)}</div>
            </div>
            <div class="rac-courses">
              ${courses.length ? courses.slice(0, 4).map((c, i) => `<div class="route-preview-course"><span class="n">${i + 1}</span><span class="t">${esc(c.name)}</span></div>`).join('')
                : '<div class="route-preview-course text-3">暂无课程</div>'}
              ${courses.length > 4 ? `<div class="route-preview-course more">还有 ${courses.length - 4} 门课程…</div>` : ''}
            </div>
            <div class="rac-foot">
              <button class="btn btn-ghost" data-r-preview="${r.id}">${icon('eye', 13)} 预览</button>
              <button class="btn btn-ghost" data-r-edit="${r.id}">${icon('edit', 13)} 编辑</button>
              <button class="btn btn-ghost" data-r-detail="${r.id}">${icon('list', 13)} 课程管理</button>
              <button class="btn btn-ghost danger" data-r-del="${r.id}" style="color:var(--danger)">${icon('trash', 13)}</button>
              <span class="status-toggle">启用
                <button class="switch ${r.enabled !== false ? 'on' : ''}" data-r-toggle="${r.id}" title="${r.enabled !== false ? '禁用路线' : '启用路线'}"></button>
              </span>
            </div>
          </div>`;
        }).join('') : U.emptyState('暂无学习路线，点击上方新建路线创建一条', '从学科与课程库开始编排学习路径')}
      </div>`;

    A.layout({
      title: '学习路线', subtitle: '按学科编排课程顺序，为学员提供清晰的学习路径。', active: 'routes', content,
      actions: `<button class="btn btn-ghost btn-sm" id="refreshRoutes">${icon('refresh', 14)} 刷新</button><button class="btn btn-primary" id="newRoute">${icon('plus', 15)} 新建路线</button>`
    });

    document.getElementById('newRoute').addEventListener('click', () => openRouteForm(null));
    document.getElementById('refreshRoutes').addEventListener('click', () => { toast('已刷新', 'success'); A.render(); });
    app.querySelectorAll('[data-r-preview]').forEach((b) => b.addEventListener('click', () => previewRoute(DB.routeById(b.dataset.rPreview))));
    app.querySelectorAll('[data-r-edit]').forEach((b) => b.addEventListener('click', () => openRouteForm(DB.routeById(b.dataset.rEdit))));
    app.querySelectorAll('[data-r-detail]').forEach((b) => b.addEventListener('click', () => { S.routeDetailId = b.dataset.rDetail; A.render(); }));
    app.querySelectorAll('[data-r-del]').forEach((b) => b.addEventListener('click', () => deleteRoute(DB.routeById(b.dataset.rDel))));
    app.querySelectorAll('[data-r-toggle]').forEach((b) => b.addEventListener('click', () => {
      const r = DB.routeById(b.dataset.rToggle);
      if (!r) return;
      r.enabled = r.enabled === false;
      toast(`路线「${r.name}」已${r.enabled === false ? '禁用' : '启用'}`, 'success');
      A.render();
    }));

    if (parts && parts[1] === 'new') {
      setTimeout(() => openRouteForm(null, true), 80);
    }
  }

  /* ---------- 新建 / 编辑 ---------- */
  function openRouteForm(route, fromHash) {
    const isEdit = !!route;
    const subjects = DB.subjects;
    let subjectId = route ? route.subjectId : subjects[0].id;
    let courseIds = route ? route.courseIds.slice() : [];
    let enabled = route ? route.enabled !== false : true;

    const modal = U.openModal({
      title: isEdit ? '编辑学习路线' : '新建学习路线', size: 'modal-xl',
      desc: '基本信息与课程编排可以一起保存',
      body: `<form id="routeForm" novalidate>
        <div class="form-grid">
          <div class="field"><label>路线名称 <span class="req">*</span></label><input class="input" id="rName" placeholder="如：AI 智能体工程师进阶路线" value="${route ? esc(route.name) : ''}" maxlength="40"></div>
          <div class="field"><label>关联学科 <span class="req">*</span></label><select class="select" id="rSubject">${subjects.map((s) => `<option value="${s.id}" ${s.id === subjectId ? 'selected' : ''}>${esc(s.name)}</option>`).join('')}</select></div>
          <div class="field"><label>路线图标</label><input class="input" id="rIcon" placeholder="选填，如 🚀" value="${route && route.icon ? esc(route.icon) : ''}" maxlength="4"></div>
          <div class="field"><label>适合学历</label><select class="select" id="rEdu">${['大专及以上', '本科及以上', '硕士及以上', '不限'].map((e) => `<option ${(route ? educationOf(route) : '本科及以上') === e ? 'selected' : ''}>${e}</option>`).join('')}</select></div>
        </div>
        <div class="field"><label>路线描述</label><textarea class="textarea" id="rDesc" placeholder="说明适合人群与学习目标" style="min-height:62px" maxlength="160">${route ? esc(route.desc) : ''}</textarea></div>
        <div class="row-between" style="margin-bottom:8px">
          <label style="font-size:13px;font-weight:600;color:var(--text)">路线状态</label>
          <span class="switch-row"><span class="switch ${enabled ? 'on' : ''}" id="rStatusSwitch"></span><span id="rStatusText">${enabled ? '启用' : '禁用'}</span></span>
        </div>
        <div class="divider"></div>
        <div class="row-between" style="margin-bottom:10px">
          <label style="font-size:13px;font-weight:600;color:var(--text)">路线课程</label>
          <span class="text-3 tiny">从所选学科的课程库中勾选，右侧可调整顺序</span>
        </div>
        <div id="pickerHost"></div>
      </form>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="saveRoute">${isEdit ? '保存修改' : '新建路线'}</button>`,
      onClose() {
        if (fromHash && location.hash === '#/routes/new') A.go('#/routes');
      },
      onMount(el, close) {
        el.querySelector('#rStatusSwitch').addEventListener('click', (e) => {
          enabled = !enabled;
          e.currentTarget.classList.toggle('on', enabled);
          el.querySelector('#rStatusText').textContent = enabled ? '启用' : '禁用';
        });
        el.querySelector('#rSubject').addEventListener('change', (e) => {
          subjectId = e.target.value;
          const valid = new Set(subjectCourses(subjectId).map((c) => c.id));
          courseIds = courseIds.filter((id) => valid.has(id));
          drawPicker();
        });
        function subjectCourses(sid) {
          return DB.courses.filter((c) => c.subjectIds.includes(sid));
        }
        const host = el.querySelector('#pickerHost');
        function drawPicker() {
          const avail = subjectCourses(subjectId);
          const selected = courseIds.map(DB.courseById).filter(Boolean);
          host.innerHTML = `<div class="route-picker">
            <div class="route-picker-col">
              <div class="rpc-head"><span>${esc(DB.subjectName(subjectId))}课程</span><span>${avail.length} 门</span></div>
              <div class="route-picker-list" id="availList">
                ${avail.length ? avail.map((c) => `<div class="rp-course" data-pick-course="${c.id}">
                  <span class="checkbox ${courseIds.includes(c.id) ? 'checked' : ''}">${icon('check', 11)}</span>
                  <span class="nm" title="${esc(c.name)}">${esc(c.name)}</span>
                  <span class="dur">${A.fmtMinutes(c.duration)}</span>
                </div>`).join('') : `<div class="empty" style="padding:24px 10px"><div class="es">该学科暂无可选课程</div></div>`}
              </div>
            </div>
            <div class="route-picker-col">
              <div class="rpc-head"><span>已选课程</span><span>${courseIds.length} 门 · 可排序</span></div>
              <div class="route-picker-list" id="selectedList">
                ${selected.length ? selected.map((c, i) => `<div class="selected-course">
                  <span class="idx">${i + 1}</span>
                  <span class="nm" title="${esc(c.name)}">${esc(c.name)}</span>
                  <span class="sc-actions">
                    <button data-move="${c.id}|-1" ${i === 0 ? 'disabled' : ''} title="上移">${icon('arrowUp', 11)}</button>
                    <button data-move="${c.id}|1" ${i === selected.length - 1 ? 'disabled' : ''} title="下移">${icon('arrowDown', 11)}</button>
                    <button data-remove="${c.id}" title="移除" style="color:var(--danger)">${icon('x', 11)}</button>
                  </span>
                </div>`).join('') : `<div class="empty" style="padding:24px 10px"><div class="es">从左侧勾选课程</div></div>`}
              </div>
            </div>
          </div>`;
          host.querySelectorAll('[data-pick-course]').forEach((row) => row.addEventListener('click', () => {
            const id = row.dataset.pickCourse;
            const idx = courseIds.indexOf(id);
            if (idx >= 0) courseIds.splice(idx, 1); else courseIds.push(id);
            drawPicker();
          }));
          host.querySelectorAll('[data-move]').forEach((b) => b.addEventListener('click', () => {
            const [id, d] = b.dataset.move.split('|');
            const i = courseIds.indexOf(id);
            const j = i + +d;
            if (i < 0 || j < 0 || j >= courseIds.length) return;
            [courseIds[i], courseIds[j]] = [courseIds[j], courseIds[i]];
            drawPicker();
          }));
          host.querySelectorAll('[data-remove]').forEach((b) => b.addEventListener('click', () => {
            courseIds = courseIds.filter((x) => x !== b.dataset.remove);
            drawPicker();
          }));
        }
        drawPicker();

        el.querySelector('#saveRoute').addEventListener('click', () => {
          const name = el.querySelector('#rName').value.trim();
          if (!name) return markErr(el.querySelector('#rName'), '请输入路线名称');
          const data = {
            name, subjectId, enabled,
            icon: el.querySelector('#rIcon').value.trim(),
            education: el.querySelector('#rEdu').value,
            desc: el.querySelector('#rDesc').value.trim(),
            courseIds: courseIds.slice()
          };
          if (isEdit) {
            Object.assign(route, data);
            toast('学习路线已更新', 'success');
          } else {
            DB.routes.push({ id: 'r_' + Date.now(), ...data, audience: '适合本学科学习者', sort: DB.routes.length + 1 });
            toast('学习路线已创建', 'success');
          }
          close();
          if (fromHash) A.go('#/routes');
          else A.render();
        });
      }
    });
  }

  function deleteRoute(route) {
    if (!route) return;
    U.confirmDialog({
      title: '删除学习路线？',
      message: `路线「${route.name}」将从学员端下线（逻辑删除）。路线内课程不会被删除，但学员的路线进度将不可见。`,
      confirmText: '删除路线'
    }).then((ok) => {
      if (!ok) return;
      const i = DB.routes.findIndex((r) => r.id === route.id);
      if (i >= 0) DB.routes.splice(i, 1);
      if (S.routeDetailId === route.id) S.routeDetailId = null;
      toast('学习路线已删除', 'success');
      A.render();
    });
  }

  function previewRoute(route) {
    if (!route) return;
    const courses = routeCourses(route);
    U.openModal({
      title: '路线预览', desc: '学员视角预览', size: 'modal-lg',
      body: `<div style="border-radius:16px;padding:24px;background:linear-gradient(120deg,#1e1b4b,#312e81 55%,#155e75);color:#fff">
        <div class="eyebrow" style="color:#a5b4fc">LEARNING PATH</div>
        <div style="font-size:22px;font-weight:800;margin:7px 0 6px">${route.icon || '📍'} ${esc(route.name)}</div>
        <div style="font-size:11.5px;color:#a5b4fc">适合人群：${esc(route.audience || '本学科学习者')} · 适合学历：${educationOf(route)}</div>
        <p style="font-size:12px;color:#cbd5e1;line-height:1.7;margin-top:8px">${esc(route.desc)}</p>
        <div class="row gap-24" style="margin-top:14px;font-size:11px;color:#c7d2fe">
          <span>${icon('layers', 12)} ${esc(DB.subjectName(route.subjectId))}</span>
          <span>${icon('play', 12)} 共 ${courses.length} 门课程</span>
          <span>${icon('clock', 12)} ${A.fmtMinutes(routeDuration(route))}</span>
          <span>${icon('checkCircle', 12)} ${route.enabled !== false ? '启用中' : '已禁用'}</span>
        </div>
      </div>
      <div style="margin-top:16px;display:flex;flex-direction:column;gap:8px">
        ${courses.length ? courses.map((c, i) => `<div class="row gap-10" style="padding:10px 12px;border:1px solid var(--line-2);border-radius:9px">
          <span class="badge badge-primary">${i + 1}</span>
          <span style="flex:1;font-size:12.5px;color:var(--text)">${esc(c.name)}</span>
          <span class="text-3 small">${A.fmtMinutes(c.duration)}</span>
        </div>`).join('') : `<div class="empty" style="padding:30px"><div class="et">课程筹备中</div></div>`}
      </div>`,
      footer: `<button class="btn btn-ghost" data-close>关闭预览</button>`
    });
  }

  /* ---------- 路线详情 / 课程管理 ---------- */
  function drawRouteDetail(route) {
    const courses = routeCourses(route);
    const content = `
      <div class="route-detail-head">
        <button class="back" id="backList">${icon('chevronLeft', 14)} 返回路线列表</button>
        <div style="font-size:16px;font-weight:700;color:var(--ink)">${esc(route.name)} - 课程管理</div>
        <div style="margin-left:auto;display:flex;gap:8px">
          <button class="btn btn-ghost btn-sm" id="detailPreview">${icon('eye', 14)} 学员视角预览</button>
          <button class="btn btn-primary btn-sm" id="addFromLibrary">${icon('plus', 14)} 从课程库添加</button>
        </div>
      </div>

      <div class="route-info-card">
        <div class="ri"><span>关联学科</span><b>${esc(DB.subjectName(route.subjectId))}</b></div>
        <div class="ri"><span>路线状态</span><b style="display:flex;align-items:center;gap:6px;margin-top:2px">${A.statusBadge(route.enabled !== false ? '已启用' : '已禁用')}</b></div>
        <div class="ri"><span>课程数量</span><b>${courses.length} 门</b></div>
        <div class="ri"><span>总计时长</span><b>${A.fmtMinutes(routeDuration(route))}</b></div>
        <div class="route-info-desc">${esc(route.desc)} · 适合学历：${educationOf(route)} · 按列表顺序学习</div>
      </div>

      <div class="a-table-card">
        <div class="a-table-head"><div class="t">${icon('list', 15)} 路线课程 <span>${courses.length} 门 · 序号即学习顺序</span></div></div>
        <div class="table-wrap">
          <table class="table">
            <thead><tr><th style="width:60px">序号</th><th style="width:130px">BV 号</th><th>课程名称</th><th style="width:120px">时长</th><th style="width:120px">排序</th><th style="width:100px">操作</th></tr></thead>
            <tbody>
              ${courses.length ? courses.map((c, i) => `<tr>
                <td><span class="badge badge-primary">${i + 1}</span></td>
                <td class="mono small text-2">${c.bv || '—'}</td>
                <td><b style="font-size:12.5px;font-weight:600;color:var(--text)">${esc(c.name)}</b><div class="cell-sub">${esc(c.primarySubject)}</div></td>
                <td class="small text-2">${A.fmtMinutes(c.duration)}</td>
                <td><div class="row-actions" style="gap:3px">
                  <button class="btn" data-course-up="${c.id}" ${i === 0 ? 'disabled' : ''} title="上移">${icon('arrowUp', 13)}</button>
                  <button class="btn" data-course-down="${c.id}" ${i === courses.length - 1 ? 'disabled' : ''} title="下移">${icon('arrowDown', 13)}</button>
                </div></td>
                <td><div class="row-actions"><button class="btn danger" data-course-remove="${c.id}">${icon('trash', 13)} 移除</button></div></td>
              </tr>`).join('') : `<tr class="empty-row"><td colspan="6">${U.emptyState('暂无课程，点击右上角从课程库添加', '课程将按添加顺序排列')}</td></tr>`}
            </tbody>
          </table>
        </div>
      </div>`;

    A.layout({ title: '学习路线', subtitle: '管理路线课程与学习顺序。', active: 'routes', content });
    document.getElementById('backList').addEventListener('click', () => { S.routeDetailId = null; A.render(); });
    document.getElementById('detailPreview').addEventListener('click', () => previewRoute(route));
    document.getElementById('addFromLibrary').addEventListener('click', () => openFromLibrary(route));
    app.querySelectorAll('[data-course-up]').forEach((b) => b.addEventListener('click', () => moveCourse(route, b.dataset.courseUp, -1)));
    app.querySelectorAll('[data-course-down]').forEach((b) => b.addEventListener('click', () => moveCourse(route, b.dataset.courseDown, 1)));
    app.querySelectorAll('[data-course-remove]').forEach((b) => b.addEventListener('click', () => {
      const c = DB.courseById(b.dataset.courseRemove);
      if (!c) return;
      U.confirmDialog({
        title: '从路线移除课程？', message: `将《${c.name}》从「${route.name}」中移除。课程本身不会从课程库删除。`,
        confirmText: '移除课程'
      }).then((ok) => {
        if (!ok) return;
        route.courseIds = route.courseIds.filter((id) => id !== c.id);
        toast('课程已从路线移除', 'success');
        A.render();
      });
    }));
  }

  function moveCourse(route, cid, dir) {
    const i = route.courseIds.indexOf(cid);
    const j = i + dir;
    if (i < 0 || j < 0 || j >= route.courseIds.length) return;
    [route.courseIds[i], route.courseIds[j]] = [route.courseIds[j], route.courseIds[i]];
    A.render();
  }

  function openFromLibrary(route) {
    let search = '';
    const selected = new Set();
    U.openModal({
      title: '从课程库添加', desc: `路线：${route.name} · 已添加课程不可重复选择`, size: 'modal-lg',
      body: `<div class="search" style="position:relative;margin-bottom:12px">${icon('search', 15)}<input class="input" id="libSearch" placeholder="搜索课程名称…" style="padding-left:34px"></div>
        <div id="libList" style="max-height:360px;overflow-y:auto"></div>`,
      footer: `<button class="btn btn-ghost" data-close>取消</button><button class="btn btn-primary" id="addSelected" disabled>完成添加</button>`,
      onMount(el, close) {
        const listHost = el.querySelector('#libList');
        const addBtn = el.querySelector('#addSelected');
        function drawList() {
          const own = DB.courses.filter((c) => c.subjectIds.includes(route.subjectId) && c.name.includes(search));
          const others = DB.courses.filter((c) => !c.subjectIds.includes(route.subjectId) && c.name.includes(search));
          const row = (c) => {
            const added = route.courseIds.includes(c.id);
            return `<div class="rp-course" data-lib="${c.id}" style="${added ? 'opacity:.5;cursor:not-allowed' : ''}">
              <span class="checkbox ${selected.has(c.id) ? 'checked' : ''}">${icon('check', 11)}</span>
              <span class="nm">${esc(c.name)}</span>
              <span class="dur">${A.fmtMinutes(c.duration)}</span>
              ${added ? '<span class="badge badge-outline" style="font-size:9px;height:17px">已添加</span>' : ''}
            </div>`;
          };
          let html = '';
          if (own.length) html += `<div class="course-picker-group-title">本学科课程</div>${own.map(row).join('')}`;
          if (others.length) html += `<div class="course-picker-group-title">其他学科课程（跨学科补充）</div>${others.map(row).join('')}`;
          if (!html) html = U.emptyState('没有找到匹配的课程', '试试其他关键词');
          listHost.innerHTML = html;
          listHost.querySelectorAll('[data-lib]').forEach((rowEl) => rowEl.addEventListener('click', () => {
            const id = rowEl.dataset.lib;
            if (route.courseIds.includes(id)) return;
            if (selected.has(id)) selected.delete(id); else selected.add(id);
            drawList();
            addBtn.disabled = !selected.size;
            addBtn.textContent = selected.size ? `完成添加（${selected.size}）` : '完成添加';
          }));
        }
        drawList();
        el.querySelector('#libSearch').addEventListener('input', (e) => { search = e.target.value.trim(); drawList(); });
        addBtn.addEventListener('click', () => {
          const ids = [...selected];
          if (!ids.length) return;
          route.courseIds.push(...ids);
          toast(`已添加 ${ids.length} 门课程`, 'success');
          close();
          A.render();
        });
      }
    });
  }
})();
