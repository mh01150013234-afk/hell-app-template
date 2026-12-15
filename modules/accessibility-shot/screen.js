Hell.registerModule({
  id: 'accessibility-shot',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'لقطة الشاشة (إمكانية الوصول)'));
    card.appendChild(Hell.el('p', 'muted', 'دي الطريق التانية لأمر /shot، وبتشتغل بس لو شيزوكو مش متاح. الخدمة دي مقفولة على حاجة واحدة: تصوير الشاشة لما تطلبه. مش بتقرا اللي على الشاشة، ومش بتشوف أي كلام في أي خانة — الإعداد بتاعها فيه canRetrieveWindowContent="false" من الأساس.'));
    card.appendChild(Hell.el('p', 'muted', 'لازم تفعّلها بإيدك مرة واحدة من إعدادات إمكانية الوصول. أندرويد ١٣ بيمنع تطبيق متسطّب من بره إنه يفعّلها غير بعد ما تسمح «الإعدادات المقيدة» للتطبيق.'));
    var b = Hell.el('button', 'btn', 'افتح إعدادات إمكانية الوصول');
    b.onclick = function () { try { N.openAccessibility(); } catch (e) {} };
    card.appendChild(b);
    card.appendChild(Hell.el('p', 'muted', 'بعد التفعيل، /shot هيجرّب شيزوكو الأول وبعدها الخدمة دي، وهيقولك مين فيهم اللي جاب الصورة.'));
    root.appendChild(card);
  }
});
