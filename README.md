# NOVA WARP GENERATOR

Веб-сайт для регистрации нового устройства Cloudflare WARP Free и локальной сборки WireGuard-конфигурации.

## Что находится в репозитории

- index.html — адаптивный сайт и генератор.
- worker/index.js — Cloudflare Worker API для регистрации WARP.
- worker/wrangler.toml — настройки публикации Worker.
- .github/workflows/pages.yml — автоматическая публикация на GitHub Pages.

## 1. Публикация сайта

1. Открой Settings → Pages в репозитории.
2. В разделе Build and deployment выбери Source: GitHub Actions.
3. После коммита workflow Pages опубликует сайт по адресу:
   https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

## 2. Развёртывание API Worker

GitHub Pages размещает статические файлы, но не выполняет серверный код. Поэтому генератор использует отдельный небольшой Worker.

1. Открой Cloudflare Dashboard → Workers & Pages → Create → Worker.
2. Создай Worker с именем nova-warp-generator-api.
3. Открой Edit code и полностью замени содержимое кодом из файла worker/index.js.
4. Нажми Deploy и скопируй адрес вида https://nova-warp-generator-api.<твой-аккаунт>.workers.dev.
5. Открой сайт NOVA WARP GENERATOR, вставь адрес в поле Worker URL в блоке «API подключения» и нажми «Сохранить адрес».

Альтернативно Worker можно опубликовать через Wrangler из папки worker:

    npx wrangler login
    npx wrangler deploy

Если адрес сайта изменится, добавь новый origin в массив ALLOWED_ORIGINS файла worker/index.js и разверни Worker повторно.

## Приватность

1. Браузер создаёт X25519-ключевую пару через Web Crypto.
2. На Worker отправляется только открытый (публичный) ключ и тип устройства.
3. Worker обращается к клиентскому endpoint регистрации WARP.
4. Worker возвращает только адреса интерфейса, публичный ключ Peer и endpoint. Токен регистрации и учётные данные отбрасываются.
5. Приватный ключ и готовый .conf формируются в браузере. Сайт не сохраняет приватный ключ в localStorage и не отправляет его Worker.

Адрес Worker хранится в localStorage браузера. Конфигурация остаётся в памяти страницы; скачай файл до закрытия вкладки.

## Ограничения

- Регистрация использует клиентский endpoint Cloudflare WARP, применяемый клиентами WARP. Это не публичный стабильный API для сторонних приложений: Cloudflare может изменить его или ограничить частоту регистраций.
- Создаётся WARP Free. Для WARP+ требуется действующая лицензия.
- Успешная регистрация не является тестом скорости и не гарантирует доступность из каждой сети.
- Не запускай массовую генерацию: Cloudflare может ограничить частые регистрации.
- Worker не является универсальным CORS-прокси: он принимает только один маршрут и только с разрешённого origin сайта.

## Ссылки

- Cloudflare WARP Client: https://developers.cloudflare.com/warp-client/
- WireGuard Quick Start: https://www.wireguard.com/quickstart/
- Пример browser-based WARP registration flow: https://github.com/lanrat/wireguard-warp-generator

NOVA WARP GENERATOR — независимый проект, не связанный с Cloudflare или WireGuard.
