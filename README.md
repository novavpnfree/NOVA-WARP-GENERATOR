# NOVA WARP GENERATOR

Адаптивный генератор профилей Cloudflare WARP Free в формате WireGuard. Сайт размещён на GitHub Pages, регистрация устройства выполняется отдельным Cloudflare Worker.

## Сайт

https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

## Возможности сайта

- Выбор DNS-провайдера: Cloudflare, Google Public DNS, Яндекс DNS, Quad9 и AdGuard DNS.
- Ручной ввод до четырёх IP-адресов IPv4/IPv6.
- Настройка MTU, Keepalive и Allowed IPs.
- Адаптивный зимний интерфейс NOVA Winter Edition 2027 с лёгким CSS-снегом, анимированной подсветкой и liquid-glass карточками.
- Поддержка настройки уменьшения анимации устройства.
- Скачивание файла \`.conf\` и копирование профиля.

## Исправления проверки DNS

Проверка IPv4 использует корректное выражение для цифр в каждом октете. Примеры валидных адресов: \`9.9.9.9\`, \`77.88.8.8\`, \`1.0.0.1\`. Адреса с октетами больше 255 и неправильным числом октетов отклоняются.

В поле DNS указываются IP-адреса DNS-резолверов, не URL DoH/DoT. Выбор публичного DNS сам по себе не гарантирует доступность сайта или сервиса при сетевых ограничениях: DNS отвечает за преобразование доменных имён в IP-адреса.

Официальные сведения о DNS:
- Яндекс DNS: https://dns.yandex.ru/
- Google Public DNS: https://developers.google.com/speed/public-dns/docs/using
- Quad9: https://docs.quad9.net/services/
- AdGuard DNS: https://adguard-dns.io/en/public-dns.html
- Cloudflare DNS: https://developers.cloudflare.com/1.1.1.1/

## Преднастроенный Worker

\`\`\`text
https://nova-warp-generator-api.ivanbabov14.workers.dev
\`\`\`

Сайт использует этот адрес по умолчанию. Значение можно изменить в форме API, оно сохраняется локально в браузере.

## Файлы

- \`index.html\` — сайт, настройки DNS и сборка профиля.
- \`favicon.svg\` — значок NOVA.
- \`manifest.webmanifest\` — параметры установки сайта.
- \`worker/index.js\` — API регистрации Cloudflare WARP.
- \`worker/wrangler.toml\` — настройки Worker.
- \`worker/README.md\` — инструкция для Worker.

## Публикация

GitHub Pages должен быть настроен через **Settings → Pages → Deploy from a branch → main → /(root)**.

При изменении Worker открой Cloudflare Dashboard → Workers & Pages → \`nova-warp-generator-api\` → **Edit code**, замени код содержимым \`worker/index.js\` и нажми **Deploy**.

## Важные ограничения

- Этот проект формирует Cloudflare WARP / стандартный WireGuard-профиль, не является генератором AmneziaWG 3.1.
- Приватный ключ создаётся в браузере и помещается в скачанный файл. Сам файл нужно хранить как секрет.
- Используется клиентский endpoint Cloudflare WARP; он не является публичным стабильным API и может измениться или ограничить запросы.
- Генерируется WARP Free, не WARP+.
- Генерация не гарантирует конкретную скорость или доступность во всех сетях.
- Не публикуй созданный конфиг.

## Документация

- Cloudflare WARP: https://developers.cloudflare.com/warp-client/
- WireGuard: https://www.wireguard.com/
- AmneziaWG: https://docs.amnezia.org/documentation/amnezia-wg/

NOVA WARP GENERATOR — независимый проект, не связанный с Cloudflare, WireGuard или Amnezia.
