# Web personal

Página personal para registrar gym, hábitos, pendientes y finanzas. También es mi portafolio.

**En vivo:** https://myownweb.onrender.com (la primera visita puede tardar un minuto o más, mientras el servidor gratuito despierta). "Ver demo" entra con datos inventados, sin crear cuenta.

## Estado
| Parte | Estado |
|---|---|
| Portafolio | Público, en `/portafolio` |
| Cuentas y login | Funciona |
| Gym, hábitos, pendientes y finanzas | Funcionan, guardan en PostgreSQL |
| Inicio | Funciona: lo de hoy en una pantalla |
| Bot de Telegram | En prueba. La versión de WhatsApp está en pausa |

## Tecnología
Java 21, Spring Boot 4, Spring Security, JPA, Flyway, PostgreSQL 17, Gradle, Docker, y HTML, CSS y JavaScript sin framework.

## Cómo ejecutarlo
Necesitas JDK 21 y Docker.

```bash
git clone https://github.com/JuanJose1809/MyOwnWeb.git
cd MyOwnWeb
docker compose up -d
./gradlew bootRun
```

En Windows usa `gradlew.bat` en lugar de `./gradlew`.
Abre http://localhost:8080. Puedes crear una cuenta o usar "Ver demo" en la pantalla de login.

## Tests
Usan su propia base, para no tocar los datos de la aplicación. Con Docker encendido, créala una sola vez:

```bash
docker compose exec db createdb -U dev web_personal_test
```

Después:

```bash
./gradlew test
```

Para usar otra base en los tests, define `DB_URL_TEST`.

## Esquema de la base
Flyway lo crea y lo actualiza al abrir la aplicación, con los archivos de `src/main/resources/db/migration`. Hibernate solo comprueba que coincida con el código. Un cambio nuevo va en otro archivo (`V2__descripcion.sql`); los ya aplicados no se editan.

Una base creada antes de usar Flyway se adopta una sola vez, con un respaldo hecho y los scripts de `docs/migraciones` ya corridos:

```bash
SPRING_FLYWAY_BASELINE_ON_MIGRATE=true SPRING_FLYWAY_BASELINE_VERSION=1 ./gradlew bootRun
```

## Configuración
En local no hay que configurar nada. Para otra base de datos se usan estas variables de entorno:

| Variable | Valor local |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/web_personal` |
| `DB_USERNAME` | `dev` |
| `DB_PASSWORD` | `solo_local` (solo para desarrollo) |
| `REGISTRO_CODIGO` | vacío: en local cualquiera se registra |

Para publicarla en Render y Neon: `docs/PUBLICACION.md`.

## Cómo se hizo
Desarrollado con Claude Code. Yo defino los requisitos y las reglas de negocio, y reviso el resultado.
La visión está en `docs/VISION.md` y las reglas de cada módulo en `docs/specs/`.
