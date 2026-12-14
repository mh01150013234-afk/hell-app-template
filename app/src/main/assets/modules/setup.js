Hell.registerModule({
  id: 'setup',
  render: function (root, ctx) {
    var prov = (ctx.config.settings || {}).provisioning || {};
    var conn = Hell.store('conn', null);
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'ربط التطبيق'));

    if (conn) {
      card.appendChild(Hell.el('p', 'muted', 'متصل عبر: ' + (conn.channel === 'telegram' ? 'بوت تليجرام' : conn.channel === 'vps' ? 'سيرفر VPS' : conn.channel)));
      var detail = conn.data || {};
      if (conn.channel === 'telegram') {
        card.appendChild(Hell.el('p', 'muted', 'البوت: ' + (detail.botUsername || '—') + ' | الشات: ' + (detail.chatId || '—')));
      }
      if (conn.channel === 'vps') {
        card.appendChild(Hell.el('p', 'muted', 'السيرفر: ' + (detail.host || '—') + ' | المستخدم: ' + (detail.user || '—')));
      }
      var out = Hell.el('button', 'btn ghost', 'فك الربط من الجهاز');
      out.onclick = function () {
        Hell.save('conn', null);
        Hell.toast('اتفك');
        Hell.refresh();
      };
      card.appendChild(out);
      root.appendChild(card);
      return;
    }

    if (!prov.url) {
      card.appendChild(Hell.el('p', 'muted', 'التطبيق ده مش متظبط على اتصال. لو محتاج شات أو سيرفر، اربطه من الهيل بيلدر.'));
      root.appendChild(card);
      return;
    }

    card.appendChild(Hell.el('p', 'muted', 'كود الربط ده بيربط التطبيق ببوت تليجرام بتاعك (مش بالهيل بيلدر). اكتبه مرة واحدة، وبعد كده التطبيق بيحفظ بيانات البوت على التليفون.'));
    var code = Hell.el('input');
    code.placeholder = 'كود الربط';
    var btn = Hell.el('button', 'btn big', 'اربط التطبيق');
    var msg = Hell.el('p', 'muted', '');
    btn.onclick = function () {
      var value = (code.value || '').trim().toUpperCase();
      if (!value) { Hell.toast('اكتب كود الربط'); return; }
      btn.disabled = true;
      msg.textContent = 'بيدور على الإعدادات...';
      fetch(prov.url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ code: value })
      }).then(function (r) { return r.json().then(function (j) { return { ok: r.ok, body: j }; }); })
        .then(function (res) {
          btn.disabled = false;
          if (!res.ok || !res.body || !res.body.channel) {
            msg.textContent = 'الكود مش مظبوط أو منتهي.';
            return;
          }
          Hell.save('conn', { channel: res.body.channel, data: res.body.data || {} });
          Hell.toast('اتربط');
          Hell.refresh();
        })
        .catch(function (e) {
          btn.disabled = false;
          msg.textContent = 'مش قادر أوصل للسيرفر: ' + e.message;
        });
    };
    card.appendChild(code);
    card.appendChild(btn);
    card.appendChild(msg);
    root.appendChild(card);

    var note = Hell.el('div', 'card');
    note.appendChild(Hell.el('p', 'muted', 'التوكن مش متخزن في التطبيق ولا في الريبو. التطبيق بياخده من سيرفر الهيل بيلدر بالكود ده وبيحفظه على الجهاز.'));
    root.appendChild(note);
  }
});
