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
4. Cualquiera con el enlace puede crear su propia cuenta desde un formulario de registro público.
5. No hay un tope técnico de cuentas; "unas 5" es solo la expectativa de uso real.
6. Hay una cuenta demo fija, de solo lectura, con datos inventados, para que un reclutador la use sin crear cuenta.
7. Los datos reales nunca aparecen en la demo ni en el repo público.
8. Ninguna petición acepta el id de usuario desde el navegador; siempre se usa el de la sesión iniciada.

## Propuestas pendientes de tu aprobación
No me preguntaste esto, así que lo propongo con un valor razonable; dime si algo no te sirve y lo cambiamos antes de programar:
9. El nombre de usuario debe tener entre 3 y 20 caracteres (letras, números y guion bajo), sin espacios.
10. La contraseña debe tener al menos 8 caracteres.
11. Si el nombre de usuario ya existe, el registro falla sin crear una cuenta duplicada.
12. La sesión dura mientras el navegador esté abierto (cookie de sesión); no hay "recordarme" por ahora.
13. No hay recuperación de contraseña por correo (no se pidió correo). Si alguien la olvida, se la restableces tú a mano en la base de datos.

## Endpoints
- `GET /login` — pantalla de login.
- `GET /registro` — pantalla de registro.
- `POST /api/auth/registro` — crea una cuenta `{ nombreUsuario, contraseña }`.
- `POST /api/auth/login` — inicia sesión `{ nombreUsuario, contraseña }` (lo maneja Spring Security).
- `POST /api/auth/logout` — cierra sesión.
- `GET /api/auth/yo` — devuelve el usuario actual de la sesión, o 401 si no hay sesión.

## Errores
- Nombre de usuario ya existe al registrarse → 409 "Ese nombre de usuario ya existe."
- Nombre de usuario o contraseña no cumplen el mínimo → 400 con el mensaje puntual ("El nombre de usuario debe tener entre 3 y 20 caracteres." / "La contraseña debe tener al menos 8 caracteres.").
- Usuario o contraseña incorrectos al iniciar sesión → 401 "Usuario o contraseña incorrectos." (mensaje genérico, no dice cuál de los dos está mal).
- Acceder a una parte privada sin sesión iniciada → 401 (el navegador redirige a `/login`).
- La cuenta demo intenta crear, corregir o borrar algo → 403 "La cuenta demo es de solo lectura."

## Casos de prueba
1. Dado que no existe el usuario "juanjo", cuando se registra con una contraseña válida, entonces la cuenta se crea y puede iniciar sesión con esas credenciales.
2. Dado que ya existe el usuario "juanjo", cuando alguien intenta registrarse con ese mismo nombre, entonces el registro falla con 409 y no se crea una segunda cuenta.
3. Dado que la cuenta demo tiene datos inventados cargados, cuando intenta registrar una serie de gym, entonces la operación se rechaza con 403 y los datos de la demo no cambian.
