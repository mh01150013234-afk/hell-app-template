Hell.registerModule({
  id: 'prop-torch',
  render: function (root, ctx) {
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', "كشاف / فلاش"));
    card.appendChild(Hell.el('p', 'muted', 'موديول متولّد من مشروع مفتوح المصدر: uses-feature camera.flash، app/src/main/kotlin/com/cyb3rko/flashdim/App.kt, app/src/main/kotlin/com/cyb3rko/flashdim/AppReviewManager.kt'));
    var b = Hell.el('button', 'btn', 'افتح صفحة المشروع');
    b.onclick = function () { ctx.native.openUrl("https://github.com/cyb3rko/flashdim"); };
    card.appendChild(b);
    card.appendChild(Hell.el('p', 'muted', 'الشاشة دي مبدئية: بتحتاج كود الميزة نفسه يتضاف للموديول قبل ما تبقى كاملة.'));
    root.appendChild(card);
  }
});
