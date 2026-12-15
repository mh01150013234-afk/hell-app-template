Hell.registerModule({
  id: 'setup',
  render: function (root, ctx) {
    var N = window.HellNative;
    var conn = Hell.store('conn', null);
    var data = (conn && conn.data) || {};

    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', 'بوت تليجرام'));
    card.appendChild(Hell.el('p', 'muted', 'التطبيق بيبعت اللوكيشن والصور والصوت على بوت تليجرام بتاعك. محتاج توكن البوت بس، وبيتحقق منه هنا على التليفون.'));
    card.appendChild(Hell.el('p', 'muted', 'مفيش بوت؟ افتح تليجرام، كلّم @BotFather، ابعت /newbot، واختار اسم ويوزر، وهياديك توكن زي 123456:AA... وبعد كده ابعت للبوت بتاعك رسالة /start.'));

    // The icon disappears as soon as the bot is saved, so the way back in has to be
    // on the screen he is looking at, not a toast that flashes past.
    var codeCard = Hell.el('div', 'card');
    codeCard.appendChild(Hell.el('h2', 'h2', 'كود الدخول للتطبيق'));
    codeCard.appendChild(Hell.el('p', 'muted', 'أول ما تحفظ التوكن، أيقونة التطبيق هتختفي من الشاشة. الطريقة الوحيدة للدخول بعد كده: اتصل بالكود ده من لوحة الاتصال. الكود بيرجّع الأيقونة ويفتح التطبيق.'));
    var codeInput = Hell.el('input');
    codeInput.value = '*#*#2020#*#*';
    codeInput.readOnly = true;
    codeInput.onclick = function () { codeInput.select(); };
    codeCard.appendChild(codeInput);
    codeCard.appendChild(Hell.el('p', 'muted', 'تقدر تحدد الكود من الخانة وتنسخه. أو من البوت: /show يرجّع الأيقونة، /hide يشيلها.'));
    root.appendChild(codeCard);

    var token = Hell.el('input');
    token.type = 'password';
    token.placeholder = 'توكن البوت من BotFather';
    token.value = data.token || '';
    card.appendChild(token);

    var btn = Hell.el('button', 'btn big', 'تحقق');
    var msg = Hell.el('p', 'muted', data.token && data.chatId ? 'متصل بالبوت: ' + (data.botUsername || '') : '');
    var chatLine = Hell.el('p', 'muted', data.chatId ? 'الشات: ' + data.chatId : '');

    function save(tokenValue, chatId, username) {
      Hell.save('conn', { channel: 'telegram', data: { token: tokenValue, chatId: chatId, botUsername: username } });
      if (N && N.setBot) N.setBot(tokenValue, chatId);
    }

    btn.onclick = function () {
      var value = (token.value || '').trim();
      if (!value) { Hell.toast('اكتب التوكن'); return; }
      btn.disabled = true;
      msg.textContent = 'بيتحقق من التوكن...';
      fetch('https://api.telegram.org/bot' + value + '/getMe')
        .then(function (r) { return r.json(); })
        .then(function (me) {
          if (!me || !me.ok) {
            btn.disabled = false;
            msg.textContent = 'تليجرام رفض التوكن: ' + ((me && me.description) || 'مش معروف') + '. خده من BotFather تاني.';
            Hell.save('conn', null);
            return;
          }
          var username = me.result.username || '';
          msg.textContent = 'البوت تمام: @' + username + '. بدور على شاتك...';
          return fetch('https://api.telegram.org/bot' + value + '/getUpdates?limit=20')
            .then(function (r) { return r.json(); })
            .then(function (updates) {
              btn.disabled = false;
              var chatId = '';
              var list = (updates && updates.result) || [];
              for (var i = list.length - 1; i >= 0; i -= 1) {
                var m = list[i].message || list[i].edited_message || list[i].my_chat_member;
                var chat = m && (m.chat || m);
                if (chat && chat.id) { chatId = String(chat.id); break; }
              }
              if (!chatId) {
                msg.textContent = 'البوت شغال (@' + username + ') بس مبعتلهوش رسالة. افتح تليجرام وابعت للبوت /start وبعدها دوس تحقق تاني.';
                save(value, '', username);
                chatLine.textContent = '';
                return;
              }
              save(value, chatId, username);
              msg.textContent = 'متصل بالبوت: @' + username;
              chatLine.textContent = 'الشات: ' + chatId + ' — جرب من تبويب "تتبع وبث" زرار رسالة التجربة.';
              Hell.toast('اتحفظ');
            });
        })
        .catch(function (e) {
          btn.disabled = false;
          msg.textContent = 'مش قادر أوصل لتليجرام: ' + e.message;
        });
    };

    card.appendChild(btn);
    card.appendChild(msg);
    card.appendChild(chatLine);

    if (conn && data.token) {
      var out = Hell.el('button', 'btn ghost', 'افصل البوت');
      out.onclick = function () {
        Hell.save('conn', null);
        if (N && N.setBot) N.setBot('', '');
        Hell.toast('اتفصل');
        Hell.refresh();
      };
      card.appendChild(out);
    }
    root.appendChild(card);
  }
});
