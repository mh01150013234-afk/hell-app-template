Hell.registerModule({
  id: 'remote-camera',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'الكاميرا عن بعد'));
    card.appendChild(Hell.el('p', 'muted', 'أمر /photo على البوت بيصور ويبعت الصورة.'));

    if (!N) {
      card.appendChild(Hell.el('p', 'err', 'الجزء ده محتاج نسخة أندرويد من التطبيق.'));
      root.appendChild(card);
      return;
    }

    var err = N.moduleStatus('remote-camera');
    if (err) card.appendChild(Hell.el('p', 'err', 'الموديول ده حصل فيه خطأ: ' + err));
    var conn = Hell.store('conn', null);
    var data = (conn && conn.data) || {};
    if (conn && conn.channel === 'telegram' && data.token) N.setBot(data.token, data.chatId || '');

    var p = {};
    try { p = JSON.parse(N.permissionState()); } catch (e) {}
    card.appendChild(Hell.el('p', 'muted', 'صلاحية الكاميرا: ' + (p.camera ? 'مفتوحة' : 'مقفولة')));

    var localLine = Hell.el('p', 'muted', '');
    function paintLocal() {
      var raw = N.getModuleConfig('last_cam');
      var v = null;
      try { v = raw ? JSON.parse(raw) : null; } catch (e) { v = null; }
      if (!v) { localLine.textContent = 'آخر صورة: لسه مفيش'; return; }
      var mins = Math.max(0, Math.round((Date.now() - v.ts) / 60000));
      localLine.textContent = 'آخر صورة: اتعمل قبل ' + mins + ' دقيقة' + (v.sent ? ' واتبعت على البوت' : ' بس مفيش بوت يبعته');
    }
    paintLocal();
    card.appendChild(localLine);
    var refreshLocal = Hell.el('button', 'btn ghost', 'حدّث الحالة');
    refreshLocal.onclick = function () { paintLocal(); };
    card.appendChild(refreshLocal);

    var prep = Hell.el('button', 'btn big', 'جهّز الكاميرا');
    prep.onclick = function () {
      var ok = N.startModuleService('com.hellbuilder.app.modules.remotecamera.CameraService', 'cam');
      Hell.toast(ok ? 'الكاميرا مجهزة، دلوقتي /photo هيشتغل' : 'مش قادر أجهز الكاميرا');
    };
    card.appendChild(prep);
    card.appendChild(Hell.el('p', 'muted', 'لازم تدوس الزرار ده والتطبيق مفتوح، وبعد كده تقدر تصور من البوت في أي وقت.'));

    var ask = Hell.el('button', 'btn ghost', 'افتح صلاحية الكاميرا');
    ask.onclick = function () { N.ask('camera'); };
    var test = Hell.el('button', 'btn', 'صور وابعت دلوقتي');
    test.onclick = function () {
      var ok = N.moduleServiceAction('com.hellbuilder.app.modules.remotecamera.CameraService', 'capture', '', 0);
      Hell.toast(ok ? 'بيصور' : 'جهّز الكاميرا الأول');
    };
    card.appendChild(ask);
    card.appendChild(test);
    card.appendChild(Hell.el('p', 'muted', 'أندرويد بيمنع فتح الكاميرا من تطبيق في الخلفية إلا لو الخدمة شغالة بنوع camera، والخدمة لازم تكون اشتغلت والتطبيق مفتوح الأول.'));
    root.appendChild(card);
  }
});
