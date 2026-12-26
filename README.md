# NOVA WARP GENERATOR 2.0

Адаптивный генератор конфигураций Cloudflare WARP Free в формате стандартного WireGuard.

## Сайт

https://novavpnfree.github.io/NOVA-WARP-GENERATOR/

## Возможности

- Создание X25519-ключей в браузере.
- Передача Worker только публичного ключа.
- Настройка устройства, MTU, DNS, Keepalive и Allowed IPs.
- DNS-пресеты: Cloudflare, Яндекс DNS (один общий вариант), Google Public DNS, Quad9 и AdGuard.
- Ручной ввод IPv4/IPv6 DNS-адресов.
- Скачивание `.conf` и копирование полного профиля.
- Предпросмотр скрывает приватный ключ до нажатия отдельной кнопки.
- История последних 10 наборов настроек хранится только в текущем браузере; приватные ключи и содержимое конфигов в историю не попадают.
- Пошаговый интерфейс, диагностика после импорта и адаптивный glass/winter-дизайн.

## API

Сайт использует Cloudflare Worker:

```text
https://nova-warp-generator-api.ivanbabov14.workers.dev
```

Адрес можно изменить в блоке API на сайте.

## DNS

В поле DNS конфигурации WireGuard указываются IP-адреса резолверов, а не URL DoH/DoT. DNS помогает преобразовывать домены в IP-адреса, но не изменяет VPN-протокол и не гарантирует доступность ресурсов в сети с ограничениями.

## Ограничения протокола

Проект генерирует стандартный Cloudflare WARP / WireGuard профиль. Он не экспортирует профили AmneziaWG и не добавляет параметры обфускации или обхода региональных ограничений сервисов.

## Безопасность

- Приватный ключ создаётся и обрабатывается в браузере.
- Приватный ключ не передаётся Worker.
- Файл `.conf` содержит приватный ключ: храни его как секрет и не публикуй.
- История хранит только выбранные параметры, без ключей, конфигов и идентификаторов регистрации.
- Используемый клиентский endpoint Cloudflare может меняться и не является публичным стабильным API.
- Генератор создаёт WARP Free, не WARP+.

## Публикация

GitHub Pages: **Settings → Pages → Deploy from a branch → main → /(root)**.

Cloudflare Worker обновляется отдельно: **Workers & Pages → nova-warp-generator-api → Edit code → вставить worker/index.js → Deploy**.

## Документация

- Cloudflare WARP: https://developers.cloudflare.com/warp-client/
- WireGuard: https://www.wireguard.com/

NOVA WARP GENERATOR — независимый проект, не связанный с Cloudflare или WireGuard.
