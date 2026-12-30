# Especificación: login

## Objetivo
Que cada persona (hasta unas 5, sin límite técnico) tenga su propia cuenta y vea solo sus datos, separar la parte pública (portafolio y demo) de la privada, y que un reclutador pueda entrar a una demo de solo lectura con datos inventados sin crear cuenta propia.

## Datos
- Usuario: nombre de usuario (único), contraseña (guardada como hash, nunca en texto plano) y si es la cuenta demo o una cuenta real. Hoy existe una entidad `Usuario` dentro del módulo gym con solo un nombre; se amplía con estos campos y se mueve a un paquete compartido entre módulos, porque el login no es parte de gym.
- Sesión: la maneja Spring Security con una cookie de sesión; no se guarda nada aparte.

## Reglas decididas
1. Hay una parte pública (portafolio y demo) y una parte privada (todo lo demás, incluido gym).
2. Cada persona entra con su propia cuenta (usuario y contraseña) y ve solo sus datos.
3. El login es con nombre de usuario (no correo) y contraseña.
4. En internet, solo quien tenga el código de invitación puede crear su propia cuenta desde el formulario de registro. JuanJo define el código en Render y lo comparte. Si no hay código configurado, nadie puede registrarse. En el PC de desarrollo no hace falta código. (Decidido el 29 de diciembre de 2026; antes el registro era abierto.)
5. No hay un tope técnico de cuentas; "unas 5" es solo la expectativa de uso real.
6. Hay una cuenta demo fija, de solo lectura, con datos inventados, para que un reclutador la use sin crear cuenta.
7. Los datos reales nunca aparecen en la demo ni en el repo público.
8. Ninguna petición acepta el id de usuario desde el navegador; siempre se usa el de la sesión iniciada.

9. El nombre de usuario debe tener entre 3 y 20 caracteres (letras, números y guion bajo), sin espacios.
10. La contraseña debe tener al menos 8 caracteres.
11. Si el nombre de usuario ya existe, el registro falla sin crear una cuenta duplicada.

### Demo y datos del navegador
14. La cuenta demo no puede crear, corregir ni borrar nada. El servidor lo bloquea en un solo lugar para todos los endpoints, también los futuros. Solo se exceptúan iniciar y cerrar sesión; registrar una cuenta con la demo abierta también se rechaza.
15. La demo muestra datos inventados en los cuatro módulos. Están en la base, solo en la cuenta demo, y se renuevan al abrir la aplicación y cada madrugada para que las fechas nunca se vean viejas. Si alguien intenta editar, ve "La cuenta demo es de solo lectura." y la pantalla vuelve a los datos originales.
16. Pendientes, hábitos y finanzas guardan en la base, por usuario. El navegador ya no guarda datos de ningún módulo.
17. Lo que quedó en el navegador de antes no se borra ni se pasa solo a la base: JuanJo lo vuelve a escribir a mano. En `/respaldo/index.html` se descarga, tanto lo anterior a las cuentas como lo de la cuenta abierta.

### Página de entrada
18. Al iniciar sesión, también con la demo o después de crear una cuenta, se llega a Inicio (`/inicio/index.html`). El botón "Entrar" del portafolio lleva a la misma página; sin sesión, pasa primero por el login. La portada pública sigue siendo el portafolio. (Decidido el 29 de diciembre de 2026; antes se abría el calendario de Pendientes.)

### Envíos desde otras páginas (CSRF)
19. Todo POST, PUT, PATCH o DELETE debe llevar un token que solo conocen las páginas de esta web, también para iniciar sesión y crear cuenta. Sin token, o con uno falso, el servidor responde 403 y no cambia nada. Al iniciar y al cerrar sesión se entrega un token nuevo, y al entrar también cambia el identificador de la sesión. Si el servidor no cierra la sesión, la página lo avisa y no manda al login. Las únicas excepciones son `/api/whatsapp/webhook` y `/api/telegram/webhook`, que no vienen de un navegador: las protegen la firma de Meta y el secreto de Telegram (ver whatsapp.md y telegram.md).

### Intentos fallidos
20. Tras 10 fallos en 15 minutos desde una misma conexión a internet, sumando contraseñas y códigos de invitación equivocados, esa conexión espera a que pasen los 15 minutos. Se cuenta por conexión y nunca por cuenta, para que nadie pueda dejar por fuera a otra persona. Entrar a la demo no cuenta ni se bloquea, y quien ya tiene la sesión abierta sigue igual. (Propuesta por Claude; queda aprobada si JuanJo fusiona el cambio.)

## Propuestas pendientes de tu aprobación
12. La sesión dura mientras el navegador esté abierto (cookie de sesión); no hay "recordarme" por ahora.
13. No hay recuperación de contraseña por correo (no se pidió correo). Si alguien la olvida, se la restableces tú a mano en la base de datos.

## Endpoints
- `GET /login` — pantalla de login.
- `GET /registro` — pantalla de registro.
- `POST /api/auth/registro` — crea una cuenta `{ nombreUsuario, contraseña, codigoInvitacion }`.
- `POST /api/auth/login` — inicia sesión `{ nombreUsuario, contraseña }` (lo maneja Spring Security).
- `POST /api/auth/logout` — cierra sesión.
- `GET /api/auth/yo` — devuelve el usuario actual de la sesión, o 401 si no hay sesión.

## Errores
- Falta el código de invitación o no es el correcto → 403 "El código de invitación no es válido."
- Nombre de usuario ya existe al registrarse → 409 "Ese nombre de usuario ya existe."
- Nombre de usuario o contraseña no cumplen el mínimo → 400 con el mensaje puntual ("El nombre de usuario debe tener entre 3 y 20 caracteres." / "La contraseña debe tener al menos 8 caracteres.").
- Usuario o contraseña incorrectos al iniciar sesión → 401 "Usuario o contraseña incorrectos." (mensaje genérico, no dice cuál de los dos está mal).
- Acceder a una parte privada sin sesión iniciada → 401 (el navegador redirige a `/login`).
- La cuenta demo intenta crear, corregir o borrar algo → 403 "La cuenta demo es de solo lectura."
- Demasiados intentos fallidos → 429 "Demasiados intentos. Espera 15 minutos e intenta de nuevo." (con los minutos que falten)
- Falta el token CSRF o no es válido → 403 "La página venció. Recárgala e intenta de nuevo."

## Casos de prueba
1. Dado que no existe el usuario "juanjo", cuando se registra con una contraseña válida, entonces la cuenta se crea y puede iniciar sesión con esas credenciales.
2. Dado que ya existe el usuario "juanjo", cuando alguien intenta registrarse con ese mismo nombre, entonces el registro falla con 409 y no se crea una segunda cuenta.
3. Dado que la cuenta demo tiene datos inventados cargados, cuando intenta registrar una serie de gym, entonces la operación se rechaza con 403 y los datos de la demo no cambian.
4. Dada la sesión de la demo, cuando se envía cualquier POST, PUT, PATCH o DELETE distinto de iniciar o cerrar sesión, entonces responde 403, aunque la ruta sea nueva.
5. Dado que entré con mi cuenta y guardé datos, cuando cierro sesión y entro a la demo en el mismo navegador, entonces no aparece nada mío y mis datos guardados no cambian.
6. Dados datos anteriores en el navegador, cuando los descargo, entonces el archivo los trae completos y en el navegador siguen igual.
7. Dada una contraseña válida, cuando se crea la cuenta, entonces en la base solo queda su hash.
8. Dada una cuenta o la demo, cuando inicia sesión, entonces llega a Inicio.
9. Dado cualquier envío sin token o con uno falso, cuando llega al servidor, entonces responde 403 y nada cambia, aunque la ruta sea nueva.
10. Dada una sesión abierta, cuando se intenta cerrarla sin token, entonces sigue abierta; con el token se cierra.
11. Dado un token de antes de iniciar sesión, cuando se usa después de entrar, entonces responde 403.
12. Dado un código configurado, cuando alguien se registra sin él o con otro, entonces responde 403 y no se crea la cuenta; con el correcto se crea.
13. Dado que el código es obligatorio y falta configurarlo, cuando alguien intenta registrarse, entonces responde 403.
14. Dada la configuración de internet, cuando se entrega una cookie, entonces solo viaja por HTTPS.
15. Dados 10 fallos desde una conexión, cuando intenta otra vez, aun con la contraseña correcta, entonces responde 429; desde otra conexión, la misma cuenta sí entra; pasados 15 minutos, también desde la primera.
16. Dada una conexión en espera, cuando entra a la demo, entonces funciona.
17. Dado un visitante que inventa su dirección en X-Forwarded-For, cuando sigue fallando, entonces igual se le aplica el límite.
