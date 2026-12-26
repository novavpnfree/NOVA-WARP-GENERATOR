# NOVA WARP GENERATOR

Адаптивный сайт для создания новой регистрации Cloudflare WARP Free и локальной сборки WireGuard-конфигурации.

## Файлы проекта

- `index.html` — сайт и генератор конфигурации.
- `worker/index.js` — серверная часть для регистрации устройства в Cloudflare WARP.
- `worker/wrangler.toml` — настройки Cloudflare Worker.
- `.nojekyll` — отключает обработку сайта Jekyll.

## Публикация сайта на GitHub Pages

Сайт — обычный статический HTML, поэтому для него не нужен GitHub Actions. Публикация выполняется непосредственно из ветки `main`.

1. Открой репозиторий **Settings → Pages**.
2. В поле **Source** выбери **Deploy from a branch**.
3. В поле **Branch** выбери `main`.
4. В папке выбери `/ (root)`.
5. Нажми **Save**.

После публикации сайт будет доступен по адресу:

https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

Если GitHub показывает сообщение о сборке, подожди несколько минут и обнови страницу Pages.

## Настройка API для генератора

GitHub Pages не запускает серверный JavaScript. Для регистрации WARP нужен отдельный Cloudflare Worker.

1. Открой Cloudflare Dashboard → Workers & Pages.
2. Создай Worker с именем `nova-warp-generator-api`.
3. Открой редактор кода Worker.
4. Полностью замени код содержимым файла `worker/index.js`.
5. Нажми **Deploy**.
6. Скопируй адрес Worker вида `https://имя.аккаунт.workers.dev`.
7. Открой опубликованный сайт, вставь адрес в поле **Worker URL** и нажми **Сохранить адрес**.

Можно развернуть Worker через Wrangler из папки `worker`:

```bash
npx wrangler login
npx wrangler deploy
```

Если адрес сайта изменится, добавь его origin в список `ALLOWED_ORIGINS` в `worker/index.js` и повторно разверни Worker.

## Приватность

- Приватный X25519-ключ создаётся в браузере.
- На Worker отправляется только публичный ключ и выбранный тип устройства.
- Worker обращается к endpoint регистрации Cloudflare.
- Токен регистрации не возвращается браузеру.
- Готовый WireGuard-конфиг собирается локально и не сохраняется сайтом на сервере.

## Важные ограничения

- Используется клиентский endpoint Cloudflare WARP; это не публичный стабильный API, и Cloudflare может менять его или ограничивать частоту запросов.
- Генератор создаёт регистрацию WARP Free. Он не предоставляет WARP+.
- Не запускай массовую генерацию регистраций.
- Успешная регистрация не гарантирует определённую скорость или доступность во всех сетях.
- Не публикуй созданный конфиг: он содержит приватный ключ WireGuard.

## Ссылки

- Cloudflare WARP: https://developers.cloudflare.com/warp-client/
- WireGuard: https://www.wireguard.com/quickstart/
- Исходный код проекта: https://github.com/novavpnfree/NOVA-WARP-GENERATOR

NOVA WARP GENERATOR — независимый проект, не связанный с Cloudflare или WireGuard.
