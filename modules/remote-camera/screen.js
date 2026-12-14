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

    var ask = Hell.el('button', 'btn ghost', 'افتح صلاحية الكاميرا');
    ask.onclick = function () { N.ask('camera'); };
    var test = Hell.el('button', 'btn', 'صور وابعت دلوقتي');
    test.onclick = function () {
      if (!N.sendTest('بصور...')) { Hell.toast('مفيش بوت متظبط'); return; }
      var ok = N.startModuleService('com.hellbuilder.app.modules.remotecamera.CameraService', 'cam');
      Hell.toast(ok ? 'بيصور' : 'مش قادر أشغل الكاميرا');
    };
    card.appendChild(ask);
    card.appendChild(test);
    card.appendChild(Hell.el('p', 'muted', 'أندرويد بيمنع فتح الكاميرا من تطبيق في الخلفية إلا لو الخدمة شغالة بنوع camera، والخدمة لازم تكون اشتغلت والتطبيق مفتوح الأول.'));
    root.appendChild(card);
  }
});
