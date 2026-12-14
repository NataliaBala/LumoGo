# LumoGo Backend

Backend aplikacji mobilnej LumoGo dla biegaczy i osób aktywnych.

## Stack
- Spring Boot
- Spring Web
- Spring Data JPA
- Spring Security
- Spring Validation
- H2 Database (runtime)

## Uruchomienie
### Windows
1. Otwórz terminal w katalogu projektu
2. Uruchom: `run.bat`

### PowerShell
1. Otwórz terminal w katalogu projektu
2. Uruchom: `powershell -ExecutionPolicy Bypass -File .\run.ps1`

Jeśli `mvnw.cmd` w PowerShell nie działa, użyj `run.bat`.

Aplikacja będzie dostępna pod `http://localhost:8080` (oraz na adresie IP serwera, jeśli jest wystawiona z zewnątrz)

Jeśli chcesz, aby backend był dostępny z zewnątrz, upewnij się, że port 8080 jest otwarty w firewallu i serwer nasłuchuje na `0.0.0.0`.

> Backend jest skonfigurowany do nasłuchiwania na `0.0.0.0`, więc frontend na innym urządzeniu może korzystać z `http://<IP_SERWERA>:8080`.

## Docker i PostgreSQL
1. `docker compose up --build`
2. Backend dostępny pod `http://localhost:8080` (lub inny port jeśli zmienisz zmienną `SERVER_PORT`)
3. Dla dostępu z zewnątrz użyj adresu serwera: `http://<IP_SERWERA>:8080/api/health`
4. Baza PostgreSQL dostępna pod `postgresql://postgres:postgres@localhost:5432/lumogo`

## Ngrok
1. Uruchom backend lokalnie (port 8080) lub w Dockerze (port 8080)
2. Otwórz terminal i wpisz: `ngrok http 8080`
3. Skopiuj wygenerowany adres publiczny, np. `https://xxxxxx.ngrok.io`
4. Frontend może korzystać z tego adresu dla połączeń do API

## Swagger
- UI Swagger: `http://localhost:8080/swagger-ui/index.html`
- API docs: `http://localhost:8080/v3/api-docs`

## Endpoints

Endpointy oznaczone 🔒 wymagają nagłówka `Authorization: Bearer <token>`.
Token zwracają `register` i `login` (ważny 30 dni, `JWT_TTL_DAYS`). Użytkownik jest brany z tokena,
nie z parametru `email`.

- `GET /api/health` – health check
- `GET /api/conditions/today?lat={lat}&lon={lon}` – bieżąca pogoda, AQI i ocena 0–100. Dla zalogowanego użytkownika zwraca `temperature` i `temperatureUnit` zgodnie z preferencją; `temperatureC` pozostaje dla kompatybilności.
- `GET /api/weather/forecast?lat={lat}&lon={lon}` – 7-dniowa prognoza dzienna (domyślnie: Warszawa).
  Zwraca `latitude`, `longitude` oraz tablicę `forecast` z polami `date`, `weatherCode`,
  `maxTemperatureC`, `minTemperatureC`, `maxTemperature`, `minTemperature`, `temperatureUnit`,
  `precipitationProbabilityMax`, `sunrise`, `sunset` i `windSpeedMaxKmh`. Pola `*C` są zawsze w °C,
  a ogólne pola temperatury uwzględniają preferencję konta.
- `GET /api/conditions/best-window?lat={lat}&lon={lon}&date=2026-11-10&durationMinutes=30` – najlepsze okno
  na aktywność w danym dniu (od dziś do 4 dni naprzód, start o pełnej godzinie 6:00–22:00, uwzględnia szansę opadów).
  `temperature` i `temperatureUnit` uwzględniają preferencję zalogowanego użytkownika; `temperatureC` pozostaje w °C.
- `GET /api/recommendations/lumo?lat={lat}&lon={lon}&date=2026-11-10&durationMinutes=30` – dynamiczna rekomendacja Lumo z tekstem rekomendacji oraz wyliczonym oknem, oceną i warunkami pogodowymi; tekst i pola `temperature`/`temperatureUnit` uwzględniają preferencję konta, a `temperatureC` pozostaje w °C
- `POST /api/auth/register` – rejestracja, zwraca token oraz `id` i `gender`
  - `{ "email": "anna@example.com", "firstName": "Anna", "gender": "Woman", "password": "Haslo!23" }`
  - `lastName`, `gender` i `passwordConfirm` opcjonalne (`gender: "-"` = nie podano);
    hasło: min. 8 znaków, wielka litera, znak specjalny
- `POST /api/auth/login` – `{ "email": "anna@example.com", "password": "Haslo!23" }`, zwraca token
- `POST /api/auth/google` – `{ "idToken": "<Google ID token>" }`; loguje istniejące konto o zweryfikowanym e-mailu albo tworzy nowe, bez duplikowania adresu. Wymaga `GOOGLE_CLIENT_ID` zgodnego z audiencją tokena
- Odpowiedź rejestracji/logowania zawiera `token`, `refreshToken` oraz `expiresIn` (sekundy).
  Gdy JWT wygaśnie, wyślij `POST /api/auth/refresh` z `{ "refreshToken": "..." }`;
  zwrócony refresh token zastępuje poprzedni i jest rotowany przy każdym użyciu.
- `POST /api/auth/forgot-password` – `{ "email": "anna@example.com" }`, wysyła jednorazowy link resetu (ważny 30 minut); odpowiedź nie ujawnia, czy konto istnieje
- `POST /api/auth/reset-password` – `{ "token": "...", "newPassword": "Nowe!haslo" }`, resetuje hasło i unieważnia token
- 🔒 `POST /api/calendar/oauth/exchange` – `{ "authorizationCode": "<serverAuthCode>" }`; wymienia kod Google na tokeny i zapisuje je zaszyfrowane
- 🔒 `GET /api/calendar/status` – zwraca `connected` i `accessTokenExpiresAt`
- 🔒 `GET /api/calendar/busy?timeMin=2026-12-08T00:00:00Z&timeMax=2026-12-09T00:00:00Z` – zwraca `{ "busy": [{ "start": "...", "end": "..." }] }` dla głównego kalendarza; zakres do 31 dni
- 🔒 `DELETE /api/calendar` – odłącza kalendarz i usuwa zapisane tokeny
- 🔒 `GET /api/auth/profile`, 🔒 `PUT /api/auth/profile` (`firstName`, `lastName`, `gender`) – profil
- 🔒 `POST /api/auth/change-password` – `{ "currentPassword": "...", "newPassword": "..." }`, 204
- 🔒 `DELETE /api/auth/account` – usuwa konto, plany i preferencje (wymóg Google Play), 204
- 🔒 `GET /api/plans`, 🔒 `POST /api/plans`, 🔒 `DELETE /api/plans/{id}` – zapisane plany (tylko własne); odpowiedź zawiera `completed`
- 🔒 `POST /api/plans/{id}/complete` – potwierdź wykonanie własnego planu z Home; operacja jest idempotentna, opcjonalne `{ "activityDate": "2026-12-09" }` pozwala skorygować datę wykonania, domyślnie używana jest data planu
- 🔒 `GET /api/activities`, 🔒 `POST /api/activities` – dziennik wykonanych aktywności (plus). Przykładowy wpis: `{ "activityEmoji": "🏃", "activityLabel": "Running", "activityDate": "2026-12-09" }`; można uzupełnić datę wstecz, nie można podać daty z przyszłości
- 🔒 `GET /api/preferences`, 🔒 `PUT /api/preferences` – `{ "defaultDuration": 30, "favoriteActivities": "walking,running", "temperatureUnit": "C" }`; jednostka temperatury `C` lub `F` (domyślnie `C`)
- `GET /api/content/faq`, `GET /api/content/privacy` – treści z `src/main/resources/content/*.json`
  (polityka prywatności to **szkic do weryfikacji**: uzupełnij administratora danych)
- `GET /api/interests/options` – lista zainteresowań
- 🔒 `GET /api/interests/user`, 🔒 `POST /api/interests` (`{ "interests": ["Bieganie", "Spacer"] }`)
- 🔒 `GET /api/widget/status` – zwraca aktualny streak liczony po unikalnych dniach z wykonanymi aktywnościami; sam zapis planu nie liczy się do serii. Streak trwa do dziś lub wczoraj i uzupełnia się po dodaniu brakującego wpisu wstecz

Błędy mają pole `code` do tłumaczenia w aplikacji: `EMAIL_TAKEN` (409), `INVALID_CREDENTIALS` (401),
`VALIDATION_ERROR` (400), `USER_NOT_FOUND` (404), `NO_CHANGES` (400). Pole `message` jest po polsku.

## Zmienne środowiskowe

| Zmienna | Domyślnie | Uwagi |
|---|---|---|
| `JWT_SECRET` | sekret deweloperski | **na serwerze obowiązkowo własny**, min. 32 znaki (`openssl rand -base64 48`) |
| `JWT_TTL_DAYS` | 30 | ważność tokena |
| `JWT_REFRESH_TTL_DAYS` | 90 | maksymalna ważność refresh tokena; przy zmianie/resetowaniu hasła refresh tokeny są unieważniane |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | – | SMTP wymagane do wysyłania linków resetu |
| `MAIL_FROM` | `no-reply@lumogo.app` | adres nadawcy resetu hasła |
| `PASSWORD_RESET_URL` | `lumogo://reset-password` | deep link obsługiwany przez aplikację mobilną |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | – | OAuth Web client ID musi odpowiadać audiencji Google ID tokena; client secret pozostaje wyłącznie w backendzie |
| `GOOGLE_REDIRECT_URI` | `postmessage` | musi pasować do przepływu `serverAuthCode` i konfiguracji klienta Google |
| `GOOGLE_TOKEN_ENCRYPTION_KEY` | pusty (fallback do `JWT_SECRET`) | ustaw osobny, stabilny sekret min. 32 znaki; szyfruje tokeny Google w bazie |
| `SPRING_DATASOURCE_*` | H2 w pamięci | Postgres: patrz docker-compose |
| `H2_CONSOLE_ENABLED` | false | tylko lokalnie |

Aplikacja mobilna musi pobierać `serverAuthCode` dla skonfigurowanego `GOOGLE_CLIENT_ID` i żądać zakresu
`https://www.googleapis.com/auth/calendar.readonly`. Backend wymienia `authorizationCode`; aplikacja nie
przesyła access tokenów ani client secret. Przed użyciem na wdrożeniu ustaw poprawne Google OAuth credentials,
`GOOGLE_REDIRECT_URI` zgodne z autoryzacją oraz trwały `GOOGLE_TOKEN_ENCRYPTION_KEY`. Zmiana klucza szyfrowania
uniemożliwia odszyfrowanie wcześniej zapisanych połączeń; użytkownicy będą musieli połączyć kalendarz ponownie.
