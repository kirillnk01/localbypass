/* Язык интерфейса ПК: авто по системе, русский или English. Словарь и замена текста в DOM. */
(function () {
  const DICT = {
  "Источник: GitLab": "Source: GitLab",
  "Настройте главный экран": "Set up the home screen",
  "Так будет выглядеть главный экран. Нажмите элемент, чтобы выбрать.": "This is how the home screen will look. Tap an element to select it.",
  "Темы, цвета, обои и фото на экране": "Themes, colors, wallpaper and photos on the screen",
  "Выбор применяется сразу: если Aether работает, он перезапустится.": "The choice applies immediately: if Aether is running, it restarts.",
  "Своя конфигурация": "Custom configuration",
  "Подобрать рабочую": "Pick a working one",
  "Поиск": "Search",
  "Избранные": "Favorites",
  "Конфигурации": "Configurations",
  "Копировать как свою": "Copy as my own",
  "Ничего не найдено": "Nothing found",
  "Удалить": "Delete",
  "В избранное": "Add to favorites",
  "Закрыть": "Close",
  "Disorder для HTTP и TLS": "Disorder for HTTP and TLS",
  "Fake на 7 байте": "Fake on byte 7",
  "Fake с TTL 10, авто по SSL": "Fake with TTL 10, auto by SSL",
  "Linux: fake и md5sig": "Linux: fake and md5sig",
  "OOB в SNI": "OOB in SNI",
  "OOB и disorder": "OOB and disorder",
  "TLS-записи с авто-режимом": "TLS records with auto mode",
  "Windows: disorder и fake -1": "Windows: disorder and fake -1",
  "Windows: disorder и fake 7": "Windows: disorder and fake 7",
  "Windows: split и disorder": "Windows: split and disorder",
  "Авто: disorder при блокировке": "Auto: disorder on blocking",
  "Авто: fake с TTL 8": "Auto: fake with TTL 8",
  "Пример из README ByeDPI: подделка пакета с малым TTL.": "ByeDPI README example: packet spoofing with a low TTL.",
  "Пример из README ByeDPI: приём включается, только если обнаружена блокировка.": "ByeDPI README example: the method turns on only when blocking is detected.",
  "Пример из README: внеполосный байт ставится внутрь имени сервера (SNI).": "README example: an out-of-band byte is placed inside the server name (SNI).",
  "Пример из README: подделка с TTL и переключение по ошибке SSL.": "README example: spoofing with a TTL and switching on SSL error.",
  "Пример из README: поддельный пакет перед первым куском запроса.": "README example: a fake packet before the first chunk of the request.",
  "Пример из README: применяется к HTTP и TLS, без авто-режима.": "README example: applies to HTTP and TLS, without auto mode.",
  "Пример из README: разбиение TLS-записей включается при обнаружении блокировки.": "README example: TLS record split turns on when blocking is detected.",
  "Пример из README: разбиение в двух позициях, вторая часть отправляется первой.": "README example: split at two positions, the second part is sent first.",
  "Пример из README: часть пакета уходит как OOB, остальное не по порядку.": "README example: part of the packet goes as OOB, the rest out of order.",
  "Разбиение в позициях 7 и 23": "Split at positions 7 and 23",
  "Рекомендация ByeDPI для Linux. md5sig работает не во всех сборках.": "ByeDPI recommendation for Linux. md5sig does not work in all builds.",
  "Рекомендация ByeDPI для Linux. Попробуйте первой.": "ByeDPI recommendation for Linux. Try this one first.",
  "Рекомендация ByeDPI для Windows. Может потребовать запуска от имени администратора.": "ByeDPI recommendation for Windows. May require running as administrator.",
  "Рекомендация ByeDPI для Windows. Попробуйте первой.": "ByeDPI recommendation for Windows. Try this one first.",
  "Рекомендация ByeDPI для Windows: фейковый пакет перезаписывается при повторной отправке.": "ByeDPI recommendation for Windows: the fake packet is overwritten on resend.",
  "Так будет выглядеть главный экран": "This is how the home screen will look",
  "В работе": "Running",
  "Следующая": "Next",
  "Выбрать": "Choose",
  "Проверить соединение": "Check connection",
  "Прокси для Telegram без VPN": "Telegram proxy without VPN",
  "Применить в Telegram": "Apply in Telegram",
  "Скопировать ссылку": "Copy link",
  "Новые версии, объявления и помощь": "New versions, announcements and help",
  "Форма кнопки питания": "Power button shape",
  "Скругление": "Corner radius",
  "Размер текста": "Text size",
  "Тема": "Theme",
  "Компактный интерфейс": "Compact interface",
  "Фигуры на фоне": "Shapes on background",
  "Яркость фигур": "Shape brightness",
  "Автоотключение": "Auto-off",
  "Создать": "Create",
  "Обновления": "Updates",
  "Проверить сейчас": "Check now",
  "Журнал и история": "Log and history",
  "Резервная копия": "Backup",
  "Копия содержит настройки и свои конфигурации. Секрет Vanta в неё не входит.": "The backup contains settings and your configurations. The Vanta secret is not included.",
  "Сохранить копию": "Save backup",
  "Загрузить копию": "Load backup",
  "Сбросить настройки": "Reset settings",
  "О приложении": "About",
  "Пройти первоначальную настройку снова": "Run the introduction again",
  "Пропустить": "Skip",
  "Развернуть все настройки": "Expand all settings",
  "Свернуть все настройки": "Collapse all settings",
  "Пока пусто": "Nothing yet",
  "Обход блокировок через системный прокси": "Bypass via the system proxy",
  "Сегодня": "Today",
  "Тяните элементы мышью, колесом меняйте размер, двойной щелчок по фото — обрезка, удерживайте 0,6 с — удалить.": "Drag elements with the mouse, wheel changes size, double-click a photo to crop, hold 0.6 s to delete.",
  "Обои слишком большие для хранения. Выберите картинку поменьше.": "Wallpaper is too large to store. Choose a smaller image.",
 "Выключить": "Turn off",
 "Включить": "Turn on",
 "Не удалось запустить": "Failed to start",
 "Назад": "Back",
 "Останавливаю…": "Stopping…",
 "Подключаю…": "Connecting…",
 "Начинаю…": "Starting…",
 "Проверяю…": "Checking…",
 "идёт…": "in progress…",
 "Не найден ciadpi. Положите его в папку bin: см. bin/README.md": "ciadpi not found. Put it in the bin folder: see bin/README.md",
 "Не найдена папка tg-ws-proxy. См. resources/tg-ws-proxy/README.md": "tg-ws-proxy folder not found. See resources/tg-ws-proxy/README.md",
 "Конфигурации ещё не запускались.": "Configurations have not been run yet.",
 "Ничего не найдено": "Nothing found",
 "Пока нет записей": "No entries yet",
 "Очистить": "Clear",
 "Копировать": "Copy",
 "Открыть": "Open",
 "Telegram-канал LocalBypass": "LocalBypass Telegram channel",
 "Исходный код LocalBypass": "LocalBypass source code",
 "Конфигурация": "Configuration",
 "Палитра": "Palette",
 "Сюрприз": "Surprise me",
 "Aether запускается": "Aether is starting",
 "ByeByeDPI (обвязка)": "ByeByeDPI (wrapper)",
 "Python установлен": "Python installed",
 "QR-код": "QR code",
 "Vanta видит вас. Telegram на связи.": "Vanta sees you. Telegram is connected.",
 "В избранное": "Add to favorites",
 "Аврора": "Aurora",
 "Авто": "Auto",
 "Автообновление": "Auto-update",
 "Адрес для проверки": "Address to check",
 "Адрес сохранён": "Address saved",
 "Бета-версии": "Beta versions",
 "Вкладки внизу: Aether, Vanta и Настройки. Здесь же можно выбрать палитру и форму кнопки.": "Tabs at the bottom: Aether, Vanta and Settings. Choose the palette and button shape here too.",
 "Включать SOCKS5 на время работы (Windows и GNOME)": "Enable SOCKS5 while running (Windows and GNOME)",
 "Время работы Aether и Vanta": "Uptime of Aether and Vanta",
 "Всегда": "Always",
 "Вы любите цифры. Статистика ждёт.": "You love numbers. Statistics are waiting.",
 "Выкл": "Off",
 "Выключает дождь и снег при заряде ниже 20%": "Turns off rain and snow when the battery is below 20%",
 "Выразительное": "Expressive",
 "Готово": "Done",
 "Графит": "Graphite",
 "Далее": "Next",
 "Двигать фигуры на фоне": "Move shapes on background",
 "Десять запусков. Вы почти профи!": "Ten launches. You are almost a pro!",
 "Диагностика": "Diagnostics",
 "Диагностика скопирована": "Diagnostics copied",
 "Для tg-ws-proxy. Windows: py, Linux: python3": "For tg-ws-proxy. Windows: py, Linux: python3",
 "До 3 попыток, если ByeDPI неожиданно завершился": "Up to 3 attempts if ByeDPI unexpectedly stopped",
 "Дождь и снег": "Rain and snow",
 "Доступ к Telegram и сайтам без лишних настроек. Знакомство займёт минуту.": "Access to Telegram and websites without extra setup. The introduction takes a minute.",
 "Журнал": "Log",
 "Журнал очищен": "Log cleared",
 "Журнал пуст": "Log is empty",
 "Журнал скопирован": "Log copied",
 "Закат": "Sunset",
 "Замер задержки сразу после включения": "Measure latency right after turning on",
 "Запоминать вкладку": "Remember tab",
 "Запускать вместе с приложением": "Start with the app",
 "Запускать с системой": "Start with the system",
 "Защищённое соединение активно": "Protected connection is active",
 "Зима": "Winter",
 "Игра «Убеги от РКН» открыта.": "The “Escape from RKN” game is unlocked.",
 "История очищена": "History cleared",
 "Квадрат": "Square",
 "Код найден. Вы настоящий инженер.": "Code found. You are a real engineer.",
 "Компактный": "Compact",
 "Конфигурация сохранена": "Configuration saved",
 "Конфигурация удалена": "Configuration deleted",
 "Копировать как свою": "Copy as my own",
 "Копия сохранена": "Backup saved",
 "Коралл": "Coral",
 "Круг": "Circle",
 "Крупный": "Large",
 "Лаванда": "Lavender",
 "Лес": "Forest",
 "Лицензии и исходный код": "Licenses and source code",
 "Максимум": "Maximum",
 "Медленное вращение": "Slow rotation",
 "Меньше анимаций": "Fewer animations",
 "Мягкое": "Soft",
 "Мята": "Mint",
 "Нажмите «Проверить».": "Tap “Check”.",
 "Нажмите, чтобы включить": "Tap to turn on",
 "Нажмите, чтобы запустить": "Tap to start",
 "Название": "Name",
 "Настройки": "Settings",
 "Настройки сброшены": "Settings reset",
 "Начать": "Start",
 "Не открылся через обход. Попробуйте другую конфигурацию.": "Did not open through bypass. Try another configuration.",
 "Не удалось скопировать": "Could not copy",
 "Нет": "No",
 "Ни одна конфигурация не открыла сайт": "No configuration opened the site",
 "Никогда": "Never",
 "Новый ключ": "New key",
 "Новый ключ создан": "New key created",
 "Обход блокировок. Нажмите кнопку, и программа запустит ByeDPI и системный прокси.": "Bypass. Tap the button and the app starts ByeDPI and the system proxy.",
 "Обычная": "Regular",
 "Обычный": "Normal",
 "Океан": "Ocean",
 "Осень": "Autumn",
 "От 1024 до 65535. Меняется при выключенном прокси": "From 1024 to 65535. Changes only when the proxy is off",
 "Отключает вращение кнопки": "Turns off button rotation",
 "Открывать программу на той вкладке, где вы остановились": "Open the app on the tab where you stopped",
 "Очистить журнал": "Clear log",
 "Палитра «Полночь» открыта в настройках": "Midnight palette unlocked in settings",
 "Переподключение": "Reconnect",
 "Песок": "Sand",
 "Печенье": "Cookie",
 "Печенька говорит: держись!": "The cookie says: hang in there!",
 "Печенька устала. Отдохните минутку.": "The cookie is tired. Take a short break.",
 "По времени": "By time",
 "По умолчанию 1080. Меняется при выключенном Aether": "Default 1080. Changes only when Aether is off",
 "Подписи вкладок": "Tab labels",
 "Подтверждать выключение": "Confirm turn off",
 "Поиск": "Search",
 "Показывать бета-релизы. Ставятся только по кнопке": "Show beta releases. Installed only by button",
 "Полночь": "Midnight",
 "Порт": "Port",
 "Порт Aether": "Aether port",
 "Порт сохранён": "Port saved",
 "Проверка через 5 секунд": "Check after 5 seconds",
 "Прокси для Telegram без VPN. Нажмите «Применить в Telegram», и Telegram Desktop подключится.": "Telegram proxy without VPN. Tap “Apply in Telegram” and Telegram Desktop will connect.",
 "Прокси работает": "Proxy is running",
 "Путь к Python": "Python path",
 "Путь сохранён": "Path saved",
 "РКН": "RKN",
 "Роза": "Rose",
 "Сбросить настройки к значениям по умолчанию? Свои конфигурации и ключ Vanta сохранятся.": "Reset settings to defaults? Your configurations and Vanta key will be kept.",
 "Светлая": "Light",
 "Своя конфигурация": "Custom configuration",
 "Сильная": "Strong",
 "Сильно": "Heavy",
 "Системная": "System",
 "Системный прокси": "System proxy",
 "Скачано. Можно установить.": "Downloaded. Ready to install.",
 "Скачивает стабильный релиз сам, проверка не чаще раза в 12 часов": "Downloads stable releases itself; checks at most every 12 hours",
 "Слабая": "Weak",
 "Слабо": "Light",
 "События с временем: запуски, остановки, ошибки": "Timed events: starts, stops, errors",
 "Средне": "Medium",
 "Средняя": "Medium",
 "Ссылка скопирована": "Link copied",
 "Старая ссылка перестанет работать": "The old link will stop working",
 "Статистика использования": "Usage statistics",
 "Таймер на экране": "Timer on screen",
 "Текст для поддержки без секрета Vanta": "Support text without the Vanta secret",
 "Тёмная": "Dark",
 "Уведомления об ошибках": "Error notifications",
 "Удалить": "Delete",
 "Улучшения и исправления.": "Improvements and fixes.",
 "Установщик открыт": "Installer opened",
 "Файл сохранён": "File saved",
 "Цветок": "Flower",
 "Чёрная": "Black",
 "Экономия батареи": "Battery saver",
 "Эффекты сезона": "Season effects",
 "неизвестная программа": "unknown program",
 "Разделы": "Sections",
 "Знакомство": "Introduction",
 "Персонализация": "Personalization",
 "Фото": "Photo",
 "Обои": "Wallpaper",
 "Пока пусто": "Nothing yet",
 "Картинка больше 1.5 МБ. Выберите поменьше.": "Image is over 1.5 MB. Choose a smaller one.",
 "Не хватает места для картинок. Выберите картинку поменьше.": "Not enough space for images. Choose a smaller one.",
 "Обои из копии слишком большие для хранения.": "Wallpaper from the backup is too large to store.",
 "Обои слишком большие для хранения. Выберите картинку поменьше.": "Wallpaper is too large to store. Choose a smaller image.",
 "Текст на экране (до 60 символов):": "Text on screen (up to 60 characters):",
 "Удалить все элементы и обои?": "Delete all elements and wallpaper?",
 "Элементы на экране": "Elements on screen",
 "Тема по сезону": "Season theme",
 "Язык": "Language"
};
  const PATTERNS = [["^В работе (.+)$", "Running $1"],["^Адрес: (.+)$", "Address: $1"],["^Установлена версия (.+)$", "Installed version $1"],["^Сегодня · последний в (\\d\\d:\\d\\d)$", "Today · last at $1"], ["^Всего (\\d+) ч (\\d+) мин$", "Total $1 h $2 min"], ["^Всего (\\d+) мин$", "Total $1 min"], ["^1 сеансов$", "1 session"], ["^(\\d+) сеансов$", "$1 sessions"], ["^Что нового в (.+)$", "What's new in $1"], ["^Применено настроек: (\\d+)$", "Settings applied: $1"], ["^(\\d+) из (\\d+)$", "$1 of $2"], ["^(\\d+) мин$", "$1 min"], ["^(\\d+) ч$", "$1 h"]].map(([p, r]) => [new RegExp(p), r]);
  const original = new WeakMap();
  const translated = new WeakMap();
  let observer = null, scheduled = false;

  function lang() {
    const v = localStorage.getItem('lbLang') || 'auto';
    if (v === 'ru' || v === 'en') return v;
    return (navigator.language || 'ru').toLowerCase().startsWith('ru') ? 'ru' : 'en';
  }
  window.t = function (ru) { return lang() === 'en' && DICT[ru] ? DICT[ru] : ru; };

  function english(text) {
    const k = text.trim();
    if (!k) return null;
    if (DICT[k]) return text.replace(k, DICT[k]);
    for (const [re, rep] of PATTERNS) {
      if (re.test(k)) return text.replace(k, k.replace(re, rep));
    }
    return null;
  }

  function apply() {
    if (observer) observer.disconnect();
    const en = lang() === 'en';
    document.documentElement.lang = en ? 'en' : 'ru';
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    const nodes = [];
    while (walker.nextNode()) nodes.push(walker.currentNode);
    for (const n of nodes) {
      const cur = n.nodeValue;
      let orig = cur;
      if (translated.has(n) && cur === translated.get(n)) orig = original.get(n);
      original.set(n, orig);
      if (en) {
        const e = english(orig);
        if (e !== null && e !== cur) { n.nodeValue = e; translated.set(n, e); }
        else if (e === null && cur !== orig) n.nodeValue = orig;
      } else if (cur !== orig) {
        n.nodeValue = orig;
        translated.delete(n);
      }
    }
    if (observer) observer.observe(document.body, { childList: true, subtree: true, characterData: true });
  }

  function schedule() {
    if (scheduled) return;
    scheduled = true;
    requestAnimationFrame(() => { scheduled = false; apply(); });
  }

  window.applyLang = apply;
  window.resolvedLang = lang;
  window.sendLang = () => { if (typeof call === 'function') call('lang:set', lang()); };
  observer = new MutationObserver(schedule);
  window.addEventListener('DOMContentLoaded', () => { apply(); window.sendLang(); });
  if (document.readyState !== 'loading') apply();
  else document.addEventListener('DOMContentLoaded', () => { observer.observe(document.body, { childList: true, subtree: true, characterData: true }); apply(); });

  /* Выбор языка: обработка на уровне документа, работает на любой вкладке */
  document.addEventListener('click', (e) => {
    const chip = e.target && e.target.closest ? e.target.closest('.chips[data-key="language"] .chip') : null;
    if (!chip) return;
    localStorage.setItem('lbLang', chip.dataset.val);
    apply();
    window.sendLang();
    if (typeof render === 'function') render();
  });

  /* Объявление из документа: «русский текст [EN] English text» — показываем нужную часть по языку */
  window.pickLang = function (text) {
    if (!text) return text;
    const i = text.indexOf('[EN]');
    if (i < 0) return text;
    const ru = text.slice(0, i).trim(), en = text.slice(i + 4).trim();
    return lang() === 'en' ? (en || ru) : ru;
  };
})();
