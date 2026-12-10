/* ============================================================
   云枢智学 · 学习路线
   ============================================================ */
(function () {
  'use strict';
  const P = window.Portal;
  const { icon, esc, toast, S, U } = P;
  const app = document.getElementById('app');

  function allRouteSubjects() {
    return [...DB.subjects, DB.otherSubject];
  }

  function learnedCount(route) {
    return route.courseIds.filter((id) => S.learned.includes(id)).length;
  }

  P.page('routes', function () {
    if (!P.requireLogin()) return;
    draw();
  });

  function draw() {
    const subjects = allRouteSubjects();
    let subject = subjects.find((s) => s.id === S.routeSubject) || subjects[0];
    const routes = DB.routesBySubject(subject.id);
    let route = routes.find((r) => r.id === S.routeId) || routes[0] || null;
    if (route) S.routeId = route.id;

    const content = P.pageHead('学习路线', '跟着路线，系统学完一个方向', '每门课程都可跳转 B 站学习，学完记得标记进度，让成长看得见。') + `
    <div class="page-body"><div class="container">
      <div class="subject-cards">
        ${subjects.map((s) => {
          const count = DB.routesBySubject(s.id).length;
          return `<button class="subject-card ${s.id === subject.id ? 'active' : ''} ${count === 0 ? 'disabled' : ''}" data-rs="${s.id}">
            ${s.id === subject.id ? `<span class="sc-check">${icon('check', 10)}</span>` : ''}
            <span class="sc-ico">${s.icon}</span>
            <div class="sc-name">${s.name}</div>
            <div class="sc-count">${icon('route', 11)} ${count} 条路线</div>
          </button>`;
        }).join('')}
      </div>
      <div id="routeArea"></div>
    </div></div>`;

    P.mount(content, 'routes');
    app.querySelectorAll('[data-rs]').forEach((b) => b.addEventListener('click', () => {
      if (S.routeSubject === b.dataset.rs) return;
      S.routeSubject = b.dataset.rs;
      const map = U.store.get('route_map', {});
      const rs = DB.routesBySubject(S.routeSubject);
      S.routeId = map[S.routeSubject] || (rs[0] && rs[0].id);
      draw();
    }));

    const area = document.getElementById('routeArea');
    if (!subject || !routes.length) {
      area.innerHTML = `<div class="card route-empty">${U.emptyState('该学科暂无学习路线', '可以先选择其他学科，或稍后再来看看')}</div>`;
      return;
    }

    const done = learnedCount(route);
    const total = route.courseIds.length;
    const pct = total ? Math.round(done / total * 100) : 0;
    const courses = route.courseIds.map(DB.courseById).filter(Boolean);
    const totalMinutes = courses.reduce((s, c) => s + c.duration, 0);

    area.innerHTML = `
      ${routes.length > 1 ? `<div class="route-tabs">
        ${routes.map((r) => {
          const d = learnedCount(r), t = r.courseIds.length;
          return `<button class="route-tab ${r.id === route.id ? 'active' : ''}" data-route="${r.id}">
            <span class="rt-name">${esc(r.name)}</span>
            <span class="rt-prog">${d}/${t} 门 · ${t ? Math.round(d / t * 100) : 0}%</span>
          </button>`;
        }).join('')}
      </div>` : ''}
      <div class="route-head">
        <div class="rh-inner">
          <div class="rh-top">
            <div class="grow">
              <h2>${esc(route.name)}</h2>
              <div class="rh-aud">${icon('user', 13)} 适合人群：${esc(route.audience)}</div>
              <p class="rh-desc">${esc(route.desc)}</p>
            </div>
            <div class="rh-meta">
              <div class="rm"><b>${total}</b><span>门课程</span></div>
              <div class="rm"><b>${Math.round(totalMinutes / 60 * 10) / 10}</b><span>总计时长（小时）</span></div>
              <div class="rm"><b>${done}</b><span>已学完</span></div>
            </div>
          </div>
          <div class="rh-progress">
            <span class="rp-txt">学习进度 <b>${done} / ${total}</b> · ${pct}%</span>
            <div class="progress"><span style="width:${pct}%"></span></div>
            <span class="rp-txt">${pct === 100 ? '已全部学完 🎉' : '按列表顺序学习'}</span>
          </div>
        </div>
      </div>
      ${courses.length ? `<div class="course-list">
        ${courses.map((c, i) => {
          const isDone = S.learned.includes(c.id);
          return `<div class="course-item ${isDone ? 'done' : ''}">
            <span class="ci-no">${isDone ? icon('check', 13) : i + 1}</span>
            <div class="course-cover" style="background:${DB.coverMap[c.cover] || 'linear-gradient(135deg,#4f46e5,#7c3aed)'}">
              ${DB.coverEmoji[c.cover] || '🎬'}
              <span class="cv-play">${icon('play', 10)}</span>
            </div>
            <div class="ci-main">
              <div class="ci-title">${esc(c.name)}</div>
              <div class="ci-meta">
                <span>${icon('clock', 11)} ${P.durationText(c.duration)}</span>
                <span>${icon('book', 11)} ${c.primarySubject}</span>
              </div>
            </div>
            <div class="ci-actions">
              <a class="btn btn-ghost btn-sm" href="${esc(c.url)}" target="_blank" rel="noopener">${icon('external', 13)} ${c.source === 'B站' ? '去 B 站学习' : '查看课程'}</a>
              ${isDone
                ? `<span class="done-tag">${icon('check', 14)} 已学完</span>`
                : `<button class="btn btn-primary btn-sm" data-learn="${c.id}">${icon('check', 13)} 标记已学完</button>`}
            </div>
          </div>`;
        }).join('')}
      </div>` : `<div class="card route-empty">${U.emptyState('课程筹备中，敬请期待', '路线课程正在整理中')}</div>`}
    `;

    area.querySelectorAll('[data-route]').forEach((b) => b.addEventListener('click', () => {
      S.routeId = b.dataset.route;
      const map = U.store.get('route_map', {});
      map[S.routeSubject] = S.routeId;
      U.store.set('route_map', map);
      U.store.set('last_route', S.routeId);
      draw();
    }));

    area.querySelectorAll('[data-learn]').forEach((b) => b.addEventListener('click', () => {
      const cid = b.dataset.learn;
      if (S.learned.includes(cid)) return;
      S.learned.push(cid);
      U.store.set('learned_courses', S.learned);
      const map = U.store.get('route_map', {});
      map[S.routeSubject] = S.routeId;
      U.store.set('route_map', map);
      U.store.set('last_route', S.routeId);
      const course = DB.courseById(cid);
      toast(`已标记《${course ? course.name : '课程'}》为学完`, 'success');
      draw();
    }));
  }
})();
