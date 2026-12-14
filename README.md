# VIGÍA — Cuaderno de campo

Aplicación Android nativa, local y sin cuentas.

## Funciones
- Bitácora personal con almacenamiento SQLite persistente.
- Lista de tareas con estado guardado.
- Inventario de equipo y cantidades.
- Calculadora de distancia y rumbo entre coordenadas, ejecutada en C++ nativo mediante JNI.
- Exportación voluntaria del contenido como respaldo de texto.
- Sin permisos de ubicación, micrófono, cámara ni acceso a servidores.

## Privacidad y datos
Los registros permanecen en la base local `vigia.db`. La aplicación desactiva el respaldo automático del sistema; el usuario decide cuándo exportar sus datos desde el menú Compartir.

## Compilación
GitHub Actions compila la variante Release, compila el núcleo C++ con el NDK, verifica el identificador y nombre del paquete y calcula SHA-256 del APK.

## Firma
El artefacto inicial se firma con la clave debug del entorno de compilación para permitir instalarlo. Para actualizaciones instalables encima de esta primera versión será necesario configurar una clave de distribución persistente en los secretos de GitHub; no se almacena ninguna clave privada en el repositorio.
