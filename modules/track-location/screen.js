Hell.registerModule({
  id: 'track-location',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'تتبع وبث'));
    card.appendChild(Hell.el('p', 'muted', 'الخدمة بتبعت اللوكيشن لبوت تليجرام كل شوية، وبتسمع أوامر منه: /loc و /photo و /mic 10 و /stop.'));

    if (!N) {
      card.appendChild(Hell.el('p', 'err', 'الجزء ده محتاج نسخة أندرويد من التطبيق.'));
      root.appendChild(card);
      return;
    }

    var conn = Hell.store('conn', null);
    var data = (conn && conn.data) || {};
    if (conn && conn.channel === 'telegram' && data.token) {
      N.setBot(data.token, data.chatId || '');
      card.appendChild(Hell.el('p', 'muted', 'متظبط على البوت: ' + (data.botUsername || '—')));
    } else {
      card.appendChild(Hell.el('p', 'err', 'مفيش بوت متظبط. افتح تبويب ربط التطبيق واكتب كود الربط.'));
    }

    var perms = Hell.el('div', 'card');
    var permText = Hell.el('p', 'muted', '');
    function paintPerms() {
      var p = {};
      try { p = JSON.parse(N.permissionState()); } catch (e) {}
      permText.textContent = 'صلاحية الموقع: ' + (p.fine ? 'مفتوحة' : 'مقفولة') +
        ' | الموقع في الخلفية: ' + (p.background ? 'مفتوحة' : 'مقفولة') +
        ' | الإشعارات: ' + (p.notifications ? 'مفتوحة' : 'مقفولة');
      window.HellPermResult = function () { paintPerms(); };
    }
    paintPerms();
    perms.appendChild(permText);
    var b1 = Hell.el('button', 'btn ghost', 'افتح صلاحية الموقع');
    b1.onclick = function () { N.ask('location'); setTimeout(paintPerms, 1200); };
    var b2 = Hell.el('button', 'btn ghost', 'صلاحية الموقع دايمًا');
    b2.onclick = function () { N.ask('background'); setTimeout(paintPerms, 1200); };
    var b3 = Hell.el('button', 'btn ghost', 'افتح صلاحية الإشعارات');
    b3.onclick = function () { N.ask('notifications'); setTimeout(paintPerms, 1200); };
    perms.appendChild(b1);
    perms.appendChild(b2);
    perms.appendChild(b3);
    root.appendChild(perms);

    var proof = Hell.el('div', 'card');
    proof.appendChild(Hell.el('h2', 'h2', 'هل هو شغال فعلًا؟'));
    var fixLine = Hell.el('p', 'muted', '');
    var svcLine = Hell.el('p', 'muted', '');
    function paintProof() {
      svcLine.textContent = 'الخدمة: ' + (N.moduleServiceRunning('track') ? 'شغالة' : 'واقفة');
      var raw = N.getModuleConfig('last_fix');
      var f = null;
      try { f = raw ? JSON.parse(raw) : null; } catch (e) { f = null; }
      if (!f) {
        fixLine.textContent = 'مفيش قراءة موقع لسه. دوس "شغّل الخدمة" واستنى دقيقة.';
      } else {
        var mins = Math.max(0, Math.round((Date.now() - f.ts) / 60000));
        fixLine.textContent = 'آخر موقع: ' + f.lat.toFixed(5) + ' , ' + f.lon.toFixed(5) +
          ' (دقة ' + Math.round(f.accuracy) + ' متر) قبل ' + mins + ' دقيقة';
      }
    }
    paintProof();
    proof.appendChild(svcLine);
    proof.appendChild(fixLine);
    var refreshBtn = Hell.el('button', 'btn ghost', 'حدّث');
    refreshBtn.onclick = function () { paintProof(); };
    proof.appendChild(refreshBtn);
    root.appendChild(proof);

    var run = Hell.el('div', 'card');
    var state = Hell.el('p', 'muted', '');
    function paint() {
      state.textContent = N.moduleServiceRunning('track') ? 'الخدمة شغالة' : 'الخدمة واقفة';
    }
    var err = N.moduleStatus('track-location');
    if (err) state.textContent = 'الموديول ده حصل فيه خطأ: ' + err;
    paint();
    var start = Hell.el('button', 'btn big', 'شغّل الخدمة');
    start.onclick = function () {
      var ok = N.startModuleService('com.hellbuilder.app.modules.tracklocation.TrackService', 'track');
      Hell.toast(ok ? 'الخدمة اشتغلت' : 'مش قادر أشغل الخدمة');
      paint();
      paintProof();
    };
    var stop = Hell.el('button', 'btn ghost', 'وقّف الخدمة');
    stop.onclick = function () { N.stopModuleService('com.hellbuilder.app.modules.tracklocation.TrackService', 'track'); Hell.toast('اتوقفت'); paint(); paintProof(); };
    var test = Hell.el('button', 'btn ghost', 'ابعت رسالة تجربة على البوت');
    test.onclick = function () {
      var ok = N.sendTest('تم الربط من تطبيق امسك حرامي ✅');
      Hell.toast(ok ? 'اتبعتت' : 'مفيش بوت متظبط');
    };
    run.appendChild(state);
    run.appendChild(start);
    run.appendChild(stop);
    run.appendChild(test);
    root.appendChild(run);

    card.appendChild(Hell.el('p', 'muted', 'أندرويد بيسمح بالموقع في الخلفية بعد ما تختار "السماح دايماً" من إعدادات صلاحية الموقع.'));
    root.appendChild(card);
  }
});
