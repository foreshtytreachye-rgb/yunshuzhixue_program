/* ============================================================
   云枢智学 · 原型通用交互工具
   ============================================================ */
(function (global) {
  'use strict';

  /* ---------- 图标 ---------- */
  const ICONS = {
    home: '<path d="M3 10.5 12 3l9 7.5"/><path d="M5 9.5V21h14V9.5"/><path d="M9 21v-6h6v6"/>',
    route: '<circle cx="6" cy="19" r="2"/><circle cx="18" cy="5" r="2"/><path d="M8 19h7a4 4 0 0 0 0-8H9a4 4 0 0 1 0-8h7"/>',
    book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>',
    mic: '<rect x="9" y="2" width="6" height="12" rx="3"/><path d="M5 10a7 7 0 0 0 14 0"/><path d="M12 17v5"/><path d="M8 22h8"/>',
    user: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
    users: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 21a6.5 6.5 0 0 1 13 0"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7"/><path d="M17.5 14.5A6.5 6.5 0 0 1 22 21"/>',
    chevronDown: '<path d="m6 9 6 6 6-6"/>',
    chevronUp: '<path d="m18 15-6-6-6 6"/>',
    chevronLeft: '<path d="m15 18-6-6 6-6"/>',
    chevronRight: '<path d="m9 18 6-6-6-6"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
    play: '<path d="M7 4.5v15l13-7.5z"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    check: '<path d="m4 12.5 5 5L20 6.5"/>',
    checkCircle: '<circle cx="12" cy="12" r="9"/><path d="m8 12 3 3 5-6"/>',
    x: '<path d="M6 6l12 12M18 6 6 18"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    minus: '<path d="M5 12h14"/>',
    edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',
    trash: '<path d="M3 6h18"/><path d="M8 6V4h8v2"/><path d="M19 6l-1 15H6L5 6"/><path d="M10 11v6M14 11v6"/>',
    settings: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .34 1.88l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06A1.7 1.7 0 0 0 15 19.4a1.7 1.7 0 0 0-1 1.55V21a2 2 0 1 1-4 0v-.09A1.7 1.7 0 0 0 9 19.4a1.7 1.7 0 0 0-1.88.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.6 15a1.7 1.7 0 0 0-1.55-1H3a2 2 0 1 1 0-4h.09A1.7 1.7 0 0 0 4.6 9a1.7 1.7 0 0 0-.34-1.88l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.7 1.7 0 0 0 9 4.6a1.7 1.7 0 0 0 1-1.55V3a2 2 0 1 1 4 0v.09A1.7 1.7 0 0 0 15 4.6a1.7 1.7 0 0 0 1.88-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.7 1.7 0 0 0 19.4 9a1.7 1.7 0 0 0 1.55 1H21a2 2 0 1 1 0 4h-.09a1.7 1.7 0 0 0-1.51 1z"/>',
    grid: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
    file: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/><path d="M8 13h8M8 17h5"/>',
    shield: '<path d="M12 2 4 5.5V11c0 5 3.5 9 8 11 4.5-2 8-6 8-11V5.5z"/><path d="m9 12 2 2 4-4"/>',
    activity: '<path d="M3 12h4l3 8 4-16 3 8h4"/>',
    bell: '<path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9"/><path d="M10 21h4"/>',
    logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><path d="m16 17 5-5-5-5"/><path d="M21 12H9"/>',
    arrowRight: '<path d="M5 12h14"/><path d="m13 6 6 6-6 6"/>',
    arrowLeft: '<path d="M19 12H5"/><path d="m11 18-6-6 6-6"/>',
    arrowUp: '<path d="M12 19V5"/><path d="m6 11 6-6 6 6"/>',
    arrowDown: '<path d="M12 5v14"/><path d="m18 13-6 6-6-6"/>',
    refresh: '<path d="M3 12a9 9 0 0 1 15-6.7L21 8"/><path d="M21 3v5h-5"/><path d="M21 12a9 9 0 0 1-15 6.7L3 16"/><path d="M3 21v-5h5"/>',
    upload: '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m7 9 5-5 5 5"/><path d="M12 4v12"/>',
    download: '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m7 10 5 5 5-5"/><path d="M12 15V3"/>',
    filter: '<path d="M3 5h18l-7 8v6l-4 2v-8z"/>',
    eye: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
    star: '<path d="m12 3 2.7 5.6 6.3.9-4.5 4.3 1 6.2-5.5-2.9-5.5 2.9 1-6.2L3 9.5l6.3-.9z"/>',
    chart: '<path d="M3 3v18h18"/><path d="M7 15v3M12 10v8M17 6v12"/>',
    target: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1.5"/>',
    sparkles: '<path d="m12 3 1.8 4.7L18.5 9.5l-4.7 1.8L12 16l-1.8-4.7L5.5 9.5l4.7-1.8z"/><path d="M19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9z"/>',
    volume: '<path d="M11 5 6 9H2v6h4l5 4z"/><path d="M15.5 8.5a5 5 0 0 1 0 7"/><path d="M19 5a9 9 0 0 1 0 14"/>',
    volumeOff: '<path d="M11 5 6 9H2v6h4l5 4z"/><path d="m16 9 6 6M22 9l-6 6"/>',
    send: '<path d="m22 2-7 20-4-9-9-4z"/><path d="M22 2 11 13"/>',
    menu: '<path d="M3 6h18M3 12h18M3 18h18"/>',
    more: '<circle cx="5" cy="12" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="19" cy="12" r="1.5"/>',
    alert: '<path d="M10.3 3.7 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.7a2 2 0 0 0-3.4 0z"/><path d="M12 9v4"/><path d="M12 17h.01"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><path d="M12 8h.01"/>',
    lock: '<rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/>',
    mail: '<rect x="2" y="4" width="20" height="16" rx="2"/><path d="m2 7 10 6 10-6"/>',
    phone: '<path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 1.9.7 2.8a2 2 0 0 1-.5 2.1L8 9.9a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.5c.9.3 1.8.6 2.8.7a2 2 0 0 1 1.8 2.1z"/>',
    code: '<path d="m16 18 6-6-6-6"/><path d="m8 6-6 6 6 6"/>',
    graduation: '<path d="M22 10 12 5 2 10l10 5 10-5z"/><path d="M6 12v5c0 1.7 2.7 3 6 3s6-1.3 6-3v-5"/>',
    copy: '<rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',
    external: '<path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><path d="M15 3h6v6"/><path d="M10 14 21 3"/>',
    folder: '<path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/>',
    list: '<path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/>',
    layers: '<path d="m12 2 9 5-9 5-9-5 9-5z"/><path d="m3 12 9 5 9-5"/><path d="m3 17 9 5 9-5"/>',
    zap: '<path d="M13 2 3 14h7l-1 8 11-13h-7z"/>',
    award: '<circle cx="12" cy="8" r="6"/><path d="m8.2 13.4-1.7 8L12 19l5.5 2.4-1.7-8"/>',
    calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18"/>',
    pie: '<path d="M21.2 15.9A10 10 0 1 1 8 2.8"/><path d="M22 12A10 10 0 0 0 12 2v10z"/>',
    fire: '<path d="M12 2s5 5 5 10a5 5 0 0 1-10 0c0-2 .8-3.5 2-5 0 3 3 4 3 4s1-4 0-9z"/><path d="M12 22a7 7 0 0 0 7-7c0-3-1.5-5.5-3-7"/>',
    trophy: '<path d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0z"/><path d="M7 6H4v2a3 3 0 0 0 3 3M17 6h3v2a3 3 0 0 1-3 3"/>',
    flag: '<path d="M4 22V4"/><path d="M4 4h11l-1.5 3.5L15 11H4"/><path d="M4 15h13l-1.5 3.5L17 22H4"/>',
    message: '<path d="M21 11.5a8.4 8.4 0 0 1-9 8.4 9.9 9.9 0 0 1-3.8-.7L3 21l1.7-4.6A8.4 8.4 0 0 1 12 3a8.4 8.4 0 0 1 9 8.5z"/>',
    folderOpen: '<path d="M6 20h13a2 2 0 0 0 1.9-1.4l2-6A2 2 0 0 0 21 10H9a2 2 0 0 0-1.9 1.4L5 18"/><path d="M2 18V5a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v2"/>',
    eyeOff: '<path d="M3 3l18 18"/><path d="M10.6 6.1A10.8 10.8 0 0 1 12 6c6.5 0 10 6 10 6a17 17 0 0 1-2 2.6"/><path d="M6.6 6.6A17 17 0 0 0 2 12s3.5 6 10 6a10 10 0 0 0 4.4-1"/><path d="M9.9 9.9a3 3 0 0 0 4.2 4.2"/>'
  };

  function icon(name, size = 18, cls = '') {
    const body = ICONS[name] || ICONS.info;
    return `<svg class="${cls}" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${body}</svg>`;
  }

  /* ---------- 基础工具 ---------- */
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const uid = (p = 'id') => p + '_' + Math.random().toString(36).slice(2, 9);
  const pad = (n) => String(n).padStart(2, '0');
  const fmtTime = (sec) => `${pad(Math.floor(sec / 3600))}:${pad(Math.floor(sec % 3600 / 60))}:${pad(sec % 60)}`;
  const clamp = (n, a, b) => Math.min(b, Math.max(a, n));
  const debounce = (fn, ms = 260) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };
  const shake = (el) => { el && el.animate([{ transform: 'translateX(0)' }, { transform: 'translateX(-5px)' }, { transform: 'translateX(5px)' }, { transform: 'translateX(0)' }], { duration: 260 }); };

  const store = {
    get(key, fallback) {
      try { const v = localStorage.getItem('ys_' + key); return v == null ? fallback : JSON.parse(v); }
      catch (e) { return fallback; }
    },
    set(key, val) { try { localStorage.setItem('ys_' + key, JSON.stringify(val)); } catch (e) {} },
    del(key) { try { localStorage.removeItem('ys_' + key); } catch (e) {} }
  };

  /* ---------- Toast ---------- */
  function toast(msg, type = 'success', ms = 2600) {
    let root = document.getElementById('toast-root');
    if (!root) { root = document.createElement('div'); root.id = 'toast-root'; document.body.appendChild(root); }
    const icons = { success: 'check', error: 'x', warning: 'alert', info: 'info' };
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    el.innerHTML = `<span class="ico">${icon(icons[type] || 'info', 13)}</span><span>${esc(msg)}</span>`;
    root.appendChild(el);
    setTimeout(() => { el.classList.add('out'); setTimeout(() => el.remove(), 240); }, ms);
  }

  /* ---------- 弹窗 ---------- */
  let openLayers = 0;
  function lockScroll() { openLayers++; document.body.style.overflow = 'hidden'; }
  function unlockScroll() { openLayers = Math.max(0, openLayers - 1); if (!openLayers) document.body.style.overflow = ''; }

  function openModal(opts) {
    const { title = '', desc = '', body = '', footer = '', size = '', onMount, onClose, closable = true, headless = false } = opts;
    const overlay = document.createElement('div');
    overlay.className = 'overlay';
    overlay.innerHTML = `
      <div class="modal ${size}" role="dialog" aria-modal="true" ${title ? `aria-label="${esc(title)}"` : ''}>
        ${headless ? '' : `<div class="modal-head">
          <div><div class="title">${title}</div>${desc ? `<div class="desc">${desc}</div>` : ''}</div>
          ${closable ? `<button class="modal-close" data-close aria-label="关闭">${icon('x', 18)}</button>` : ''}
        </div>`}
        <div class="modal-body">${body}</div>
        ${footer ? `<div class="modal-foot">${footer}</div>` : ''}
      </div>`;
    document.body.appendChild(overlay);
    lockScroll();

    function close() {
      if (!overlay.isConnected) return;
      overlay.remove();
      unlockScroll();
      document.removeEventListener('keydown', onKey);
      onClose && onClose();
    }
    function onKey(e) { if (e.key === 'Escape' && closable && !overlay.dataset.busy) close(); }
    overlay.addEventListener('mousedown', (e) => { if (e.target === overlay && closable) close(); });
    overlay.querySelectorAll('[data-close]').forEach((b) => b.addEventListener('click', close));
    document.addEventListener('keydown', onKey);
    onMount && onMount(overlay, close);
    const first = overlay.querySelector('input:not([type=hidden]), textarea, select');
    if (first) setTimeout(() => first.focus(), 60);
    return { el: overlay, close };
  }

  function confirmDialog(opts) {
    const {
      title = '确认操作', message = '', tone = 'danger', confirmText = '确认', cancelText = '取消',
      detail = '', requireText = null
    } = typeof opts === 'string' ? { message: opts } : opts;
    return new Promise((resolve) => {
      let settled = false;
      const m = openModal({
        title: '',
        size: 'modal-sm',
        body: `
          <div style="padding:4px 2px 2px">
            <div class="confirm-ico ${tone}" style="width:48px;height:48px;border-radius:14px;display:grid;place-items:center;margin-bottom:16px;background:${tone === 'danger' ? 'var(--danger-soft)' : 'var(--warning-soft)'};color:${tone === 'danger' ? 'var(--danger)' : 'var(--warning)'}">
              ${icon(tone === 'danger' ? 'alert' : 'info', 23)}
            </div>
            <div class="h3" style="margin-bottom:6px">${esc(title)}</div>
            <div class="text-2" style="font-size:13.5px;line-height:1.7">${message}</div>
            ${detail ? `<div class="tip" style="margin-top:14px">${icon('info', 15)}<span>${detail}</span></div>` : ''}
            ${requireText ? `<div class="field" style="margin:16px 0 0"><label>请输入 <b class="mono">${esc(requireText)}</b> 以确认</label><input class="input" data-confirm-text placeholder="${esc(requireText)}"></div>` : ''}
          </div>`,
        footer: `<button class="btn btn-ghost" data-cancel>${esc(cancelText)}</button>
                 <button class="btn ${tone === 'danger' ? 'btn-danger' : 'btn-primary'}" data-ok ${requireText ? 'disabled' : ''}>${esc(confirmText)}</button>`,
        onMount(el, close) {
          const ok = el.querySelector('[data-ok]');
          const cancel = el.querySelector('[data-cancel]');
          const input = el.querySelector('[data-confirm-text]');
          if (input) input.addEventListener('input', () => { ok.disabled = input.value.trim() !== requireText; });
          cancel.addEventListener('click', () => { settled = true; close(); resolve(false); });
          ok.addEventListener('click', () => { settled = true; close(); resolve(true); });
          el.querySelector('.overlay, .modal')?.addEventListener('mousedown', (e) => e.stopPropagation());
        },
        onClose() { if (!settled) resolve(false); }
      });
      m.el.querySelector('.modal').addEventListener('mousedown', (e) => e.stopPropagation());
      // 点击遮罩关闭视为取消
      m.el.addEventListener('mousedown', (e) => { if (e.target === m.el) { settled = true; resolve(false); } });
    });
  }

  function openDrawer(opts) {
    const { title = '', desc = '', body = '', footer = '', wide = false, onMount } = opts;
    const wrap = document.createElement('div');
    wrap.innerHTML = `<div class="drawer-overlay"></div><aside class="drawer ${wide ? 'wide' : ''}" role="dialog" aria-modal="true">
      <div class="drawer-head"><div><div class="h3">${title}</div>${desc ? `<div class="text-3 small" style="margin-top:3px">${desc}</div>` : ''}</div>
      <button class="modal-close" data-close aria-label="关闭">${icon('x', 18)}</button></div>
      <div class="drawer-body">${body}</div>
      ${footer ? `<div class="drawer-foot">${footer}</div>` : ''}
    </aside>`;
    const ov = wrap.querySelector('.drawer-overlay');
    const drawer = wrap.querySelector('.drawer');
    document.body.appendChild(wrap);
    lockScroll();
    function close() {
      if (!wrap.isConnected) return;
      wrap.remove(); unlockScroll(); document.removeEventListener('keydown', onKey);
    }
    function onKey(e) { if (e.key === 'Escape') close(); }
    document.addEventListener('keydown', onKey);
    ov.addEventListener('click', close);
    drawer.querySelector('[data-close]').addEventListener('click', close);
    onMount && onMount(drawer, close);
    return { el: drawer, close };
  }

  /* ---------- 通用小组件 ---------- */
  function avatar(name, size = 36, color) {
    const ch = String(name || '学').trim().slice(0, 1);
    const style = color ? `background:${color};` : '';
    return `<span class="avatar" style="${style}width:${size}px;height:${size}px;font-size:${Math.max(11, size * .38)}px">${esc(ch)}</span>`;
  }
  const gradients = ['linear-gradient(135deg,#6366f1,#8b5cf6)', 'linear-gradient(135deg,#0ea5e9,#06b6d4)', 'linear-gradient(135deg,#f59e0b,#f97316)', 'linear-gradient(135deg,#10b981,#14b8a6)', 'linear-gradient(135deg,#ec4899,#f43f5e)'];
  function colorAvatar(name, size = 36) {
    let h = 0; for (const c of String(name)) h = (h * 31 + c.charCodeAt(0)) >>> 0;
    return avatar(name, size, gradients[h % gradients.length]);
  }
  function scoreColor(n) { return n >= 8 ? 'var(--success)' : n >= 6 ? 'var(--warning)' : 'var(--danger)'; }
  function scoreClass(n) { return n >= 8 ? 'success' : n >= 6 ? 'warning' : 'danger'; }
  function levelBadge(level) {
    const map = { 简单: 'success', 中等: 'warning', 困难: 'danger' };
    return `<span class="badge badge-${map[level] || 'info'}">${esc(level)}</span>`;
  }
  function typeBadge(type) {
    const map = { 单选: 'primary', 多选: 'info', 判断: 'warning', 简答: 'success' };
    return `<span class="badge badge-${map[type] || 'info'}">${esc(type)}</span>`;
  }

  function emptyState(text, sub = '', action = '') {
    return `<div class="empty"><div class="emoji">🗂️</div><div class="et">${esc(text)}</div>${sub ? `<div class="es">${esc(sub)}</div>` : ''}${action}</div>`;
  }

  function pager(total, page, size, onChange) {
    const pages = Math.max(1, Math.ceil(total / size));
    const cur = clamp(page, 1, pages);
    let nums = [];
    for (let i = 1; i <= pages; i++) {
      if (i === 1 || i === pages || Math.abs(i - cur) <= 1) nums.push(i);
      else if (nums[nums.length - 1] !== '...') nums.push('...');
    }
    const el = document.createElement('div');
    el.className = 'pager';
    el.innerHTML = `
      <button data-p="${cur - 1}" ${cur === 1 ? 'disabled' : ''}>${icon('chevronLeft', 15)}</button>
      ${nums.map((n) => n === '...' ? `<span class="text-3" style="padding:0 4px">…</span>` : `<button data-p="${n}" class="${n === cur ? 'active' : ''}">${n}</button>`).join('')}
      <button data-p="${cur + 1}" ${cur === pages ? 'disabled' : ''}>${icon('chevronRight', 15)}</button>`;
    el.addEventListener('click', (e) => {
      const b = e.target.closest('[data-p]');
      if (!b || b.disabled) return;
      const p = +b.dataset.p;
      if (p >= 1 && p <= pages && p !== cur) onChange(p);
    });
    return el;
  }

  /* 用已挂载容器渲染分页 */
  function mountPager(host, total, page, size, onChange) {
    if (!host) return;
    host.innerHTML = '';
    if (!total) return;
    host.appendChild(pager(total, page, size, onChange));
  }

  function downloadFile(filename, content, mime = 'text/plain;charset=utf-8') {
    const blob = new Blob(['﻿' + content], { type: mime });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1500);
  }

  /* 环形进度 SVG */
  function ring(percent, size = 150, stroke = 12, color = 'var(--primary)', track = '#eef1f6', label = '') {
    const r = (size - stroke) / 2;
    const c = 2 * Math.PI * r;
    const off = c * (1 - clamp(percent, 0, 100) / 100);
    return `<div style="position:relative;width:${size}px;height:${size}px">
      <svg width="${size}" height="${size}" viewBox="0 0 ${size} ${size}" style="transform:rotate(-90deg)">
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="${track}" stroke-width="${stroke}"/>
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="${color}" stroke-width="${stroke}" stroke-linecap="round"
          stroke-dasharray="${c}" stroke-dashoffset="${c}" style="transition:stroke-dashoffset 1s cubic-bezier(.22,1,.36,1)" data-ring="${off}"/>
      </svg>
      <div style="position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center">${label}</div>
    </div>`;
  }
  function animateRings(root) {
    requestAnimationFrame(() => {
      (root || document).querySelectorAll('[data-ring]').forEach((c) => { c.style.strokeDashoffset = c.dataset.ring; });
    });
  }

  /* 数字递增 */
  function countUp(el, target, dur = 1200, suffix = '') {
    if (!el) return;
    const start = performance.now();
    const isFloat = String(target).includes('.');
    function tick(t) {
      const p = clamp((t - start) / dur, 0, 1);
      const e = 1 - Math.pow(1 - p, 3);
      const v = target * e;
      el.textContent = (isFloat ? v.toFixed(1) : Math.round(v).toLocaleString('zh-CN')) + suffix;
      if (p < 1) requestAnimationFrame(tick);
    }
    requestAnimationFrame(tick);
  }

  global.UI = {
    icon, $, $$, esc, uid, pad, fmtTime, clamp, debounce, store, toast,
    openModal, confirmDialog, openDrawer, avatar, colorAvatar, scoreColor, scoreClass,
    levelBadge, typeBadge, emptyState, pager, mountPager, downloadFile, ring, animateRings, countUp, shake
  };
})(window);
