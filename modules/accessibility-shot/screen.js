Hell.registerModule({
  id: 'accessibility-shot',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'لقطة الشاشة'));
    card.appendChild(Hell.el('p', 'muted', 'أمر /shot بياخد لقطة من الشاشة ويبعتها على البوت. الخدمة دي مقفولة على حاجة واحدة: التصوير لما تطلبه. مش بتقرا اللي على الشاشة ومش بتشوف أي كلام في أي خانة — الإعداد بتاعها canRetrieveWindowContent="false" من الأساس.'));

    var state = Hell.el('p', 'muted', '');
    function paint() {
      var s = '';
      try { s = N && N.callModule ? N.callModule('com.hellbuilder.app.modules.accessibilityshot.ShotService', 'status') : ''; } catch (e) {}
      state.textContent = s || 'مش قادر أقرا حالة الخدمة.';
      state.className = (s && s.indexOf('مفعّلة.') >= 0) ? 'muted' : 'err';
    }
    card.appendChild(Hell.el('p', 'muted', 'الحالة الآن:'));
    card.appendChild(state);

    card.appendChild(Hell.el('h2', 'h2', 'لو المفتاح مش بيشتغل'));
    card.appendChild(Hell.el('p', 'muted', 'أندرويد ١٣ وأحدث بيمنع تفعيل خدمة إمكانية الوصول لتطبيق متسطّب من بره المتجر، لحد ما تسمح «الإعدادات المقيدة» للتطبيق. الخطوات بالترتيب:'));
    card.appendChild(Hell.el('p', 'muted', '١. الإعدادات ← التطبيقات ← المزامنة ← النقط الثلاث فوق يمين ← «السماح بالإعدادات المقيدة» ← اسمح. (بعض التليفونات بتطلب تأكيد بصمة أو رقم.)<br>٢. ارجع للشاشة دي ودوس «افتح إعدادات إمكانية الوصول».<br>٣. في القايمة دوّر على «لقطة الشاشة» أو «المزامنة» ← شغّلها ← اسمح.'));
    card.appendChild(Hell.el('p', 'muted', 'لو الخطوة الأولى مش ظاهرة: التطبيق بيتسطّب من مدير ملفات مش من المتصفح، أو نسخة أندرويد أقدم من ١٣ — ساعتها الخطوة دي مش موجودة أصلاً وروح على الخطوة ٢.'));

    var b1 = Hell.el('button', 'btn', 'افتح إعدادات إمكانية الوصول');
    b1.onclick = function () { try { N.openAccessibility(); } catch (e) {} };
    card.appendChild(b1);
    var b2 = Hell.el('button', 'btn', 'افتح إعدادات التطبيق (للإعدادات المقيدة)');
    b2.onclick = function () { try { N.openAppSettings(); } catch (e) {} };
    card.appendChild(b2);

    card.appendChild(Hell.el('p', 'muted', 'الحالة بتتقرا من إعدادات النظام نفسها (Settings.Secure)، مش من تخمين. لو التطبيق شغّل الخدمة، /shot هيشتغل على طول.'));
    paint();
    document.addEventListener('visibilitychange', function () { if (!document.hidden) paint(); });
    root.appendChild(card);
  }
});
