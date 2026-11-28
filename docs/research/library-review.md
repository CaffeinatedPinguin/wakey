# Przegląd: własny kod czy gotowa biblioteka (2026-11-28)

Raport przeglądu serwera i frontendu po etapie 1d (limity i sesje). Sprawdza, gdzie własny kod można zastąpić sprawdzoną biblioteką według zasady z [0002](../decisions/0002-stack.md): rzeczy nietrywialne albo wrażliwe na bezpieczeństwo robi biblioteka, trywialne robimy sami. Raport rekomenduje, a decyzje zapisują ADR-y ([0002](../decisions/0002-stack.md), [0006](../decisions/0006-api-contract.md)).

## 1. Limity żądań (decyzja: Bucket4j)

Pierwsza wersja limitów była własnym token bucketem: `LinkedHashMap` w trybie LRU pod jedną globalną blokadą, z ograniczeniem `max-keys`. Sam algorytm był poprawny. Problemy:

1. **IP klienta za reverse proxy.** Filtr limitu logowania brał `getRemoteAddr()`, a konfiguracja nie włączała obsługi nagłówków proxy. Za proxy wszyscy klienci dzieliliby jeden bucket, a jedna osoba zablokowałaby logowanie wszystkim. Biblioteka limitów tego nie naprawia. Naprawa to wbudowany `RemoteIpValve` Tomcata (Spring Boot 4.2: `server.request.header.forwarded.strategy: web-server`, `server.tomcat.remoteip.internal-proxies`). Szczegóły w [0006](../decisions/0006-api-contract.md).
2. **Stan w pamięci jednej instancji.** Przy kilku instancjach limit rośnie N razy. Bucket4j ma backend PostgreSQL (`bucket4j_jdk17-postgresql`), więc wspólny limit nie wymaga Redisa ([0008](../decisions/0008-postgresql-only.md)).
3. **Ręczne LRU.** Zalanie nowymi kluczami (np. adresami IPv6) wypycha stan aktywnych kluczy i zeruje im limity. Do tego jedna blokada obsługuje wszystkie żądania API. Caffeine (W-TinyLFU) lepiej znosi takie zalanie, a klucz logowania dla IPv6 to prefiks /64.

| Opcja | Ocena |
|---|---|
| **Bucket4j** (Apache-2.0, 8.23.0 z 2026-11-22, aktywny, ok. 2,8 tys. gwiazdek) | Token bucket z backendami: Caffeine w pamięci, PostgreSQL dla kilku instancji. Własny zegar przez `TimeMeter`. **Wybrane.** |
| Resilience4j `RateLimiter` | Limiter bez kluczy, chroni wywołania wychodzące. Nie pasuje do limitu per adres albo przestrzeń. |
| Redis (np. Bucket4j z Lettuce) | Dokłada usługę, a stack zakłada self-host bez dodatkowych usług i tylko PostgreSQL. |

Port `RateLimiter`, rekordy `Decision` i `RateLimit`, filtry i odpowiedź 429 z `Retry-After` zostają. Zmienia się tylko adapter w `ratelimit/internal`. Dokładne nazwy klas Bucket4j (menedżer proxy Caffeine i PostgreSQL) trzeba sprawdzić w artefakcie wybranej wersji, zanim powstanie kod.

## 2. Pozostałe miejsca

| Miejsce | Stan | Rekomendacja |
|---|---|---|
| `leadership` (lease lidera) | własna tabela z fencing tokenem | Zostaje. ShedLock i `JdbcLockRegistry` nie mają fencingu ([0002](../decisions/0002-stack.md)). |
| `messaging` (kolejka między rolami) | własny outbox na tabeli | Zostaje. Blokada licznika musi zwalniać się przy `COMMIT`, a gotowe blokady opierają się na TTL ([0005](../decisions/0005-server-architecture.md)). Zamiana na zewnętrzną kolejkę to nowy adapter. |
| Maksymalny wiek sesji | mały filtr | Zostaje. Spring Session nie ma bezwzględnego wieku sesji ([0006](../decisions/0006-api-contract.md)). |
| Lista sesji i „wyloguj wszędzie” | Spring Session `FindByIndexNameSessionRepository` | Już korzysta z gotowego rozwiązania. |
| Sekrety tokenów API | SHA-256 z 256 losowych bitów | Zostaje. Przy losowym sekrecie tej długości wolny hash (bcrypt, Argon2) nic nie daje. |
| Kursor stronicowania (`CursorCodec`, limit strony) | trywialny kod | Zostaje. Do sprawdzenia: czy scroll API Spring Data (`Window`, `ScrollPosition`) działa w Spring Data JDBC wersji z Boot 4.2. Jeśli tak, można zastąpić ręczne zapytania keyset. |
| Problem Details i 429 | `HandlerExceptionResolver` Springa | Już korzysta z gotowego rozwiązania. |
| Klient API frontendu (`generate-api.mjs`, ok. 370 linii, plus axios) | openapi-typescript i własny generator `contract.ts` | Kandydat do oceny: `openapi-fetch` (MIT, ten sam projekt co openapi-typescript) daje typowane wywołania po ścieżce bez własnego `contract.ts`. Koszt: zamiana axiosa i jego interceptorów (401, Problem Details, anulowanie, CSRF) na middleware fetch. Generowanie `enums.ts` i `limits.ts` zostaje własne. |

## Źródła

- Bucket4j: https://github.com/bucket4j/bucket4j, artefakty `com.bucket4j:bucket4j_jdk17-*` w Maven Central (8.23.0).
- Właściwości Spring Boot 4.2.0: metadane `spring-boot-web-server` i `spring-boot-tomcat` (`server.request.header.forwarded.strategy`, `server.tomcat.remoteip.*`; `server.forward-headers-strategy` przestarzała od 4.2.0).
- openapi-fetch: https://github.com/openapi-ts/openapi-typescript (pakiet `openapi-fetch` 0.17.0).
