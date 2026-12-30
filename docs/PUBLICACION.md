# Publicar en internet

La web corre en Render y la base de datos en Neon, los dos en su plan gratuito. Límites consultados el 29 de diciembre de 2026.

Publicada desde ese día en https://myownweb.onrender.com.

## Pasos, una sola vez
1. **Neon.** Crea una cuenta en https://neon.com y un proyecto en la región AWS US East 1 (N. Virginia). En "Connect", apaga "Connection pooling" y deja a mano el host, la base, el usuario y la contraseña.
2. **Render.** Crea una cuenta en https://render.com con GitHub y dale acceso solo a `MyOwnWeb`.
3. En Render: New > Web Service > `MyOwnWeb`. Elige Docker, rama `main`, región Virginia y plan Free. En "Advanced", pon `/portafolio` en "Health Check Path". Agrega estas cuatro variables:

| Variable | Qué va |
|---|---|
| `DB_URL` | `jdbc:postgresql://HOST/BASE?sslmode=require&channelBinding=require` |
| `DB_USERNAME` | el usuario de Neon |
| `DB_PASSWORD` | la contraseña de Neon |
| `REGISTRO_CODIGO` | un código de invitación largo, de 16 caracteres o más, que no uses en otra parte |

`DB_URL` no es el texto que copia Neon: empieza por `jdbc:`, no lleva usuario ni contraseña, y dice `channelBinding`, no `channel_binding`.

Así se creó el servicio actual. La otra forma es New > Blueprint, que lee `render.yaml` y solo pide las variables. Un servicio creado a mano no lee ese archivo: sus ajustes se cambian en el panel de Render.

4. Al terminar, abre la dirección `.onrender.com`, entra a la demo y crea tu cuenta con el código.

La primera vez, Flyway crea las tablas en la base vacía, y la aplicación agrega los grupos musculares y la cuenta demo.

Para el bot, agrega también `TELEGRAM_TOKEN`, con el token que da @BotFather. Es opcional: sin él, la web funciona igual (ver `docs/specs/telegram.md`).

Estos valores solo se escriben en Render: nunca en el repositorio ni en un chat. Para cambiar uno después: servicio > Environment. Cambiar el código de invitación no afecta las cuentas ya creadas.

## Qué esperar del plan gratuito
- **Se duerme.** Tras 15 minutos sin visitas, Render apaga la web. La siguiente visita espera cerca de un minuto o más, y hay que iniciar sesión de nuevo.
- **Render:** 750 horas y 5 GB de tráfico al mes, 512 MB de memoria y 0,1 de CPU. Sin tarjeta, al pasarse del límite la web se suspende hasta el mes siguiente, no cobra.
- **Neon:** 1 GB por proyecto y 100 horas de cómputo al mes (unas 400 horas con la base en su tamaño mínimo). La base se apaga sola tras 5 minutos sin uso.
- **Copias:** Neon permite volver hasta 6 horas atrás. Para algo más antiguo hay que descargar un respaldo.

## Después
Cada cambio que llega a `main` se publica solo. La configuración de internet está en `application-prod.properties`; la imagen, en el `Dockerfile`.
