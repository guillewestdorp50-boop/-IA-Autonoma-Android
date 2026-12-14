# IA Autónoma para Android

Proyecto Android independiente de NEXO.

## Compilación

El workflow **Build IA Autonoma Android APK** compila una aplicación Android nativa usando el frontend Android oficial de llama.cpp como motor local de inferencia.

- Arquitectura: Android nativo (Kotlin + llama.cpp/JNI).
- Formato de modelos: GGUF.
- Motor local: no requiere API de IA en la nube después de cargar un modelo.
- Modelo previsto para pruebas iniciales: Qwen2.5 0.5B Instruct cuantizado (GGUF).

## APK

En GitHub: **Actions → Build IA Autonoma Android APK → Artifacts**.

El primer artefacto es una compilación Release optimizada firmada con la clave de depuración temporal del runner para permitir la instalación inicial. No es una firma de distribución persistente: antes de publicar actualizaciones que deban instalarse encima de esta versión hay que configurar una clave de firma propia y persistente en GitHub Actions.

## Estado y límites

Esta primera compilación verifica el toolchain Android y el motor local. Todavía no representa la migración completa de la interfaz FastAPI/HTML ni la importación de la base SQLite original. Esos elementos deben integrarse preservando los datos existentes antes de declarar terminada la migración.
