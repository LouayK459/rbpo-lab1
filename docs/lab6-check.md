# Результаты проверки лабораторной работы № 6

Кашмар Люэй Бассам, БАС2401. Студенческий билет: 1БИБ23421.

Дата проверки: **01.12.2026, 01:14–01:30 МСК**. Локальная среда Windows, PowerShell 5.1, Java 21.0.12.1, Spring Boot 4.1.1, PostgreSQL 18.6, Firefox (учебный профиль).

| Проверка | Результат |
|---|---|
| Отпечатки выданных сертификатов | Оба совпали с указанными в LMS: `Course root SHA-256 matches the LMS` и `Course issuing CA SHA-256 matches the LMS`. |
| Выпуск и проверка цепочки | `Validated: 4 certificates, root to server`; `student-ca.crt : OK`, `localhost.crt : OK`. |
| Собственные имена сертификатов | В Firefox подтверждены полные имена RBPO Local Issuer 1БИБ23421 и RBPO Local Service 1БИБ23421. |
| Запуск приложения | PostgreSQL подключён; `Tomcat started on port 8443 (https)`; `Started RbpoLab1Application`. |
| Доверие браузера | В профиль Firefox RBPO-Lab6 импортирован корневой RBPO Root CA. В окне Security браузер отображает защищённое соединение с localhost. |
| Запрос к сервису | GET `https://localhost:8443/lab6/https`: страница содержит `Lab 6: HTTPS OK` и открывается без предупреждения. |
| TLS | Firefox Page Info → Security: TLS 1.3, `TLS_AES_128_GCM_SHA256`, 128 бит. |
| Проверка полей конечного сертификата | SAN: DNS localhost и IP 127.0.0.1; RSA 3072; SHA-256 with RSA Encryption; Certificate Authority: No; Extended Key Usage: Server Authentication. |

## Отпечатки SHA-256

Порядок сертификатов от корня к серверу. Приложены только открытые сертификаты.

| Сертификат | Файл |
|---|---|
| RBPO Root CA | [01-root.crt](lab6-certificates/01-root.crt) |
| RBPO Issuing CA | [02-issuing.crt](lab6-certificates/02-issuing.crt) |
| RBPO Local Issuer 1БИБ23421 | [03-student-ca.crt](lab6-certificates/03-student-ca.crt) |
| RBPO Local Service 1БИБ23421 | [04-localhost.crt](lab6-certificates/04-localhost.crt) |

```text
RBPO Root CA
9A:D6:EC:24:B4:E6:18:A8:2C:4B:F7:E1:9C:8A:F3:F4:E0:22:68:03:A3:97:74:5C:98:79:F7:DC:06:11:36:DF

RBPO Issuing CA
CB:5A:38:65:37:04:ED:D8:FA:96:4E:89:7E:FE:53:C4:9C:BD:1B:5C:C4:E2:88:F3:73:0F:92:FB:FC:76:E6:7F

RBPO Local Issuer 1БИБ23421
A7:F1:2C:37:AE:71:EB:6E:E7:28:6B:06:CF:5E:3C:10:6B:21:4D:A3:E5:E2:DF:69:24:90:6C:36:CD:A3:72:6D

RBPO Local Service 1БИБ23421
75:51:8F:4C:C7:CA:22:F0:D0:ED:93:9C:C6:87:D8:58:6C:11:F9:AB:AE:83:AC:71:69:F5:E6:00:4B:D3:65:3A
```

Конечный сертификат от 30.11.2026 22:05:49 UTC до 14.12.2026 22:05:49 UTC. После истечения срока требуется повторный выпуск. Проверить сертификаты и воспроизвести HTTPS можно по [инструкции](lab6.md).
