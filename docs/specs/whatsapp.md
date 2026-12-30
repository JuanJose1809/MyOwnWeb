# Especificación: WhatsApp

Estado: aprobada por JuanJo el 29 de diciembre de 2026, con el número de prueba de Meta. Programados los cuatro apartados. En pausa desde el 30 de diciembre: los mensajes llegan, pero Meta restringió la cuenta de prueba y no entrega las respuestas (error 131031). El bot sigue en Telegram, con estas mismas reglas (ver [telegram.md](telegram.md)).

## Objetivo
Registrar y consultar gym, pendientes, hábitos y finanzas desde WhatsApp durante el día, respondiendo con números. Lo que se registra por el bot aparece en la web, porque usan la misma base de datos.

## Reglas decididas por JuanJo
1. Es un bot de menú: se responde con números y el bot pregunta el siguiente dato. Sin IA.
2. El bot solo responde; nunca escribe primero.
3. Solo atiende números registrados.
4. En gym, todas las series de un ejercicio van en un solo mensaje.
5. Cubre los cuatro apartados: gym, pendientes, hábitos y finanzas.

## Propuesto por Claude y aprobado por JuanJo

### Conversación
6. Cualquier primer mensaje abre el menú principal. `0` vuelve al paso anterior y `menú` lleva al principal en cualquier momento. Por eso, en gym una sola serie sin peso se escribe `0.0`; varias, `0 0 0`.
7. Después de guardar, el bot sigue en el mismo sitio para registrar otra cosa sin repetir el camino. Así gasta menos mensajes.
8. Tras 30 minutos sin escribir, la conversación vuelve a empezar en el menú. Lo ya guardado no se pierde; lo que estaba a medias, sí.
9. Si la respuesta no sirve, el bot dice qué esperaba y repite la pregunta. No guarda nada.
10. Audios, fotos y stickers reciben "Solo entiendo texto."

### Guardar y corregir
11. Gym, pendientes y hábitos se guardan de inmediato. Finanzas pide confirmar antes, porque un cero de más cambia el saldo.
12. Después de guardar, `deshacer` revierte solo el último registro hecho por el bot, durante los 30 minutos de la conversación. Todo lo demás se corrige o elimina en la web.
13. Todo se registra con la fecha de hoy en Colombia, según la hora en que se escribió el mensaje aunque llegue tarde. Los pendientes con fecha son la excepción: el bot la pregunta. Otras fechas pasadas se registran en la web.

### Qué hace en cada apartado
14. Gym: ver la última vez del grupo, registrar series y crear un ejercicio.
15. Pendientes: ver los de hoy y los próximos 7 días, agregar con fecha, agregar a una lista y tachar.
16. Hábitos: ver los de hoy y marcarlos ✓ o ✗. También los semanales y mensuales.
17. Finanzas: ver el resumen y registrar un movimiento en un fondo.
    - Detalles que definió Claude al programar: la semana 1 son los días 1 a 7 del mes, y la 5 son los días 29 en adelante. Una fecha sin año es la próxima vez que llegue ese día. Para tachar con fecha también aparecen los vencidos. Tachar un pendiente sin fecha usa el mes en que el servidor recibe el mensaje.
18. Crear fondos, deudas y hábitos, y ver historiales, se hace solo en la web.

### Registrar un número
19. En la web, con la sesión iniciada, "Conectar WhatsApp" muestra un código de 8 caracteres. Se envía al bot (`conectar K7M2Q9XA`) y ese WhatsApp queda unido a la cuenta. El código vence en 10 minutos y sirve una sola vez.
20. Cada WhatsApp pertenece a una sola cuenta y cada cuenta tiene un solo WhatsApp. Se desconecta desde la web.
21. A un número no registrado el bot no le contesta, salvo que envíe un código válido. Así un desconocido no gasta los mensajes gratis.
22. La cuenta demo no puede conectar WhatsApp.

## Ejemplos de conversación
Todos los datos son inventados.

### Menú
```
Tú:  hola
Bot: ¿Qué quieres registrar?
     1. Gym
     2. Pendientes
     3. Hábitos
     4. Finanzas
```

### Gym
```
Tú:  1
Bot: Grupo muscular:
     1. Pierna  2. Pecho  3. Espalda
     4. Hombro  5. Brazo  6. Abdomen
     0. Volver
Tú:  2
Bot: Pecho, última vez (22 dic):
     Press banca: 130 130 135
     Aperturas: 40 40

     Ejercicio:
     1. Press banca
     2. Press inclinado
     3. Aperturas
     4. Fondos
     5. Crear otro
     0. Volver
Tú:  1
Bot: Press banca. Peso de cada serie, en libras, separado por espacios:
Tú:  135 135 140
Bot: Guardado: Press banca 135, 135 y 140 lb. Si te equivocaste, escribe: deshacer
     Otro ejercicio de Pecho:
     1. Press banca ... 0. Volver
```

### Pendientes
```
Tú:  2
Bot: 1. Ver hoy y próximos 7 días
     2. Agregar con fecha
     3. Agregar a una lista
     4. Tachar uno
     0. Volver
Tú:  2
Bot: ¿Qué hay que hacer?
Tú:  Entregar taller de redes
Bot: ¿Para qué día? Escribe hoy, mañana o la fecha, por ejemplo 15/01
Tú:  15/01
Bot: ¿Urgencia, del 1 al 10?
Tú:  8
Bot: Guardado: 15 ene, Entregar taller de redes, urgencia 8.
```
"Agregar a una lista" pregunta la lista (Estudio, Interés, Proyectos, Pendientes CP, Pendientes LP o Compras) y el texto. En Interés y Proyectos pide además el número, y en Compras el precio.

### Hábitos
```
Tú:  3
Bot: Hábitos de hoy, 29 dic:
     1. Leer 10 páginas  (vacío)
     2. Tomar agua  ✓
     3. Estudiar chino  (vacío)
     4. Semanales
     5. Mensuales
     0. Volver
     Escribe los que cumpliste, por ejemplo: 1 3
     Para no cumplido, agrega una x: 1 3x
Tú:  1 3x
Bot: Guardado: Leer 10 páginas ✓, Estudiar chino ✗.
```

### Finanzas
```
Tú:  4
Bot: 1. Ver resumen
     2. Registrar movimiento
     0. Volver
Tú:  2
Bot: ¿En qué fondo?
     1. Cuenta principal (Cuenta)
     2. Ahorro viaje (Ahorro)
     3. Tarjeta (Gastos)
     0. Volver
Tú:  1
Bot: 1. Entra dinero
     2. Sale dinero
Tú:  2
Bot: ¿Cuánto y en qué? Por ejemplo: 25000 almuerzo
Tú:  25.000 almuerzo
Bot: Sale $25.000 de Cuenta principal: almuerzo.
     1. Guardar
     2. Cancelar
     0. Volver
Tú:  1
Bot: Guardado. Saldo: $1.175.000.
```
En un fondo de Gastos, el bot pregunta "1. Aumenta la deuda, 2. Abono", para no confundir entra con sale.

## Seguridad
- El servidor comprueba la firma de cada mensaje (`X-Hub-Signature-256`, HMAC-SHA256 del cuerpo exacto con el secreto de la app) antes de leerlo. Sin firma válida responde 401 y no hace nada.
- Meta puede repetir un mensaje durante 7 días si no recibe respuesta. Se guarda el id de cada mensaje para no registrarlo dos veces.
- La ruta del bot no usa el token CSRF, porque no viene de un navegador: la firma lo reemplaza. La otra excepción es la de Telegram.
- El usuario sale del WhatsApp conectado, nunca del texto del mensaje.
- Claves solo en variables de entorno. Los números no van en el repositorio ni en los registros del servidor.
- El registro del servidor dice en qué punto se detuvo un mensaje (firma, número del bot, código, envío a Meta), sin teléfonos, textos, códigos ni claves.
- Lo que se escribe al bot pasa por los servidores de Meta, incluidos los montos de finanzas.

## Página de privacidad
Meta pide una política de privacidad para publicar la app, y sin publicarla no entrega los mensajes reales. Está en `/privacidad`, se ve sin sesión e incluye cómo borrar los datos (`#borrar`) y las condiciones de uso (`#condiciones`). Si cambia lo que la web guarda, hay que actualizarla.

## Datos
- Conexión de WhatsApp: usuario e identificador de WhatsApp. Se guarda el identificador que Meta envía siempre (`user_id`), porque el teléfono puede no llegar si la persona usa nombre de usuario en WhatsApp. Si cambia de número, ese identificador cambia y hay que conectar de nuevo.
- Código para conectar: usuario, hash del código y vencimiento.
- Conversación: paso actual, datos a medias, último registro y hora del último mensaje. Va en la misma fila de la conexión, en la base y no en memoria, porque el servidor gratuito se apaga cuando no se usa.
- Mensaje procesado: id y fecha. Se borran después de 8 días.

## Endpoints
- `GET /api/whatsapp/webhook`: Meta comprueba que la dirección es nuestra.
- `POST /api/whatsapp/webhook`: recibe los mensajes. Pública, protegida por la firma.
- `GET /api/whatsapp/conexion`: dice si la cuenta tiene WhatsApp conectado.
- `POST /api/whatsapp/codigo`: crea el código para conectar.
- `DELETE /api/whatsapp/conexion`: desconecta.

## Variables de entorno
`WHATSAPP_TOKEN`, `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`. Si faltan, la web funciona igual y el bot queda apagado.

## Errores
- Peso no numérico o negativo: "Escribe solo pesos de 0 o más, por ejemplo: 135 135 140". No guarda ninguna serie, ni siquiera las válidas.
- Opción que no existe: "Elige un número de la lista."
- Fecha inválida: "No entendí la fecha. Ejemplo: 15/01".
- Monto que no se entiende (`25,000`, `2.50`): "Escribe primero el monto y después el concepto, por ejemplo: 25000 almuerzo". Los miles van con punto y los centavos con coma.
- Falla del servidor: "No pude guardarlo. Intenta de nuevo."

## Casos de prueba
1. Dado un mensaje con firma falsa, cuando llega, entonces responde 401 y nada cambia.
2. Dado un número no registrado, cuando escribe "hola", entonces no recibe respuesta.
3. Dados dos usuarios conectados, cuando uno registra una serie, entonces solo aparece en su historial.
4. Dado "135 135 140" en Press banca, cuando se guarda, entonces quedan tres series en ese orden con la fecha de hoy en Colombia.
5. Dado "135 abc 140", cuando se envía, entonces no se guarda ninguna.
6. Dado el mismo mensaje entregado dos veces por Meta, cuando llega el segundo, entonces no se duplica nada.
7. Dado un código vencido o ya usado, cuando se envía, entonces no conecta ninguna cuenta.
8. Dadas tres series recién guardadas, cuando escribe `deshacer`, entonces se borran esas tres y no las anteriores.
9. Dado un movimiento sin confirmar, cuando responde 2, entonces el saldo no cambia.
10. Dada la lista de hábitos vista a las 11:55 p. m., cuando responde a las 12:05 a. m., entonces marca el día que vio.
11. Dada una lista que cambió en la web después de verla, cuando elige un número, entonces vale el que se mostró.

## Costos y límites
Consultado el 29 de diciembre de 2026.
- Desde el 1 de octubre de 2026 Meta cobra las respuestas del bot, pero las primeras 1.000 de cada mes por número del bot son gratis. Sin tarjeta registrada, al pasar de 1.000 deja de entregar mensajes y no cobra. Recomiendo no registrar tarjeta. [Precios de Meta](https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing)
- Una sesión de gym de 6 ejercicios usa unas 15 respuestas. Las 1.000 se comparten entre todas las personas que usen el bot: unas 33 al día.
- Meta entrega un número de prueba gratis. Según fuentes que no son de Meta, solo escribe a 5 teléfonos autorizados, lo que coincide con las 5 personas de la visión. [Fuente](https://oncloudapi.com/blogs/whatsapp-cloud-api-test-number-vs-production-number-how-to-go-live)
- Un número propio debe recibir SMS o llamadas y no puede estar en uso en WhatsApp. No uses tu número personal: tendrías que borrar esa cuenta. [Números](https://developers.facebook.com/documentation/business-messaging/whatsapp/business-phone-numbers/phone-numbers/)
- El plan gratuito de Render se apaga tras 15 minutos sin uso y tarda cerca de un minuto en volver, así que el primer mensaje del día puede demorarse. [Render](https://render.com/docs/free)

## Qué hace JuanJo en sus cuentas
Ahora:
1. Entrar a https://developers.facebook.com con su Facebook y registrarse como desarrollador.
2. Crear una app con el caso de uso "Connect with customers through WhatsApp" y crear el portafolio de negocio que pide.
3. En WhatsApp > API Setup, agregar su teléfono como destinatario de prueba y enviarse el mensaje de prueba.

Cuando la web esté publicada:
4. En Business Settings, crear un usuario del sistema, asignarle la app y la cuenta de WhatsApp, y generar el token permanente. El token de la primera pantalla vence pronto.
5. Escribir las cuatro variables directamente en Render. Nunca en el chat ni en el repositorio.
6. En WhatsApp > Configuration, poner la dirección `https://<la web>/api/whatsapp/webhook` y activar `messages`.
7. Publicar la app. Hay reportes de que sin publicar solo llegan mensajes de prueba del panel, y de que pide una página de privacidad. No lo pude confirmar en la documentación de Meta; si la pide, la página la hace Claude.

Los nombres de los menús pueden cambiar. [Guía oficial](https://developers.facebook.com/documentation/business-messaging/whatsapp/get-started)
