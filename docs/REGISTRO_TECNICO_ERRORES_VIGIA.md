# Registro técnico de errores y controles — VIGÍA

Este documento conserva los incidentes y las medidas preventivas del proyecto para evitar repetir errores en futuras versiones.

## Estado de referencia
- Versión estable anterior: VIGÍA 1.0.2.
- Rama de trabajo de cuaderno: `feature/vigia-bitacora-cuaderno-1-0-3`.
- Versión en desarrollo: 1.0.3 (versionCode 4).
- No reemplazar la instalación existente hasta verificar APK, firma, actualización y restauración de datos.

## Incidentes y lecciones

### 1. El workflow compiló la rama equivocada (1.0.2 en vez de 1.0.3)
- **Síntoma:** el pipeline llegó a generar una APK que declaraba versionName 1.0.2 / versionCode 3, aunque el PR contenía 1.0.3.
- **Causa:** un paso descargaba explícitamente el archivo de la rama `main`, por lo que ignoraba los cambios del PR.
- **Corrección:** usar checkout de la revisión de trabajo del evento y verificar en el APK el package y versionName esperados.
- **Control permanente:** antes de publicar, confirmar que el checkout corresponde a la rama/PR, que `aapt dump badging` informa `com.vigia.cuaderno` y `versionName='1.0.3'`, y que la verificación de versión detiene el pipeline si no coincide.

### 2. El checkout por SHA falló
- **Síntoma:** el job falló en el paso `Check out exact VIGÍA revision`, antes de configurar Java o compilar.
- **Evidencia:** el log intentó buscar el identificador de commit como `refs/heads/<identificador>` y agotó los reintentos.
- **Corrección aplicada:** seleccionar la rama del PR con `${{ github.head_ref || github.ref_name }}`, en lugar de pasar el SHA como ref de rama.
- **Control permanente:** comprobar el log de checkout y el SHA/branch que se descargó antes de analizar errores de Gradle o Kotlin. No diagnosticar fallos de compilación si el checkout no terminó correctamente.

### 3. Firma de APK y actualizaciones in-place
- **Situación:** la APK 1.0.2 fue firmada por GitHub Actions con una clave debug efímera; no se confirmó que esa clave se haya conservado.
- **Riesgo:** Android rechaza una actualización si la nueva APK no está firmada con la misma clave que la aplicación instalada.
- **Regla:** no prometer actualización sobre la instalación existente ni pedir desinstalarla sin antes comprobar la firma. No generar ni publicar una clave nueva como si fuera compatible con la anterior.
- **Plan:** investigar si la clave exacta de 1.0.2 puede recuperarse de forma segura. Si no puede, explicar que la migración de firma puede requerir una única reinstalación, proteger los datos con el backup JSON ya probado y establecer luego una clave release persistente mediante GitHub Secrets. Nunca compartir contraseñas o claves privadas en el chat.

### 4. Respaldo y restauración de datos
- **Comprobado:** el backup JSON exportado desde 1.0.1 se importó correctamente en 1.0.2 y recuperó los datos.
- **Regla:** conservar exportación/importación JSON; antes de cualquier cambio que pueda requerir reinstalación, confirmar que existe un backup reciente y que el usuario puede localizarlo.

## Lista obligatoria antes de entregar una APK
1. Checkout exitoso de la rama correcta.
2. Compilación Android y JNI terminada sin errores.
3. Confirmar applicationId, versionName y versionCode dentro del APK.
4. Verificar firma con `apksigner` y estructura con `unzip -t`.
5. Confirmar que el artefacto pertenece a la ejecución y al commit correctos.
6. Comprobar compatibilidad de firma con la app instalada antes de llamarla actualización.
7. Verificar que Bitácora funciona y que Tareas, Equipo y Rumbo no sufrieron cambios no solicitados.
8. Entregar solo un archivo cuya ruta exista y cuya integridad se haya comprobado.

## Alcance visual aprobado para 1.0.3
- Cuaderno de campo realista únicamente en Bitácora.
- Portada cuando no hay anotaciones; hojas de pergamino, lomo, navegación con flechas y gesto.
- Escritura mediante teclado Android normal; presentación manuscrita solo al mostrar la anotación.
- Tareas, Equipo y cálculo de rumbo/distancia deben permanecer como estaban.
- No alterar datos ni funciones de respaldo/restauración sin necesidad y sin autorización.


### 5. Repositorio SHA-256 y runner Git SHA-1
- **Síntoma:** checkout falla con `fatal: mismatched algorithms: client sha1; server sha256`.
- **Causa:** el repositorio utiliza formato de objetos SHA-256, pero el `git init` que ejecuta el runner crea por defecto un repositorio SHA-1.
- **Corrección aplicada:** configurar `init.defaultObjectFormat=sha256` globalmente en el runner antes de ejecutar `actions/checkout`.
- **Control permanente:** el paso de configuración debe ejecutarse antes del checkout; verificar que el fetch termina correctamente antes de iniciar Gradle.
