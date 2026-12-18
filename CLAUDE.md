# Web personal

Lee `docs/VISION.md` para el panorama y `docs/specs/<modulo>.md` antes de programar un módulo.

## Tecnología
Spring Boot, Java 21, Gradle, PostgreSQL, HTML/CSS/JS servido por Spring.

## Comandos
- Base de datos local: `docker compose up -d` (puerto 5433)
- Tests: `./gradlew test`
- Aplicación: `./gradlew bootRun`

## Reglas
- Trabaja un solo módulo a la vez, según el orden de `docs/VISION.md`.
- No programes si la especificación del módulo tiene COMPLETAR. Dile a JuanJo qué falta.
- Los tests de `src/test/` los escribe JuanJo.
- Toda consulta filtra por el usuario que inició sesión. Nunca aceptes el id del usuario desde el navegador.
- El repo y la demo son públicos: solo datos inventados. Claves en variables de entorno.
- No uses alert, confirm ni prompt del navegador.
- Guarda las fechas según la hora de Colombia (America/Bogota).
- Si falta una regla de negocio, pregunta. No la inventes.
