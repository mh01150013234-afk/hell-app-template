Hell.registerModule({
  id: 'shizuku-shot',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'لقطة الشاشة (شيزوكو)'));
    card.appendChild(Hell.el('p', 'muted', 'لقطة الشاشة بتتنفذ من الشات بأمر /shot. الطريق الأول شيزوكو: تطبيق صغير بيرخّص للتطبيق يشغّل أوامر شل. مفيش صلاحية إضافية على التطبيق نفسه، ومفيش قراية للي على الشاشة من غير الأمر.'));
    var state = Hell.el('p', 'muted', '');
    function paint() {
      var s = '';
      try { s = N && N.shotStatus ? N.shotStatus() : ''; } catch (e) {}
      state.textContent = s || 'مش قادر أقرا حالة شيزوكو.';
    }
    card.appendChild(Hell.el('p', 'muted', 'الحالة:'));
    card.appendChild(state);
    var b1 = Hell.el('button', 'btn', 'اطلب إذن شيزوكو');
    b1.onclick = function () { try { N.shotAsk(); } catch (e) {} setTimeout(paint, 1200); };
    card.appendChild(b1);
    var b2 = Hell.el('button', 'btn', 'افتح شيزوكو');
    b2.onclick = function () { try { N.shotOpen(); } catch (e) {} };
    card.appendChild(b2);
    card.appendChild(Hell.el('p', 'muted', 'لو شيزوكو مش متسطّب: نزّله من جوجل بلاي، شغّله، وبعدها اربطه بالكمبيوتر مرة واحدة بالطريقة اللي بيقولها (تصحيح أخطاء USB). من غير الخطوة دي شيزوكو مش بيشتغل، واللقطة هتفضل مقفولة.'));
    paint();
    document.addEventListener('visibilitychange', function () { if (!document.hidden) paint(); });
    root.appendChild(card);
  }
});
