# OpsPulse — Panel Administrativo Interno

**OpsPulse** es una aplicación Android nativa (Kotlin + Jetpack Compose) diseñada exclusivamente como **panel administrativo privado (back-office)** para la gestión operativa y financiera interna de un negocio.

> **Nota sobre el enfoque:** Esta aplicación **no** es un e-commerce público. Está pensada únicamente para que tu equipo interno administre el inventario, registre pedidos provenientes de canales externos y monitoree las ventas y ganancias netas en tiempo real.

---

## Funcionalidades Principales

### 1. Gestión de Inventario (CRUD Completo)
- Crear, visualizar, editar y eliminar productos del catálogo interno.
- Registro por producto de: nombre, categoría, descripción, costo de compra/producción (`USD`), precio de venta al público (`USD`), stock actual y **umbral editable de poco stock**.
- **Alertas visuales** automáticas para productos con stock bajo (`<= umbral`) o agotados (`0` unidades), con filtros rápidos y búsqueda.
- Cálculo en tiempo real de ganancia neta por unidad y margen porcentual.

### 2. Registro y Rastreo de Pedidos
- **Formulario rápido de registro manual** para pedidos recibidos por WhatsApp, redes sociales, llamadas o atención presencial.
- **Descuento automático e inventario atómico:** Al confirmar un pedido, una transacción en Firestore valida el stock disponible y descuenta automáticamente las unidades compradas.
- **Panel de seguimiento** con búsqueda y filtros por estado: `Pendiente`, `En preparación`, `Enviado`, `Entregado` y `Cancelado`.
- Al cancelar un pedido activo, el sistema restaura automáticamente las unidades al inventario dentro de una transacción atómica.

### 3. Dashboard de Estadísticas y Ganancias
- **Métricas del día:** Total vendido hoy, cantidad de pedidos válidos registrados y ganancia neta del día.
- **Métricas del mes en curso:** Ventas acumuladas del mes, ganancia neta mensual y margen porcentual.
- **Gráfico nativo diario** (Canvas en Jetpack Compose) comparando ventas frente a ganancia neta durante los días del mes.
- Resumen inmediato de alertas de poco stock y pedidos recientes.

### 4. Acceso Privado del Equipo y Sincronización en la Nube
- Autenticación obligatoria con **Google Sign-In (Jetpack Credential Manager)**.
- Sincronización en tiempo real mediante **Firebase Firestore** agrupada por espacio de trabajo (`workspace`).
- Invitaciones nominales por correo verificado de Google para compartir el mismo inventario y pedidos entre los miembros del equipo.

---

## Arquitectura y Estructura del Proyecto

- **Lenguaje y UI:** Kotlin, Jetpack Compose, Material Design 3 en modo oscuro ejecutivo de alto contraste (`Space Grotesk` + `Inter`).
- **Estado y Arquitectura:** MVVM (`OpsViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) y capa `OpsRepository`.
- **Backend y Seguridad:** Firebase Authentication + Cloud Firestore con reglas Zero-Trust (`firestore.rules`) y esquema documentado en `firebase-blueprint.json`.

### Esquema de Colecciones en Firestore

```text
/workspaces/{workspaceId}
  ├── name, ownerId, memberUids[], createdAt, updatedAt
  ├── /products/{productId}
  │     └── workspaceId, memberUids[], name, description, category,
  │         unitCost, salePrice, stockQuantity, lowStockThreshold, createdAt, updatedAt
  └── /orders/{orderId}
        └── workspaceId, memberUids[], createdByUid, customerName, customerContact,
            channel, status, notes, items[], totalRevenue, totalCost, netProfit,
            stockDeducted, createdAt, updatedAt

/workspace_invites/{inviteId}
  └── workspaceId, workspaceName, ownerId, invitedEmail, acceptedUid, status, createdAt, updatedAt
```

---

## Compilación y Pruebas

### Requisitos
- Android Studio / Gradle con JDK 11+ y Android SDK (API 36).
- Proyecto Firebase configurado (`app/google-services.json` y `app/src/main/res/values/firebase_applet_config.xml`).

### Ejecutar pruebas unitarias y de reglas de Firestore
```bash
# Pruebas unitarias locales (cálculo de métricas del dashboard)
./gradlew :app:testDebugUnitTest

# Pruebas de reglas de seguridad contra el emulador local de Firestore (puerto 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
