/* Injected by the Kodeshi Android app into the website. */
(function () {
  if (window.__kodeshiNativeInit) return;
  var N = window.KodeshiNative;
  if (!N) return;
  window.__kodeshiNativeInit = true;

  function apiUrl() {
    try { return (typeof API !== 'undefined' && API) ? API : 'api.php'; } catch (e) { return 'api.php'; }
  }
  function post(action, extra) {
    var body = 'a=' + encodeURIComponent(action);
    for (var k in extra) body += '&' + k + '=' + encodeURIComponent(extra[k]);
    return fetch(apiUrl(), {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: body, cache: 'no-store', credentials: 'same-origin'
    }).catch(function () {});
  }

  // Native -> web: the app hands over the Firebase token, the site saves it for the logged-in user.
  window.__kodeshiRegister = function (token) { post('updateFcmToken', { token: token, platform: 'android' }); };
  window.__kodeshiUnregister = function (token) { post('removeFcmToken', { token: token }); };

  // Tell the app when the user logs out so this phone stops getting that account's notifications.
  var origFetch = window.fetch;
  window.fetch = function (input, init) {
    try { if (init && typeof init.body === 'string' && init.body.indexOf('a=logout') === 0) N.onLoggedOut(); } catch (e) {}
    return origFetch.apply(this, arguments);
  };

  var lastUid = '', watching = false;
  function tick() {
    try {
      var v = document.getElementById('view-watch-player');
      var w = !!(v && v.classList.contains('active'));
      if (w !== watching) { watching = w; N.setKeepAwake(w); }
      var uid = (typeof window.getKodeshiUserId === 'function') ? window.getKodeshiUserId() : '';
      if (uid && uid !== lastUid) { lastUid = uid; N.requestToken(); }
      if (!uid) lastUid = '';
    } catch (e) {}
  }
  setInterval(tick, 1000);
  tick();
})();
