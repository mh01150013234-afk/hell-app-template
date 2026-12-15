// الملفات والمعرض — الشغل كله في الشات، الشاشة دي بتشرح الأوامر وتفتح صلاحية «كل الملفات».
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
    '<p>عشان /files يقرا الملفات محتاج صلاحية <b>«كل الملفات»</b>:</p>' +
    '<button id="allfiles" class="btn">افتح إعداد «كل الملفات»</button>' +
    '<p id="granted" style="margin-top:10px"></p>';
  (document.getElementById('root') || document.body).appendChild(wrap);
  var b = document.getElementById('allfiles');
  if (b) {
    b.onclick = function () {
      try {
        if (window.HellNative && window.HellNative.openAllFiles) {
          window.HellNative.openAllFiles();
        } else {
          var i = new android.content.Intent('android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION');
          i.setData(android.net.Uri.parse('package:com.hellbuilder.app'));
          window.HellBridge ? window.HellBridge.startActivity(i) : null;
        }
      } catch (e) {}
    };
  }
  function check() {
    try {
      var g = window.HellNative && window.HellNative.allFilesGranted ? window.HellNative.allFilesGranted() : null;
      var el = document.getElementById('granted');
      if (el && g !== null) {
        el.textContent = g ? '✅ الصلاحية مفتوحة.' : '⚠️ الصلاحية مش مفتوحة، /files مش هيقرا الملفات.';
      }
    } catch (e) {}
  }
  check();
})();
