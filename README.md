# InventarioTiendas

Aplicación Android para la gestión de un inventario de tiendas de campaña utilizadas por un grupo scout. Permite registrar, consultar y actualizar información sobre cada tienda, incluyendo su estado, tipo, número de piquetas y gomas, fecha de revisión y posibles reparaciones.

## ✨ Características

- **Inicio de sesión con Firebase Authentication**
- **Listado dinámico de tiendas con búsqueda integrada**
- **Creación, edición y eliminación de tiendas**
- **Visualización del estado de cada tienda con colores distintivos**
- **Selección de reparaciones necesarias y anotaciones sobre imágenes**
- **Persistencia en Firebase Firestore con sincronización en tiempo real**
- **Uso sin conexión: se ve la última copia y los cambios se envían al recuperar la cobertura**
- **Aviso si dos personas cambian lo mismo a la vez**
- **Modo claro y oscuro**
- **Informe en PDF por estado, con una página por tienda**

## 🛠️ Tecnologías utilizadas

- Kotlin
- Android SDK (View Binding)
- Firebase (Auth + Firestore)
- Material Design
- RecyclerView
- Anotaciones personalizadas sobre imágenes (`AnnotationView`)

## 📱 Capturas de pantalla

_¡Próximamente!_

## 🧩 Estructura del proyecto

```
com.example.inventariotiendas
├── LoginActivity.kt             # Acceso y recuperación de contraseña
├── ErroresAcceso.kt             # Errores de acceso en español
├── ListaTiendasActivity.kt      # Lista con buscador y filtros
├── TiendaAdapter.kt             # Tarjeta de cada tienda
├── FiltroTiendas.kt             # Lógica de búsqueda y filtro
├── DetalleTiendaActivity.kt     # Crear, editar y borrar una tienda
├── Formulario.kt                # Datos que se editan: comparación, conflictos y marcas
├── AnnotationView.kt            # Dibujo sobre el que se marcan los daños
├── InformePdf.kt                # Informe en PDF, una página por tienda
├── SimboloMarca.kt              # Símbolos de las marcas, en pantalla y en el informe
├── Privacidad.kt               # Enlace a la política de privacidad (docs/privacidad.html)
├── GrupoUsuario.kt              # Grupo del usuario, también sin conexión
├── Bordes.kt                    # Espacio para las barras del sistema
└── Tienda.kt                    # Documento de Firestore
```

Los colores están en `res/values/colors.xml` y su versión oscura en `res/values-night/colors.xml`.
La tipografía Barlow se usa con licencia OFL (`licenses/Barlow-OFL.txt`).

## 🧪 Pruebas

- Lógica: `./gradlew testDebugUnitTest`
- En un emulador: `./gradlew connectedDebugAndroidTest`. No lo ejecutes con tu móvil conectado, porque
  puede desinstalar la app.

Las pruebas de lista, guardado y conflictos usan un Firebase local, nunca los datos reales. Inícialo antes con
`firebase emulators:start --only auth,firestore --project <ID de proyecto de google-services.json>`.
Si no está en marcha, se omiten.

## 🚀 Versión para repartir

1. Sube `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Ejecuta `./gradlew assembleRelease`. El APK queda en `app/build/outputs/apk/release/`.
   Para Google Play, `./gradlew bundleRelease`: el AAB queda en `app/build/outputs/bundle/release/`.

La clave de firma se lee de `ClavesAndroid/inventario-tiendas.properties`, en la carpeta del usuario
(`storeFile`, `storePassword`, `keyAlias` y `keyPassword`). Hay que firmar siempre con la misma: si se
pierde, nadie podrá actualizar la app sin desinstalarla.

## 🔒 Reglas de Firestore

`firestore.rules` es la copia de las reglas publicadas: cada persona solo accede a las tiendas de su grupo.
Si las cambias aquí, publícalas también en la consola de Firebase.

## 📦 Instalación y ejecución

1. Clona este repositorio:
   ```bash
   git clone https://github.com/tuusuario/InventarioTiendas.git
   ```

2. Abre el proyecto en **Android Studio**.

3. Configura Firebase:
   - Crea un proyecto en [Firebase Console](https://console.firebase.google.com/).
   - Descarga el archivo `google-services.json` y colócalo en `app/`.

4. Ejecuta la aplicación en un emulador o dispositivo físico.

## ✅ Tareas pendientes

- [ ] Subir capturas de pantalla
- [ ] Validaciones más estrictas en formularios
- [ ] Internacionalización (soporte multiidioma)

## 🤝 Contribuciones

¡Se agradecen contribuciones! Puedes abrir issues o pull requests con mejoras o correcciones.

## 📄 Licencia

Este proyecto está licenciado bajo la [MIT License](LICENSE).
