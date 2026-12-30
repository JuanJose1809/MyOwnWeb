# Especificación: portafolio

Estado: aprobada por JuanJo el 29 de diciembre de 2026. Reemplaza la versión que ponía el portafolio en `/`.

## Objetivo
Que un reclutador vea en `/portafolio`, sin iniciar sesión, quién es JuanJo, qué ha construido y cómo contactarlo.

## Reglas decididas por JuanJo
1. El portafolio vive en `/portafolio` y se ve sin sesión.
2. La raíz `/` lleva al portafolio.
3. La fuente única es `docs/PERFIL.md`. No se inventan datos ni se mejora el rol de JuanJo.
4. Orden: encabezado, proyectos, habilidades, experiencia, educación e idiomas.
5. El encabezado lleva nombre, titular, ciudad y los botones Ver demo, Hoja de vida, GitHub, LinkedIn y correo.
6. Los primeros proyectos son Web personal, finca y bodegas, en ese orden.
7. Cada proyecto dice el problema, qué hizo JuanJo, las tecnologías, el uso de IA y los enlaces al repositorio y a la web si existen. Se ven todos los proyectos de `docs/PERFIL.md`.
8. Iniciar sesión queda en un botón discreto.
9. Solo se abren al público el portafolio y sus archivos. Lo demás sigue privado.
10. La hoja de vida es un PDF que entrega JuanJo. Si no está, no se muestra el botón.
11. La página no muestra teléfono, dirección, documento ni datos de la finca o la bodega. El teléfono va solo dentro de la hoja de vida, por decisión de JuanJo.
12. Se ve bien en celular y se puede usar con teclado.

## Propuesto por Claude y aprobado
- `/` responde con una redirección a `/portafolio`. `/index.html` deja de existir.
- El login, el registro y `/api/auth/**` siguen públicos: sin ellos nadie podría entrar ni abrir la demo.
- "Ver demo" lleva al login, que ya tiene el botón de la demo.
- "Entrar" lleva a Inicio, y sin sesión pasa por el login (regla 18 de `login.md`).
- Se quita la sección "Sobre mí", porque no está en el orden pedido. El correo sube al encabezado y se quita la sección "Contacto".
- Si falta un dato de un proyecto, esa línea no se muestra hasta tenerlo. No se escribe "sin IA" por suposición.
- Un repositorio se enlaza solo si es público y no expone contraseñas ni datos reales.
- Una web se enlaza solo si JuanJo da la dirección y abre sin sesión.
- El PDF va en `static/portafolio/hoja-de-vida.pdf`.
- Teclado: enlace para saltar al contenido, foco visible y un orden de tabulación igual al visual. La página no usa JavaScript.

## Rutas
- Públicas: `/`, `/portafolio`, `/portafolio/**`, `/privacidad`, `/privacidad/**`, `/auth/**` y `/api/auth/**`.
- Privadas: todas las demás. Una página sin sesión redirige al login y la API responde 401.

## Casos de prueba
1. Sin sesión, `/portafolio` responde 200 y muestra el nombre.
2. Sin sesión, `/` redirige a `/portafolio`.
3. Sin sesión, `/gym/index.html` y las demás páginas privadas llevan al login.
4. Sin sesión, `/api/gym/historial` responde 401, también con el servidor levantado.
5. El botón de la hoja de vida aparece solo si el PDF existe, y el enlace responde 200.
6. Los proyectos salen en el orden pedido: Web personal, finca y bodegas primero.
7. Revisión en navegador: 375 px sin desplazamiento horizontal, y recorrido completo con Tab y Enter.

## Fuera de alcance por ahora
Versión en inglés, foto y formulario de contacto.

## Contenido
"Falta" marca un dato que no está en `docs/PERFIL.md`. Esa línea no sale en la página.

**Encabezado**
Juan José Vélez Arias
Estudiante de Ingeniería de Sistemas e Informática | Desarrollo Backend
Medellín, Colombia
Ver demo · Hoja de vida (cuando exista el PDF) · GitHub · LinkedIn · velezjose18@gmail.com

**Proyectos principales**

1. **Web personal (esta página)**
   - Problema: reunir en un solo lugar el registro de gym, hábitos, pendientes y finanzas.
   - Qué hice: defino los requisitos y las reglas, y reviso.
   - Estado: gym guarda en PostgreSQL; los otros tres módulos todavía guardan en el navegador. El bot de WhatsApp está planeado.
   - Tecnologías: Spring Boot, PostgreSQL, Docker.
   - Uso de IA: desarrollada con Claude Code.
   - Código: https://github.com/JuanJose1809/MyOwnWeb
   - Web: es esta página; se entra con Ver demo.
2. **Gestión de finca porcina**
   - Problema: llevar en un solo sistema las bandas, la inseminación, los lotes, los cobros y las estadísticas de una finca.
   - Estado: en uso real.
   - Qué hice: Estudié el problema y busqué soluciones para llevarlas a código.
   - Tecnologías: Spring Boot, PostgreSQL en Neon, Docker en Render.
   - Uso de IA: desarrollado con ayuda de IA.
   - Código: https://github.com/JuanJose1809/gestion-porcina-erp
   - Web: falta la dirección.
3. **Manejo de bodegas**
   - Problema: controlar las entradas y salidas de bodega, con filtros por fecha y acceso con login.
   - Estado: en uso real.
   - Qué hice: Me comuniqué con el cliente y manejé el desarrollo con ayuda de IA.
   - Tecnologías: Spring Boot, PostgreSQL en Neon, Render y Vercel.
   - Uso de IA: desarrollado con ayuda de IA.
   - Código: pendiente de enlazar.
   - Web: no se enlaza, porque es un sistema en uso.

**Otros proyectos** (mismo formato que los principales)

4. **SIVVE, inventario y venta de vehículos.** Proyecto universitario en equipo de 3. Qué hice: probar, validar, pedir correcciones y redactar historias de usuario con criterios de aceptación en Gherkin. Tecnologías: FastAPI, SQLAlchemy y PostgreSQL. Uso de IA: el código se generó con IA. Código: pendiente de enlazar.
5. **Servicio web en AWS.** Aplicación Flask en Docker sobre EC2, y laboratorio multiservidor con VPC, SSH, DNS con BIND9 y Apache. Qué hice: Lo hice en clase, donde vi las bases de cómo se maneja AWS. Uso de IA: falta. Código: https://github.com/velezjose18/telematic-service
6. **Red_Social_Estudio.** Red social académica del curso de Bases de Datos. Qué hice: La parte de base de datos: modelo relacional y consultas SELECT avanzadas. Tecnologías: PostgreSQL. Uso de IA: falta.
7. **Juego del Ahorcado.** Desarrollo en equipo, con rol de backend, en ASP.NET Core y Razor Pages. Uso de IA: hecho con ayuda de IA.

**Habilidades**
- Lenguajes: Java, Python, SQL, C#
- Backend: Spring Boot, JPA, FastAPI, SQLAlchemy, ASP.NET Core (Razor Pages), Flask
- Bases de datos: PostgreSQL (modelado E-R, JOIN, GROUP BY, agregaciones), pgAdmin, Neon
- Herramientas: Git y GitHub (ramas, GitHub Projects), Docker, Linux, JUnit 5, Gradle
- Nube y redes: AWS (EC2, VPC, grupos de seguridad), DNS (BIND9), Apache, Render, Vercel
- Desarrollo con IA: Claude Code

**Experiencia**
- **Concentrix**, Medellín. Asesor comercial bilingüe, septiembre de 2025 a la fecha. Soporte en inglés, diagnóstico técnico de cuentas Microsoft 365, seguimiento de casos y rol temporal de liderazgo.
- **Santa Juana S.A.S.**, Granada, Antioquia. Atención al cliente y operador de sistema de inventario, octubre de 2024 a julio de 2025.

**Educación**
- Universidad Pontificia Bolivariana, Medellín. Ingeniería de Sistemas e Informática, 2025 a la fecha. Minor en Análisis Financiero.
- SENA e I.E. Jorge Alberto Gómez Gómez, Granada. Media técnica en Sistemas y bachiller académico, 2022 a 2023.

**Idiomas**
- Español: nativo
- Inglés: C1, uso diario en el trabajo
