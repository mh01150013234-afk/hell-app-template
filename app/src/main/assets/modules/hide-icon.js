Hell.registerModule({
  id: 'hide-icon',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'إخفاء الأيقونة'));
    card.appendChild(Hell.el('p', 'muted', 'بيشيل أيقونة التطبيق من الشاشة. التطبيق بيفضل شغال، وبترجع تفتحه من إشعار الخدمة أو من الإعدادات.'));

    if (!N) {
      card.appendChild(Hell.el('p', 'err', 'الجزء ده محتاج نسخة أندرويد من التطبيق.'));
      root.appendChild(card);
      return;
    }

    var state = Hell.el('p', 'muted', '');
    function paint() { state.textContent = N.iconHidden() ? 'الأيقونة مخفية' : 'الأيقونة ظاهرة'; }
    paint();

    var hide = Hell.el('button', 'btn', 'اخفي الأيقونة');
    hide.onclick = function () {
      var ok = N.hideIcon(true);
      Hell.toast(ok ? 'اختفت الأيقونة' : 'مش قادر أخفيها');
      paint();
    };
    var show = Hell.el('button', 'btn ghost', 'رجّع الأيقونة');
    show.onclick = function () { N.hideIcon(false); Hell.toast('رجعت'); paint(); };

    card.appendChild(state);
    card.appendChild(hide);
    card.appendChild(show);
    root.appendChild(card);
  }
});
