Hell.registerModule({
  id: 'remote-mic',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'المايك عن بعد'));
    card.appendChild(Hell.el('p', 'muted', 'أمر /mic 10 على البوت بيسجل ١٠ ثواني ويبعتها. محتاج صلاحية المايك والخدمة شغالة.'));

    if (!N) {
      card.appendChild(Hell.el('p', 'err', 'الجزء ده محتاج نسخة أندرويد من التطبيق.'));
      root.appendChild(card);
      return;
    }

    var err = N.moduleStatus('remote-mic');
    if (err) card.appendChild(Hell.el('p', 'err', 'الموديول ده حصل فيه خطأ: ' + err));
    var conn = Hell.store('conn', null);
    var data = (conn && conn.data) || {};
    if (conn && conn.channel === 'telegram' && data.token) N.setBot(data.token, data.chatId || '');

    var p = {};
    try { p = JSON.parse(N.permissionState()); } catch (e) {}
    card.appendChild(Hell.el('p', 'muted', 'صلاحية المايك: ' + (p.mic ? 'مفتوحة' : 'مقفولة')));

    var localLine = Hell.el('p', 'muted', '');
    function paintLocal() {
      var raw = N.getModuleConfig('last_mic');
      var v = null;
      try { v = raw ? JSON.parse(raw) : null; } catch (e) { v = null; }
      if (!v) { localLine.textContent = 'آخر تسجيل: لسه مفيش'; return; }
      var mins = Math.max(0, Math.round((Date.now() - v.ts) / 60000));
      localLine.textContent = 'آخر تسجيل: اتعمل قبل ' + mins + ' دقيقة' + (v.sent ? ' واتبعت على البوت' : ' بس مفيش بوت يبعته');
    }
    paintLocal();
    card.appendChild(localLine);
    var refreshLocal = Hell.el('button', 'btn ghost', 'حدّث الحالة');
    refreshLocal.onclick = function () { paintLocal(); };
    card.appendChild(refreshLocal);

    var prep = Hell.el('button', 'btn big', 'جهّز المايك');
    prep.onclick = function () {
      var ok = N.startModuleService('com.hellbuilder.app.modules.remotemic.MicService', 'mic');
      Hell.toast(ok ? 'المايك مجهز، دلوقتي /mic هيشتغل' : 'مش قادر أجهز المايك');
    };
    card.appendChild(prep);
    card.appendChild(Hell.el('p', 'muted', 'لازم تدوس الزرار ده والتطبيق مفتوح، وبعد كده تقدر تسجل من البوت في أي وقت.'));

    var ask = Hell.el('button', 'btn ghost', 'افتح صلاحية المايك');
    ask.onclick = function () { N.ask('mic'); };
    var test = Hell.el('button', 'btn', 'سجل ١٠ ثواني وابعت');
    test.onclick = function () {
      var ok = N.moduleServiceAction('com.hellbuilder.app.modules.remotemic.MicService', 'record', 'mic_seconds', 10);
      Hell.toast(ok ? 'التسجيل بدأ' : 'جهّز المايك الأول');
    };
    card.appendChild(ask);
    card.appendChild(test);
    card.appendChild(Hell.el('p', 'muted', 'أندرويد ١١+ بيمنع المايك لتطبيق في الخلفية إلا لو الخدمة شغالة ونوعها microphone، وده اللي الموديول بيعمله.'));
    root.appendChild(card);
  }
});
