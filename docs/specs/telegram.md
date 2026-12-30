# Especificación: Telegram

Estado: JuanJo pidió pasar el bot a Telegram el 30 de diciembre de 2026, porque Meta restringió la cuenta de prueba de WhatsApp. Programado. Falta probarlo con Telegram real.

## Objetivo
El mismo bot de menú de [whatsapp.md](whatsapp.md), con los cuatro apartados, por Telegram. Las reglas 1 a 22 de ese documento valen aquí cambiando WhatsApp por Telegram. Lo de WhatsApp sigue en el código, por si Meta quita la restricción.

## Qué cambia en Telegram (definido por Claude)
1. Conectar es más corto: la web muestra un enlace que abre el bot con el código puesto. Basta pulsar "Iniciar". También sirve escribir `conectar CÓDIGO`.
2. La página avisa sola cuando la cuenta queda conectada.
3. El bot solo atiende chats privados. En un grupo no contesta, porque los demás verían los datos.
4. `/start` y `/menu` abren el menú, y `/deshacer` hace lo mismo que `deshacer`.
5. Cada cuenta puede tener un Telegram y un WhatsApp conectados a la vez. Cada uno lleva su propia conversación, y un código solo sirve en el canal donde se pidió.

## Seguridad
- Telegram repite un secreto en cada aviso (`X-Telegram-Bot-Api-Secret-Token`). Sin él, el servidor responde 401 sin leer el contenido. El secreto se calcula a partir del token, para no pedir otra clave.
- La ruta del bot no usa el token CSRF, por la misma razón que la de WhatsApp.
- El token va en la dirección de la API de Telegram, así que ni la dirección ni el mensaje de un error se escriben en los registros.
- Telegram puede repetir un aviso si no recibe respuesta. Se guarda su número para no registrarlo dos veces.
- Los chats con bots no van cifrados de extremo a extremo: lo que se escribe pasa por los servidores de Telegram, incluidos los montos.

## Datos
Usa las tablas de WhatsApp con una columna `canal` (V14). De la persona solo se guarda su número de usuario de Telegram, que no es su teléfono. Ni el nombre ni el usuario.

## Endpoints
- `POST /api/telegram/webhook`: recibe los mensajes. Pública, protegida por el secreto.
- `GET /api/telegram/conexion`, `POST /api/telegram/codigo` y `DELETE /api/telegram/conexion`: igual que en WhatsApp.

## Variables de entorno
`TELEGRAM_TOKEN`. Si falta, el bot queda apagado y la web funciona igual. La dirección pública la pone Render (`RENDER_EXTERNAL_URL`), y al abrir la web se registra sola en Telegram. Si el token está mal, la página Bot lo dice.

## Casos de prueba
1. Dado un aviso sin el secreto o con otro, cuando llega, entonces responde 401 y nada cambia.
2. Dado el enlace de la web, cuando se pulsa Iniciar, entonces la cuenta queda conectada y aparece el menú.
3. Dado alguien sin conectar, cuando escribe, entonces no recibe respuesta.
4. Dado un código pedido para Telegram, cuando se envía por WhatsApp, entonces no conecta.
5. Dada una cuenta con los dos canales, cuando escribe por uno, entonces la conversación del otro no cambia.
6. Dado un mensaje en un grupo, cuando llega, entonces no hay respuesta y nada cambia.
7. Dado el mismo aviso dos veces, cuando llega el segundo, entonces no se duplica nada.
8. Dado un token equivocado, cuando abre la web, entonces la página Bot lo dice y el token no queda en los registros.

## Costos y límites
Consultado el 30 de diciembre de 2026.
- Es gratis para este uso. [Telegram](https://core.telegram.org/bots/faq)
- El plan gratuito de Render se apaga tras 15 minutos sin uso, así que el primer mensaje puede tardar cerca de un minuto. [Render](https://render.com/docs/free)

## Qué hace JuanJo
1. En Telegram, abrir [@BotFather](https://t.me/BotFather), enviar `/newbot` y dar un nombre y un usuario que termine en `bot`. [Guía](https://core.telegram.org/bots/features#botfather)
2. Poner el token directo en Render, como `TELEGRAM_TOKEN`. Nunca en el chat ni en el repositorio.
3. Desplegar la web, abrir Bot en el menú y conectar.
