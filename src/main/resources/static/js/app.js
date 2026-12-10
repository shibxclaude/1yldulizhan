// Small progressive enhancements. Every page works without this file.
(function () {
  'use strict';

  // Product gallery: thumbnails swap the mounted plate.
  document.querySelectorAll('[data-gallery]').forEach(function (gallery) {
    var main = gallery.querySelector('[data-gallery-main]');
    if (!main) return;
    gallery.querySelectorAll('[data-src]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        main.src = btn.getAttribute('data-src');
        main.alt = btn.getAttribute('data-alt') || main.alt;
        gallery.querySelectorAll('[data-src]').forEach(function (b) {
          b.setAttribute('aria-current', b === btn ? 'true' : 'false');
        });
      });
    });
  });

  // Quantity steppers: − / + around a number input.
  document.querySelectorAll('[data-stepper]').forEach(function (stepper) {
    var input = stepper.querySelector('input');
    stepper.querySelectorAll('[data-step]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var min = parseInt(input.min || '0', 10);
        var max = parseInt(input.max || '99', 10);
        var next = (parseInt(input.value, 10) || 0) + parseInt(btn.getAttribute('data-step'), 10);
        input.value = Math.min(max, Math.max(min, next));
        input.dispatchEvent(new Event('change', { bubbles: true }));
      });
    });
  });

  // Submit buttons: block double submits and show progress.
  document.querySelectorAll('form').forEach(function (form) {
    form.addEventListener('submit', function (e) {
      if (form.dataset.submitting === '1') { e.preventDefault(); return; }
      if (e.defaultPrevented) return;
      form.dataset.submitting = '1';
      var btn = e.submitter || form.querySelector('button[type="submit"]');
      if (btn && btn.dataset.busy) {
        btn.setAttribute('aria-busy', 'true');
        btn.textContent = btn.dataset.busy;
      }
      // Re-enable if the browser restores the page from history.
      window.addEventListener('pageshow', function () { form.dataset.submitting = ''; }, { once: true });
    });
  });

  // Confirmations declared in markup: data-confirm="Cancel this order?"
  document.querySelectorAll('[data-confirm]').forEach(function (el) {
    var evt = el.tagName === 'FORM' ? 'submit' : 'click';
    el.addEventListener(evt, function (e) {
      if (!window.confirm(el.getAttribute('data-confirm'))) {
        e.preventDefault();
        e.stopImmediatePropagation();
      }
    }, true);
  });

  // <select data-autosubmit> submits its form on change (no inline handlers: the CSP blocks them).
  // data-confirm-change="Change to {value}?" asks first; {value} is the chosen option's text.
  document.querySelectorAll('select[data-autosubmit]').forEach(function (sel) {
    sel.addEventListener('change', function () {
      var question = sel.getAttribute('data-confirm-change');
      if (question && !window.confirm(question.replace('{value}', sel.options[sel.selectedIndex].text))) {
        sel.form.reset();
        return;
      }
      sel.form.submit();
    });
  });

  // Warn before leaving a form with unsaved edits: <form data-dirty-guard>
  var dirty = false;
  document.querySelectorAll('form[data-dirty-guard]').forEach(function (form) {
    form.addEventListener('input', function () { dirty = true; });
    form.addEventListener('submit', function () { dirty = false; });
  });
  window.addEventListener('beforeunload', function (e) {
    if (dirty) { e.preventDefault(); e.returnValue = ''; }
  });

  // After a failed submit, move focus to the first invalid field.
  var firstInvalid = document.querySelector('[aria-invalid="true"]');
  if (firstInvalid) firstInvalid.focus();

  // Cookie notice: dismiss in place. Without JS the GET form sets the same cookie server-side and comes back.
  document.querySelectorAll('[data-cookie-note] form').forEach(function (form) {
    form.addEventListener('submit', function (e) {
      e.preventDefault();
      document.cookie = 'cookie_notice=dismissed; Max-Age=31536000; Path=/; SameSite=Lax' +
        (location.protocol === 'https:' ? '; Secure' : '');
      var main = document.getElementById('main');
      form.closest('[data-cookie-note]').remove();
      if (main) { main.setAttribute('tabindex', '-1'); main.focus({ preventScroll: true }); }
    });
  });

  // Close the mobile search panel with Escape.
  document.addEventListener('keydown', function (e) {
    if (e.key !== 'Escape') return;
    document.querySelectorAll('details.search-pop[open]').forEach(function (d) {
      d.removeAttribute('open');
      d.querySelector('summary').focus();
    });
  });
})();
