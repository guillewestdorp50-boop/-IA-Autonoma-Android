# VIGÍA — Cuaderno de campo

Aplicación Android nativa, local y sin cuentas.

## Funciones
- Bitácora personal con almacenamiento SQLite persistente; permite eliminar registros.
- Lista de tareas con estado guardado, marcar como hecha y eliminar.
- Inventario de equipo con ajuste de cantidades.
- Calculadora offline de distancia y rumbo entre coordenadas, con núcleo matemático C++ nativo.
- Exportación de respaldo JSON y restauración desde un archivo elegido por el usuario.
- Sin permisos de ubicación, micrófono, cámara ni acceso a internet.

## Privacidad y datos
Los registros permanecen en la base local `vigia.db`. El respaldo del sistema está desactivado. La exportación y restauración se realizan únicamente cuando el usuario las solicita desde el selector de documentos de Android. Restaurar un respaldo reemplaza los datos actuales; la aplicación muestra una advertencia antes de elegir el archivo.

## Compilación y verificación
GitHub Actions compila la variante Release, compila el núcleo C++ con el NDK, verifica el identificador, versión y nombre del paquete, valida la firma APK, comprueba la integridad del archivo y publica el artefacto junto con su SHA-256.

## Firma de instalación
Esta primera línea de versiones se compila con la clave debug del entorno para facilitar las pruebas. Esa firma no es una identidad de distribución permanente: una futura versión firmada con otra clave no podrá instalarse como actualización sobre esta APK. Para distribución y actualizaciones continuas hay que crear y guardar una clave privada de distribución y configurar los secretos de firma del repositorio. La clave privada no se guarda en el código fuente.
