Hell.registerModule({
  id: 'automation',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'تنبيهات تلقائية'));
    card.appendChild(Hell.el('p', 'muted', 'رسالة واحدة على البوت لما يحصل حاجة تستاهل: البطارية قلت، الشاحن اتفصل، أو الموقع وقف يوصل.'));
    if (!N) { card.appendChild(Hell.el('p', 'err', 'الجزء ده محتاج نسخة أندرويد.')); root.appendChild(card); return; }

    var on = N.prefGet('rules_on') !== 'false';
    var state = Hell.el('p', 'muted', '');
    var btn = Hell.el('button', 'btn big', '');
    function paint() {
      state.textContent = on ? 'التنبيهات شغالة.' : 'التنبيهات متوقفة.';
      btn.textContent = on ? 'وقّف التنبيهات' : 'شغّل التنبيهات';
    }
    paint();
    btn.onclick = function () { on = !on; N.prefSet('rules_on', on ? 'true' : 'false'); paint(); Hell.toast('اتحفظ'); };
    card.appendChild(state);
    card.appendChild(btn);

    card.appendChild(Hell.el('p', 'muted', 'حد البطارية (%) — لو نزل تحته هيوصلك تنبيه:'));
    var bat = Hell.el('input');
    bat.placeholder = '20';
    bat.value = N.prefGet('rules_battery') || '20';
    card.appendChild(bat);

    card.appendChild(Hell.el('p', 'muted', 'دقايق من غير قراءة موقع قبل التنبيه:'));
    var nofix = Hell.el('input');
    nofix.placeholder = '30';
    nofix.value = N.prefGet('rules_nofix') || '30';
    card.appendChild(nofix);

    var save = Hell.el('button', 'btn', 'احفظ');
    save.onclick = function () {
      N.prefSet('rules_battery', bat.value || '20');
      N.prefSet('rules_nofix', nofix.value || '30');
      Hell.toast('اتحفظ');
    };
    card.appendChild(save);
    card.appendChild(Hell.el('p', 'muted', 'التنبيهات دي بتشتغل جوه خدمة التتبع، فلازم تكون الخدمة شغالة.'));
    root.appendChild(card);
  }
});
