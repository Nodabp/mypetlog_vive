'use strict';
document.querySelectorAll('.rail nav a').forEach(link => {
  if (link.pathname === location.pathname || (link.pathname === '/admin/board/list' && /^\/admin\/board\/(?:[0-9]+(?:\/edit)?|create)$/.test(location.pathname))) {
    link.setAttribute('aria-current', 'page');
  }
});
document.querySelectorAll('.pager-item.disabled a').forEach(link => {
  link.removeAttribute('href'); link.setAttribute('aria-disabled', 'true');
});
document.querySelectorAll('.pager-item.selected a').forEach(link => link.setAttribute('aria-current', 'page'));
