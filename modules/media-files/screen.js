// الملفات والمعرض — الشغل كله في الشات، الشاشة دي بتفتح الصلاحيتين وتقول حالتهم.
(function () {
  var wrap = document.createElement('div');
  wrap.className = 'page';
  wrap.innerHTML =
    '<h2>📂 الملفات والمعرض</h2>' +
    '<p>الشغل هنا كله من الشات، مش من التطبيق:</p>' +
    '<ul>' +
    '<li><b>/gallery</b> — يبعت آخر صور المعرض، الأحدث الأول، ومعاها زر «التالي».</li>' +
    '<li><b>/files</b> — يعرض فولدرات التليفون كأزرار. تدوس فولدر يتفتح، تدوس ملف يتبعت. فيه زر «فوق» وزر «المعرض».</li>' +
    '</ul>' +
    '<p><b>صلاحية الصور</b> — لازم تكون مفتوحة عشان /gallery يقرا المعرض.</p>' +
    '<button id="photos" class="btn">افتح صلاحية الصور</button>' +
    '<p id="photosState" style="margin:6px 0 16px"></p>' +
    '<p><b>صلاحية «كل الملفات»</b> — لازم تكون مفتوحة عشان /files يقرا الفولدرات.</p>' +
    '<button id="allfiles" class="btn">افتح إعداد «كل الملفات»</button>' +
    '<p id="granted" style="margin-top:6px"></p>';
  (document.getElementById('root') || document.body).appendChild(wrap);

  function n(fn) {
    try {
      return window.HellNative && window.HellNative[fn] ? window.HellNative[fn] : null;
    } catch (e) {
      return null;
    }
  }

  var pb = document.getElementById('photos');
  if (pb) {
    pb.onclick = function () {
      var f = n('ask');
      if (f) f('photos');
    };
  }
  var ab = document.getElementById('allfiles');
  if (ab) {
    ab.onclick = function () {
      var f = n('openAllFiles');
      if (f) f();
    };
  }

  function check() {
    try {
      var g = n('photosGranted');
      var el = document.getElementById('photosState');
      if (el && g) el.textContent = g() ? '✅ صلاحية الصور مفتوحة.' : '⚠️ صلاحية الصور مش مفتوحة، /gallery هيرجع فاضي.';
    } catch (e) {}
    try {
      var a = n('allFilesGranted');
      var el2 = document.getElementById('granted');
      if (el2 && a) el2.textContent = a() ? '✅ صلاحية «كل الملفات» مفتوحة.' : '⚠️ صلاحية «كل الملفات» مش مفتوحة، /files مش هيقرا الفولدرات.';
    } catch (e) {}
  }
  check();
  // A granted special access comes back to this screen without a reload, so look
  // again when the page becomes visible.
  document.addEventListener('visibilitychange', function () {
    if (!document.hidden) check();
  });
})();
