# NOVA WARP GENERATOR

Адаптивный генератор конфигураций Cloudflare WARP Free в формате WireGuard. Интерфейс работает на GitHub Pages, регистрация устройства выполняется отдельным Cloudflare Worker.

## Сайт

https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

## Что умеет сайт

- Создаёт новую пару X25519 в браузере.
- Отправляет Worker только публичный ключ, выбранную платформу и подтверждение условий.
- Получает параметры регистрации Cloudflare WARP.
- Собирает WireGuard-конфиг прямо в браузере.
- Позволяет скопировать конфиг или скачать файл \`.conf\`.
- Поддерживает Android, Windows, Linux, macOS и iOS.
- Позволяет выбрать MTU, DNS, Keepalive и Allowed IPs.
- Адаптируется под телефоны и компьютеры без внешних библиотек и тяжёлых изображений.

## Уже настроенный Worker

В сайт заранее добавлен адрес NOVA Worker:

\`\`\`text
https://nova-warp-generator-api.ivanbabov14.workers.dev
\`\`\`

Открывай сайт и используй генератор. Менять адрес нужно только при переносе API на другой Worker. Введённый адрес сохраняется локально в браузере.

## Файлы проекта

- \`index.html\` — сайт, интерфейс и генератор WireGuard-конфигурации.
- \`favicon.svg\` — значок NOVA.
- \`manifest.webmanifest\` — параметры установки сайта на поддерживаемые устройства.
- \`worker/index.js\` — API регистрации Cloudflare WARP.
- \`worker/wrangler.toml\` — настройки Cloudflare Worker.
- \`.nojekyll\` — отключает обработку сайта Jekyll.

## Публикация GitHub Pages

1. Открой **Settings → Pages**.
2. В **Source** выбери **Deploy from a branch**.
3. В **Branch** выбери \`main\`.
4. В каталоге выбери \`/ (root)\`.
5. Нажми **Save**.

GitHub Pages публикует обычные статические файлы из корня ветки \`main\`.

## Cloudflare Worker

Сайт уже указывает на действующий Worker. Если нужно пересоздать или обновить API:

1. Открой Cloudflare Dashboard → **Workers & Pages**.
2. Открой Worker с именем \`nova-warp-generator-api\`.
3. Нажми **Edit code**.
4. Полностью замени содержимое редактора файлом \`worker/index.js\`.
5. Нажми **Deploy**.

В Worker доступны:
- \`GET /health\` — проверка состояния API.
- \`POST /api/register\` — регистрация WARP.

Разрешённый origin сайта: \`https://novavpnfree.github.io\`. Если адрес GitHub Pages изменится, обнови \`ALLOWED_ORIGINS\` и повторно опубликуй Worker.

Альтернативное развертывание через Wrangler из каталога \`worker\`:

\`\`\`bash
npx wrangler login
npx wrangler deploy
\`\`\`

## Приватность и безопасность

- Приватный ключ генерируется локально в браузере.
- Приватный ключ не отправляется Worker и не сохраняется в localStorage.
- Приватный ключ включается в итоговый файл WireGuard, поэтому сам файл нужно хранить как секрет.
- Worker не возвращает токен регистрации Cloudflare.
- CORS ограничивает браузерные запросы разрешёнными origin, но сам по себе не является аутентификацией API.

## Ограничения

- Используется клиентский endpoint Cloudflare WARP; это не публичный стабильный API. Cloudflare может изменить его или ограничить запросы.
- Генератор создаёт регистрацию WARP Free. WARP+ не предоставляется.
- Каждая успешная генерация создаёт отдельную регистрацию.
- Успешная регистрация не гарантирует конкретную скорость или доступность во всех сетях.
- Не публикуй готовые конфигурации: они содержат приватный ключ.

## Документация

- Cloudflare WARP: https://developers.cloudflare.com/warp-client/
- WireGuard: https://www.wireguard.com/
- GitHub: https://github.com/novavpnfree/NOVA-WARP-GENERATOR

NOVA WARP GENERATOR — независимый проект, не связанный с Cloudflare или WireGuard.
