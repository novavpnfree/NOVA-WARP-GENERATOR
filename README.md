# NOVA WARP GENERATOR

Адаптивный генератор конфигураций Cloudflare WARP Free в формате WireGuard. Интерфейс работает на GitHub Pages, регистрация устройства выполняется отдельным Cloudflare Worker.

## Сайт

https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

## Возможности

- Создание пары X25519 в браузере с WireGuard-совместимым представлением приватного ключа.
- Передача Worker только публичного ключа, типа устройства и отметки о принятии условий.
- Сборка WireGuard-конфига в браузере.
- Выбор DNS-пресета или ввод собственных IPv4/IPv6 DNS-серверов.
- Настройка MTU, Keepalive и Allowed IPs.
- Скачивание файла \`.conf\` и копирование конфига.
- Поддержка Android, Windows, Linux, macOS и iOS.
- Адаптивный интерфейс без тяжёлых внешних библиотек.

## Настроенный Worker

Сайт заранее использует NOVA Worker:

\`\`\`text
https://nova-warp-generator-api.ivanbabov14.workers.dev
\`\`\`

Адрес можно изменить в интерфейсе сайта. Новое значение сохраняется только в локальном хранилище текущего браузера.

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

## DNS

В генераторе доступны готовые пресеты Cloudflare, Google и Quad9, а также поле собственного DNS. Можно указать до четырёх IPv4/IPv6-адресов через запятую.

## Важное ограничение по AmneziaWG

Этот проект создаёт конфигурацию **Cloudflare WARP / обычный WireGuard**. Он не создаёт AmneziaWG-конфиги.

AmneziaWG 1.0, 1.5, 2.0 и 3.1 — версии отдельного протокола. Для реального AWG-подключения необходим сервер, на котором установлен совместимый вариант AmneziaWG, и соответствующие серверные параметры. Выбор версии AWG не может превратить Cloudflare WARP endpoint в AWG-сервер. Поэтому сайт явно показывает это ограничение, а не выдаёт заведомо несовместимый файл.

Справка Amnezia:
https://docs.amnezia.org/documentation/instructions/new-amneziawg-selfhosted/

## Безопасность и ограничения

- Приватный ключ создаётся в браузере и не отправляется Worker.
- Приватный ключ включается в скачанный WireGuard-файл. Храни этот файл как пароль и не публикуй его.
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
