# NOVA WARP GENERATOR

Адаптивный генератор конфигураций Cloudflare WARP Free в формате WireGuard. Интерфейс работает на GitHub Pages, регистрация устройства выполняется отдельным Cloudflare Worker.

## Сайт

https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

## Возможности

- Создание пары X25519 в браузере с WireGuard-совместимым представлением приватного ключа.
- Передача Worker только публичного ключа, типа устройства и отметки о принятии условий.
- Сборка WireGuard-конфига в браузере.
- DNS-пресеты: Cloudflare, Google Public DNS, Яндекс (базовый/безопасный/семейный), Quad9 и AdGuard.
- Ручной ввод до четырёх IPv4/IPv6 DNS-адресов.
- Настройка MTU, Keepalive и Allowed IPs.
- Скачивание файла \`.conf\` и копирование конфига.
- Поддержка Android, Windows, Linux, macOS и iOS.
- Анимированный liquid-glass интерфейс с поддержкой \`prefers-reduced-motion\`.

## Настроенный Worker

Сайт заранее использует NOVA Worker:

\`\`\`text
https://nova-warp-generator-api.ivanbabov14.workers.dev
\`\`\`

Адрес можно изменить в интерфейсе сайта. Новое значение сохраняется только в локальном хранилище текущего браузера.

## DNS

В строку WireGuard \`DNS =\` нужно указывать IP-адреса резолверов. Ссылки DoH/DoT вида \`https://...\` или \`tls://...\` нельзя вставлять в это поле как обычные IP DNS.

Публичные адреса сверялись с документацией провайдеров:
- Яндекс DNS: https://dns.yandex.ru/
- Google Public DNS: https://developers.google.com/speed/public-dns/docs/using
- Quad9: https://docs.quad9.net/services/
- AdGuard DNS: https://adguard-dns.io/en/public-dns.html
- Cloudflare DNS: https://developers.cloudflare.com/1.1.1.1/

DNS меняет только разрешение доменных имён. Он не меняет транспортный протокол WireGuard и не гарантирует соединение в сетях, где сам VPN-трафик ограничен.

## Файлы

- \`index.html\` — сайт, генератор ключей и WireGuard-конфигурации.
- \`favicon.svg\` — значок NOVA.
- \`manifest.webmanifest\` — параметры установки сайта на поддерживаемых устройствах.
- \`worker/index.js\` — API регистрации Cloudflare WARP.
- \`worker/wrangler.toml\` — настройки Cloudflare Worker.
- \`worker/README.md\` — инструкция для Worker.
- \`.nojekyll\` — отключает обработку сайта Jekyll.

## GitHub Pages

1. Открой **Settings → Pages**.
2. В **Source** выбери **Deploy from a branch**.
3. Выбери ветку \`main\` и папку \`/ (root)\`.
4. Нажми **Save**.

## Cloudflare Worker

Сайт уже указывает на действующий Worker. Если его нужно обновить:

1. Открой Cloudflare Dashboard → **Workers & Pages**.
2. Открой Worker \`nova-warp-generator-api\`.
3. Нажми **Edit code**.
4. Замени код содержимым \`worker/index.js\`.
5. Нажми **Deploy**.

Worker разрешает запросы с origin \`https://novavpnfree.github.io\`. Если адрес Pages изменится, обнови \`ALLOWED_ORIGINS\` в Worker.

## AmneziaWG и WARP

Этот сайт формирует стандартный Cloudflare WARP/WireGuard-профиль, а не полноценный AmneziaWG 3.1 профиль.

У некоторых клиентов есть ограниченная совместимость AWG-клиентских функций с обычным WARP endpoint. Это не означает, что любые параметры AWG 3.1 совместимы с WARP: сервер-зависимые изменения заголовков/пакетов и параметры защиты могут привести к отказу соединения. Поэтому нельзя просто добавить все AWG 3.1 строки в WARP-конфиг и считать профиль рабочим.

Документация протокола:
https://docs.amnezia.org/documentation/amnezia-wg/

## Безопасность и ограничения

- Приватный ключ создаётся в браузере и не отправляется Worker.
- Приватный ключ включается в скачанный WireGuard-файл. Храни этот файл как секрет и не публикуй его.
- Worker не возвращает токен регистрации Cloudflare в браузер.
- CORS ограничивает разрешённые браузерные источники, но не является аутентификацией API.
- Используется клиентский endpoint Cloudflare WARP; он не является публичным стабильным API и может измениться или ограничить запросы.
- Создаётся регистрация WARP Free, не WARP+.
- Каждая успешная генерация создаёт новую регистрацию. Не запускай массовую генерацию.
- Регистрация не гарантирует конкретную скорость или доступность во всех сетях.

## Ссылки

- Cloudflare WARP: https://developers.cloudflare.com/warp-client/
- WireGuard: https://www.wireguard.com/
- AmneziaWG: https://docs.amnezia.org/documentation/amnezia-wg/
- Репозиторий: https://github.com/novavpnfree/NOVA-WARP-GENERATOR

NOVA WARP GENERATOR — независимый проект, не связанный с Cloudflare, WireGuard или Amnezia.
