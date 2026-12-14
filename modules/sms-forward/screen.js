Hell.registerModule({
  id: 'sms-forward',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'تحويل الرسايل'));
    card.appendChild(Hell.el('p', 'muted', 'كل رسالة SMS توصل على الموبايل تتبعت على البوت زي ما هي، وآخر ٢٠ رسالة بتتحفظ هنا كنسخة.'));

    if (!N) {
      card.appendChild(Hell.el('p', 'err', 'الجزء ده محتاج نسخة أندرويد من التطبيق.'));
      root.appendChild(card);
      return;
    }

    var state = Hell.el('p', 'muted', '');
    var permLine = Hell.el('p', 'muted', '');

    function paint() {
      var st = {};
      try { st = JSON.parse(N.permissionState()); } catch (e) {}
      var on = N.prefGet('sms_on') !== 'false';
      state.textContent = on ? 'التحويل: شغال (كل رسالة هتوصلك على البوت).' : 'التحويل: متوقف. اكتب /sms on في البوت لترجعه.';
      permLine.textContent = st.sms ? '✅ صلاحية الرسايل مفتوحة.' : '❌ صلاحية الرسايل مقفولة، مش هيوصل حاجة.';
    }
    paint();
    card.appendChild(state);
    card.appendChild(permLine);

    var ask = Hell.el('button', 'btn big', 'افتح صلاحية الرسايل');
    ask.onclick = function () { N.ask('sms'); setTimeout(paint, 1500); };
    card.appendChild(ask);

    var test = Hell.el('button', 'btn', 'ابعت رسالة تجربة على البوت');
    test.onclick = function () {
      var ok = N.sendTest('اختبار من موديول تحويل الرسايل ✅');
      Hell.toast(ok ? 'اتبعتت' : 'مش قادر أبعت، اتأكد من ربط البوت');
    };
    card.appendChild(test);
    root.appendChild(card);

    var hist = Hell.el('div', 'card');
    hist.appendChild(Hell.el('h2', 'h2', 'آخر الرسايل'));
    var listBox = Hell.el('div', '');
    hist.appendChild(listBox);
    function paintList() {
      listBox.innerHTML = '';
      var raw = N.prefGet('sms_last');
      var arr = [];
      try { arr = JSON.parse(raw || '[]'); } catch (e) { arr = []; }
      if (!arr.length) {
        listBox.appendChild(Hell.el('p', 'muted', 'مفيش رسايل متسجلة لسه.'));
        return;
      }
      arr.forEach(function (m) {
        var when = new Date(m.ts);
        var line = Hell.el('p', 'muted', '📩 ' + m.from + ' — ' + when.toLocaleString('ar-EG'));
        listBox.appendChild(line);
        listBox.appendChild(Hell.el('p', '', m.body));
      });
    }
    paintList();
    var refresh = Hell.el('button', 'btn ghost', 'حدّث');
    refresh.onclick = function () { paint(); paintList(); };
    hist.appendChild(refresh);
    root.appendChild(hist);
  }
});
