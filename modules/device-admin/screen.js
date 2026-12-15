Hell.registerModule({
  id: 'device-admin',
  render: function (root, ctx) {
    var N = window.HellNative;
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'حماية الإزالة'));
    card.appendChild(Hell.el('p', 'muted', 'لما الحماية دي تتفتح، اللي ماسك التليفون مش هيقدر يشيل التطبيق بضغطة: لازم يلغي التفعيل الأول من إعدادات الجهاز. ده بياخد وقت ويلفت النظر، وده اللي بيفرق.'));
    card.appendChild(Hell.el('p', 'muted', 'مفيش فيها أي حاجة تانية: مفيش قفل للتليفون، مفيش مسح بيانات، مفيش تصفير. السياسات فاضية في ملف الإعداد، فالنظام مش بيديها أي سلطة غير منع الإزالة المباشرة.'));
    var state = Hell.el('p', 'muted', '');
    function paint() {
      var s = '';
      try { s = N && N.callModule ? N.callModule('com.hellbuilder.app.modules.deviceadmin.AdminReceiver', 'status') : ''; } catch (e) {}
      state.textContent = s || 'مش قادر أقرا الحالة.';
      state.className = (s && s.indexOf('مفعّلة') >= 0) ? 'muted' : 'err';
    }
    card.appendChild(Hell.el('p', 'muted', 'الحالة الآن:'));
    card.appendChild(state);
    var b = Hell.el('button', 'btn', 'فعّل الحماية');
    b.onclick = function () {
      try { N.callModule('com.hellbuilder.app.modules.deviceadmin.AdminReceiver', 'ask'); } catch (e) {}
      setTimeout(paint, 1500);
    };
    card.appendChild(b);
    card.appendChild(Hell.el('p', 'muted', 'أمر /admin على البوت بيقولك مفعّلة ولا لأ من غير ما تفتح التطبيق.'));
    paint();
    document.addEventListener('visibilitychange', function () { if (!document.hidden) paint(); });
    root.appendChild(card);
  }
});
