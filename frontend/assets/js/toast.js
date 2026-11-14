/**
 * FinLogix — Animated Toaster Notification System
 * Self-dismissing 5-second animated toasts with manual close and hover-pause.
 */
(function() {
  'use strict';

  function getToastContainer() {
    let container = document.querySelector('.toast-container');
    if (!container) {
      container = document.createElement('div');
      container.className = 'toast-container';
      document.body.appendChild(container);
    }
    return container;
  }

  const TITLE_MAP = {
    success: '✓ Operation Successful',
    error: '⚠ Validation Error',
    warn: '⚡ Attention Required',
    info: 'ℹ System Notification'
  };

  window.showToast = function(message, type = 'success', duration = 5000, title = null) {
    const container = getToastContainer();
    const toast = document.createElement('div');
    const toastType = ['success', 'error', 'warn', 'info'].includes(type) ? type : 'info';
    toast.className = `toast toast-${toastType}`;

    const toastTitle = title || TITLE_MAP[toastType];

    toast.innerHTML = `
      <div class="toast-content">
        <span class="toast-title">${toastTitle}</span>
        <span class="toast-message">${message}</span>
      </div>
      <button class="toast-close" type="button" aria-label="Dismiss notification">&times;</button>
      <div class="toast-progress"></div>
    `;

    container.appendChild(toast);

    // Trigger smooth slide-in
    requestAnimationFrame(() => {
      toast.classList.add('show');
    });

    const progressBar = toast.querySelector('.toast-progress');
    const closeBtn = toast.querySelector('.toast-close');

    let startTime = Date.now();
    let remaining = duration;
    let timerId = null;
    let progressAnimId = null;

    function updateProgress() {
      const elapsed = Date.now() - startTime;
      const pct = Math.max(0, 100 - (elapsed / duration) * 100);
      if (progressBar) {
        progressBar.style.width = pct + '%';
      }
      if (elapsed < duration) {
        progressAnimId = requestAnimationFrame(updateProgress);
      }
    }

    function startTimer() {
      startTime = Date.now() - (duration - remaining);
      progressAnimId = requestAnimationFrame(updateProgress);
      timerId = setTimeout(() => {
        dismiss();
      }, remaining);
    }

    function pauseTimer() {
      clearTimeout(timerId);
      cancelAnimationFrame(progressAnimId);
      const elapsed = Date.now() - startTime;
      remaining = Math.max(0, duration - elapsed);
    }

    function dismiss() {
      clearTimeout(timerId);
      cancelAnimationFrame(progressAnimId);
      toast.classList.remove('show');
      toast.classList.add('hide');
      setTimeout(() => {
        if (toast.parentNode) {
          toast.parentNode.removeChild(toast);
        }
      }, 350);
    }

    closeBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      dismiss();
    });

    toast.addEventListener('mouseenter', pauseTimer);
    toast.addEventListener('mouseleave', () => {
      if (remaining > 0) {
        startTimer();
      } else {
        dismiss();
      }
    });

    startTimer();
  };
})();
