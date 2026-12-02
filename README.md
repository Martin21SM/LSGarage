# LS Garage — Programación Android (Evaluación final)

Aplicación Android en **Java** (Android Studio) inspirada en Los Santos (GTA V). El dueño inicia sesión, registra sus autos por **patente**, ve su **estado** (gasolina, motor y condición) y **rastrea su auto en tiempo real** sobre un mapa de Los Santos dibujado por la propia app.

> Proyecto académico. El mapa, la paleta y los íconos son diseño propio. No se usan logos, mapas ni assets oficiales de Rockstar Games.

---

## 1. Requisitos de ejecución

| Ítem | Valor |
|---|---|
| Android Studio | Koala / Ladybug o superior |
| JDK | 17 |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 |
| compileSdk / targetSdk | 34 |
| minSdk | 24 (Android 7.0) |
| Firebase | Authentication + Cloud Firestore (BoM 33.1.2) |
| Dispositivo | Android físico recomendado (GPS sí, sensores sí, emulador: GPS simulado) |

### Puesta en marcha

1. En Android Studio: **New Project → Empty Views Activity**, Language **Java**, package `com.example.lsgarage`, minimum SDK 24.
2. Reemplazar el contenido de `app/` y los archivos de Gradle (`settings.gradle`, `build.gradle`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`) por los de este repositorio.
3. **Firebase** (obligatorio para compilar):
   - Crear un proyecto en <https://console.firebase.google.com> (entorno de prueba autorizado).
   - Agregar una app Android con el package `com.example.lsgarage`.
   - Descargar `google-services.json` y copiarlo en `app/google-services.json`. **Este archivo no se sube al repositorio** (está en `.gitignore`).
   - *Authentication → Sign-in method →* habilitar **Correo/contraseña**.
   - *Firestore Database →* crear base de datos y pegar las reglas de `firestore.rules` en la pestaña **Reglas**.
4. Sincronizar Gradle (**Sync Project**) y ejecutar en el dispositivo (**Run**).
5. Para el rastreo GPS real: activar la ubicación del teléfono y aceptar el permiso. Sin GPS la app usa el **modo simulación**.

---

## 2. Cumplimiento de la pauta

| Requisito de la pauta | Implementación | Archivo(s) |
|---|---|---|
| Layouts: ConstraintLayout, LinearLayout, TableLayout | Splash/ítems (Constraint), menús y formularios (Linear), ficha técnica (Table) | `res/layout/*.xml` |
| Widgets: TextView, EditText, Button, CheckBox, RadioButton, ProgressBar, RatingBar, ImageView, Spinner, RecyclerView, ScrollView, CardView | Todos presentes (ver tabla de abajo) | `res/layout/*.xml` |
| ≥ 4 Activities funcionales | Login, Main, CarList, CarForm, CarDetail, Tracking, CloudCars (7) + Splash (no cuenta) | `*Activity.java` |
| ≥ 5 Intents implícitos | `ACTION_DIAL`, `ACTION_VIEW` (geo), `ACTION_VIEW` (https), `ACTION_SEND`, `ACTION_SENDTO` (mailto) | `MainActivity`, `CarDetailActivity` |
| ≥ 3 Intents explícitos | Main→CarList/CloudCars/Tracking, CarList→CarForm/CarDetail, CarDetail→CarForm/Tracking, Splash→Login/Main | varios |
| Transferir información entre Activities | Extra `car_id` (SQLite id o -1 para alta) | `CarListActivity.EXTRA_CAR_ID` |
| Ciclo de vida | `onResume` recarga datos, `onPause` apaga GPS/sensor/hilo, `onDestroy` libera recursos | `TrackingActivity`, `CarDetailActivity` |
| Proceso en segundo plano sin bloquear la UI | Hilo `sim-route-thread` + `Handler`; `Executor` para escribir en SQLite | `TrackingActivity` |
| Sensor con finalidad funcional | Acelerómetro: detecta impactos, baja la condición del auto y dispara alerta | `TrackingActivity.onSensorChanged` |
| GPS y mapa | `LocationManager` (GPS real) + mapa dibujado de Los Santos con el auto en tiempo real | `TrackingActivity`, `GeoMapper`, `GtaMapView` |
| Permisos en tiempo de ejecución | `ActivityResultContracts.RequestMultiplePermissions` (ubicación) | `TrackingActivity` |
| ≥ 2 tipos de multimedia | Imágenes (VectorDrawable), animaciones (`ObjectAnimator`, `ValueAnimator` de pulso), audio (`ToneGenerator`) | `SplashActivity`, `CarDetailActivity`, `GtaMapView` |
| SQLite con CRUD y persistencia offline | `DBHelper`: insert, getAll, getById, update, updateStatus, delete | `db/DBHelper.java` |
| Firebase Firestore con CRUD | Listener en tiempo real + add/set/delete, confirmación antes de borrar | `CloudCarsActivity.java` |
| Firebase Authentication | Registro, inicio y cierre de sesión | `LoginActivity`, `MainActivity` |
| Validaciones | Obligatorios, formato de patente, rango 0–100, correo, largo de contraseña, duplicados | `util/Validator.java`, formularios |
| Manejo de excepciones y errores | `FirebaseNetworkException`, `SecurityException` (GPS), mensajes con `Toast`/`TextView` | `LoginActivity`, `TrackingActivity` |
| Reglas de seguridad y control de acceso | Cada dueño solo accede a sus autos (`ownerUid == auth.uid`) | `firestore.rules` |
| Integración IoT | Voluntaria, no implementada en esta entrega | — |

### Widgets por pantalla

| Pantalla | Layout | Widgets principales |
|---|---|---|
| SplashActivity | ConstraintLayout | ImageView animado, ProgressBar |
| LoginActivity | ScrollView + LinearLayout | EditText, CheckBox (mostrar clave / recordar correo), Button, ProgressBar |
| MainActivity | ScrollView + LinearLayout | CardView, ImageView, Button (acciones implícitas) |
| CarListActivity | Toolbar + RecyclerView | CardView por ítem, FloatingActionButton |
| CarFormActivity | ScrollView + LinearLayout | EditText, Spinner ×2, RadioButton ×2, CheckBox, RatingBar |
| CarDetailActivity | ScrollView + TableLayout | TableLayout, ProgressBar animada, RatingBar, ImageView, CardView |
| TrackingActivity | LinearLayout + CardView | GtaMapView, ProgressBar, CheckBox, RadioButton ×3, Button |
| CloudCarsActivity | CoordinatorLayout + RecyclerView | Diálogo con EditText/CheckBox, ProgressBar |

---

## 3. Mapa de navegación

```
Splash ──(sesión activa)──► Main ◄──(login/registro)── Login
                             │
        ┌────────────────────┼───────────────────────┐
        ▼                    ▼                       ▼
     CarList ──► CarForm   CloudCars (Firestore)   Tracking (GTA)
        │          ▲                                 ▲
        ▼          │                                 │
     CarDetail ────┴─────────(Editar)  ──(Ver en mapa)┘
```

## 4. Intents

**Explícitos** (navegación interna, con extras):

| Origen | Destino | Dato transferido |
|---|---|---|
| Splash | Login / Main | — |
| Login | Main | — |
| Main | CarList, CloudCars, Tracking | — |
| CarList | CarForm | `car_id = -1` (alta) |
| CarList | CarDetail | `car_id` |
| CarDetail | CarForm | `car_id` (edición) |
| CarDetail | Tracking | `car_id` |

**Implícitos** (apps del sistema):

| Acción | URI / extra | Dónde |
|---|---|---|
| `ACTION_DIAL` | `tel:` del mecánico | Main, CarDetail |
| `ACTION_VIEW` | `geo:` con la última posición | Main (Maps), CarDetail (última posición) |
| `ACTION_VIEW` | `https://` wiki de GTA | Main |
| `ACTION_SEND` | `text/plain` con el estado | Main, CarDetail |
| `ACTION_SENDTO` | `mailto:` del taller | Main |

Se verifica con `resolveActivity()` antes de lanzar; si no hay app, se muestra un mensaje. (`<queries>` en el manifiesto para Android 11+).

---

## 5. Almacenamiento: qué va en SQLite y qué en Firestore

| Dato | Dónde | Motivo |
|---|---|---|
| Autos del garage local, con telemetría (posición, gasolina, condición) | **SQLite** | Telemetría de alta frecuencia y uso sin Internet. |
| Autos del garage en la nube | **Firestore** | Respaldo remoto, accesible desde otro dispositivo, con reglas por dueño. |
| Sesión del dueño | **Firebase Auth** | Credenciales gestionadas por Firebase; la app no guarda contraseñas. |
| Recordar correo | **SharedPreferences** | Dato no sensible, local. |

No se exige sincronización entre ambas bases.

---

## 6. Telemetría y reglas de negocio

- **Gasolina:** se descuenta 1 % cada 400 m recorridos (GPS o simulación).
- **Impacto:** si el acelerómetro supera 18 m/s² sobre la gravedad, la condición baja 1 punto (cooldown de 3 s) y suena una alerta.
- **Estado:** el auto está en *óptimas condiciones* si tiene gasolina ≥ 20 %, motor en buen estado y condición ≥ 3 de 5. En otro caso, *requiere atención*.
- **Mapa:** el primer fix GPS ancla el auto en **Downtown**. Cada metro real se traduce a 1/2.5 unidades del mapa (norte arriba). El botón *Recalibrar* vuelve a anclar.

---

## 7. Plan de pruebas (≥ 5 requeridas)

Completar la columna *Resultado obtenido* al ejecutar cada prueba en el dispositivo.

| # | Prueba | Resultado esperado | Resultado obtenido | Hallazgo / acción |
|---|---|---|---|---|
| 1 | **Navegación** | Splash → Login (sin sesión) o Main (con sesión). Cada tarjeta y botón abre su pantalla. Botón atrás vuelve a la pantalla anterior. | | |
| 2 | **Validaciones** | Patente inválida (`AB12`) muestra error; patente en formato `AB1234` o `BCDF12` se acepta. Gasolina fuera de 0–100 muestra error. Correo y contraseña (<6) rechazados. Patente duplicada se rechaza. | | |
| 3 | **CRUD SQLite** | Crear, listar, editar y eliminar (con confirmación). Al cerrar y abrir la app los datos siguen y funcionan en modo avión. | | |
| 4 | **CRUD Firestore** | Crear, editar y eliminar en la nube; el listado se actualiza solo. Sin conexión muestra error claro. | | |
| 5 | **Seguridad y permisos** | Sin sesión no se accede a *Garage en la nube*. Un dueño no ve autos de otro (regla `ownerUid`, probar con el *Rules Playground* de Firebase). Rechazo del permiso de ubicación activa el modo simulación. | | |
| 6 | **Sensores, GPS y hilos** | Agitar el teléfono registra impacto y suena alerta. La simulación se mueve sin trabar la UI. Con GPS, el auto se mueve al caminar. | | |

**Pruebas de seguridad controladas** (solo sobre la propia app y su entorno autorizado): intentar leer y escribir un documento de otro `ownerUid` desde el *Rules Playground*; intentar escribir `gasolina = 150` (debe rechazar la regla); intentar crear un auto sin sesión.

---

## 8. Capturas de pantalla (mínimo 4)

Agregar en `docs/capturas/`: login, lista de autos, ficha técnica del auto, mapa de rastreo, garage en la nube.

---

## 9. Integración IoT (opcional)

No implementada en esta versión. Podría conectarse un ESP32 que publique gasolina y temperatura del motor, leídos por la app. No otorga puntaje adicional según la pauta.

---

## 10. Limitaciones conocidas

- El mapa es una representación estilizada: no coincide con la geografía real del juego.
- El modo GPS real necesita un teléfono con GPS. En emulador se usa la simulación.
- Las reglas de Firestore deben publicarse antes de usar la nube; si el proyecto está en modo prueba, expiran.
- Los sonidos son tonos generados (`ToneGenerator`). Pueden reemplazarse por archivos en `res/raw/` con `MediaPlayer`.
