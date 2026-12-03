# Лабораторная работа № 6: цепочка сертификатов и HTTPS

**Студент:** Кашмар Люэй Бассам, БАС2401. Номер студенческого билета: 1БИБ23421.

Работа выполнена на основе ветки `lab5`. Приложение использует PostgreSQL, прежние правила авторизации и JWT. HTTPS включён в `src/main/resources/application.yml`.

[Задание](https://github.com/MatorinFedor/RBPO-ZIOVPO-2026/blob/master/files/zadanie6.pdf) · [Теория](https://github.com/MatorinFedor/RBPO-ZIOVPO-2026/blob/master/files/https_info.md) · [Результаты проверки](lab6-check.md)

## 1. Цепочка сертификатов

| Уровень | Сертификат | Назначение |
|---|---|---|
| 1 | RBPO Root CA | Выданный корневой CA, точка доверия в браузере |
| 2 | RBPO Issuing CA | Выданный промежуточный CA, подписан корневым CA |
| 3 | RBPO Local Issuer 1БИБ23421 | Собственный промежуточный CA, подписан выданным CA |
| 4 | RBPO Local Service 1БИБ23421 | Конечный сертификат HTTPS-сервера, подписан собственным CA |

Утилита [LocalTls.java](../tools/lab6/LocalTls.java) сверяет отпечатки выданных сертификатов с LMS, генерирует пары ключей RSA 3072 бит и запросы CSR, подписывает собственный CA и серверный сертификат, формирует цепочку PKCS12 и проверяет её средствами PKIX. Для собственного CA заданы `CA:true`, `pathLen:0`, `keyCertSign`, `cRLSign` и ограничения имён на localhost/127.0.0.1. Для сервера заданы `CA:false`, SAN `localhost` и `127.0.0.1`, Extended Key Usage — серверная аутентификация.

## 2. Выпуск и проверка

Требуется JDK 21. Команды выполнять в корне проекта. Повторно выпускать сертификаты для обычного запуска не нужно. Если сертификаты уже выпущены, достаточно проверить цепочку:

```powershell
java .\tools\lab6\LocalTls.java check
```

Первичный выпуск или обновление в Windows выполняется следующим образом. Номер 1БИБ23421 передаётся в UTF-8 в шестнадцатеричном виде, чтобы избежать замены кириллицы при чтении консоли:

```powershell
java .\tools\lab6\LocalTls.java repair-card 31d091d098d0913233343231
```

Утилита запросит пароль учебного хранилища (пункт 1 задания PDF) и два разных собственных пароля длиной не менее 12 символов: для промежуточного CA и для серверного PKCS12. Каждый собственный пароль вводится дважды. При успешном повторном выпуске прежняя папка переносится в резервную папку, а новая цепочка сохраняется после проверки подписей и имён сертификатов. Ожидаемые сообщения: `Validated: 4 certificates`, `student-ca.crt : OK`, `localhost.crt : OK`.

Хранилища и закрытые ключи расположены вне проекта, в `$HOME\rbpo-lab6-private`. Только открытые сертификаты фактического выпуска приложены в [lab6-certificates](lab6-certificates/). Отпечатки двух собственных сертификатов при повторном выпуске изменятся.

## 3. Запуск приложения

Используется уже настроенная база `rbpo_lab4`, роль `rbpo_lab4_app`, схема `delivery` и таблицы из работ 4–5. JDK 21; Maven Wrapper из репозитория.

```powershell
$env:DB_URL = "jdbc:postgresql://127.0.0.1:5432/rbpo_lab4"
$env:DB_USERNAME = "rbpo_lab4_app"
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Database password' -AsSecureString)).Password
if (-not $env:JWT_SECRET) {
    $env:JWT_SECRET = [Environment]::GetEnvironmentVariable('JWT_SECRET', 'User')
}
if (-not $env:JWT_SECRET) {
    $jwtBytes = New-Object byte[] 32
    $jwtRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $jwtRandom.GetBytes($jwtBytes) } finally { $jwtRandom.Dispose() }
    $env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)
}
$env:LAB6_TLS_KEYSTORE = [uri]::new((Resolve-Path "$HOME\rbpo-lab6-private\issued\server.p12").Path).AbsoluteUri
$env:LAB6_TLS_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Server keystore password' -AsSecureString)).Password
.\mvnw.cmd spring-boot:run
```

При первом подключении без сохранённого JWT_SECRET создаётся случайный ключ для текущего запуска. Для работы со старыми JWT нужно использовать прежний ключ из соответствующей среды. Приложение слушает `127.0.0.1:8443`; Tomcat выводит `Tomcat started on port 8443 (https)`. Пароли не записываются в исходный код.

## 4. Доверие в браузере и проверка HTTPS

Создать отдельный учебный профиль Firefox через `about:profiles`. В нём открыть настройки конфиденциальности и безопасности, затем Certificates → Manage certificates → Authorities → Import. Импортировать только открытый корневой сертификат `$HOME\rbpo-lab6-private\course-root-ca.crt`; отметить доверие для идентификации сайтов. Системное хранилище и обычный профиль браузера не изменять.

Открыть [https://localhost:8443/lab6/https](https://localhost:8443/lab6/https). Ожидается ответ `Lab 6: HTTPS OK` без предупреждения о сертификате. В информации о защищённом соединении открыть сертификат и убедиться, что показаны все четыре уровня. При завершении проверки удалить доверие к учебному корню из учебного профиля.

Открытые сертификаты, точные отпечатки и результаты на Windows приведены в [lab6-check.md](lab6-check.md).
