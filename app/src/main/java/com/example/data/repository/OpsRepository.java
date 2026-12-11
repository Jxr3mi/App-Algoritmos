package com.example.data.repository;

import android.content.Context;
import com.example.R;
import com.example.data.firebase.FirestoreErrorHandler;
import com.example.data.firebase.FirestoreErrorHandler.OperationType;
import com.example.data.model.InviteStatus;
import com.example.data.model.Order;
import com.example.data.model.OrderChannel;
import com.example.data.model.OrderItem;
import com.example.data.model.OrderStatus;
import com.example.data.model.Product;
import com.example.data.model.Workspace;
import com.example.data.model.WorkspaceInvite;
import com.example.domain.StarterGroceryCatalog;
import com.example.domain.StarterGroceryCatalog.GrocerySeedItem;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class OpsRepository {

    public interface DataListener<T> {
        void onData(T data);
        void onError(String message);
    }

    public interface ActionCallback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    public static final class OrderLineRequest {
        private final Product product;
        private final long quantity;

        public OrderLineRequest(Product product, long quantity) {
            this.product = product;
            this.quantity = quantity;
        }

        public Product getProduct() {
            return product;
        }

        public long getQuantity() {
            return quantity;
        }
    }

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public OpsRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    public OpsRepository(Context context) {
        this(
                FirebaseFirestore.getInstance(
                        context.getApplicationContext().getString(R.string.firestore_database_id)
                ),
                FirebaseAuth.getInstance()
        );
    }

    private String requireUserId() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid().trim().isEmpty()) {
            throw new IllegalStateException("Debes iniciar sesión con Google antes de operar.");
        }
        return user.getUid();
    }

    private List<String> buildMemberList(List<String> sourceMembers, String uid) {
        Set<String> set = new LinkedHashSet<>();
        if (sourceMembers != null) {
            set.addAll(sourceMembers);
        }
        set.add(uid);
        return new ArrayList<>(set);
    }

    // --- Listeners en tiempo real ---

    public ListenerRegistration observeWorkspaces(String uid, DataListener<List<Workspace>> listener) {
        if (uid == null || uid.trim().isEmpty()) {
            listener.onData(Collections.emptyList());
            return () -> {};
        }
        String path = "workspaces";
        return db.collection(path)
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path);
                        }
                        listener.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                error, "No se pudieron cargar los espacios de trabajo."));
                        return;
                    }
                    if (snapshot != null) {
                        List<Workspace> list = snapshot.toObjects(
                                Workspace.class,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        );
                        listener.onData(list);
                    }
                });
    }

    public ListenerRegistration observeProducts(String workspaceId, String uid, DataListener<List<Product>> listener) {
        if (workspaceId == null || workspaceId.trim().isEmpty() || uid == null || uid.trim().isEmpty()) {
            listener.onData(Collections.emptyList());
            return () -> {};
        }
        String path = "workspaces/" + workspaceId + "/products";
        return db.collection("workspaces")
                .document(workspaceId)
                .collection("products")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path);
                        }
                        listener.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                error, "No se pudo cargar el inventario."));
                        return;
                    }
                    if (snapshot != null) {
                        List<Product> list = new ArrayList<>(snapshot.toObjects(
                                Product.class,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ));
                        list.sort(Comparator.comparing(p -> p.getName().toLowerCase(Locale.getDefault())));
                        listener.onData(list);
                    }
                });
    }

    public ListenerRegistration observeOrders(String workspaceId, String uid, DataListener<List<Order>> listener) {
        if (workspaceId == null || workspaceId.trim().isEmpty() || uid == null || uid.trim().isEmpty()) {
            listener.onData(Collections.emptyList());
            return () -> {};
        }
        String path = "workspaces/" + workspaceId + "/orders";
        return db.collection("workspaces")
                .document(workspaceId)
                .collection("orders")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path);
                        }
                        listener.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                error, "No se pudieron cargar los pedidos."));
                        return;
                    }
                    if (snapshot != null) {
                        List<Order> list = new ArrayList<>(snapshot.toObjects(
                                Order.class,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ));
                        list.sort((a, b) -> {
                            long secA = a.getCreatedAt() != null ? a.getCreatedAt().getSeconds() : 0L;
                            long secB = b.getCreatedAt() != null ? b.getCreatedAt().getSeconds() : 0L;
                            return Long.compare(secB, secA);
                        });
                        listener.onData(list);
                    }
                });
    }

    public ListenerRegistration observeInvitesForOwner(String uid, DataListener<List<WorkspaceInvite>> listener) {
        if (uid == null || uid.trim().isEmpty()) {
            listener.onData(Collections.emptyList());
            return () -> {};
        }
        String path = "workspace_invites";
        return db.collection(path)
                .whereEqualTo("ownerId", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path);
                        }
                        listener.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                error, "No se pudieron cargar las invitaciones enviadas."));
                        return;
                    }
                    if (snapshot != null) {
                        List<WorkspaceInvite> list = new ArrayList<>(snapshot.toObjects(
                                WorkspaceInvite.class,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ));
                        list.sort((a, b) -> {
                            long secA = a.getCreatedAt() != null ? a.getCreatedAt().getSeconds() : 0L;
                            long secB = b.getCreatedAt() != null ? b.getCreatedAt().getSeconds() : 0L;
                            return Long.compare(secB, secA);
                        });
                        listener.onData(list);
                    }
                });
    }

    public ListenerRegistration observeIncomingInvites(String uid, String email, DataListener<List<WorkspaceInvite>> listener) {
        String normalizedEmail = email != null ? email.trim().toLowerCase(Locale.US) : "";
        if (uid == null || uid.trim().isEmpty() || normalizedEmail.isEmpty()) {
            listener.onData(Collections.emptyList());
            return () -> {};
        }
        String path = "workspace_invites";
        return db.collection(path)
                .whereEqualTo("invitedEmail", normalizedEmail)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        if (auth.getCurrentUser() != null && uid.equals(auth.getCurrentUser().getUid())) {
                            FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path);
                        }
                        listener.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                error, "No se pudieron cargar las invitaciones recibidas."));
                        return;
                    }
                    if (snapshot != null) {
                        List<WorkspaceInvite> all = snapshot.toObjects(
                                WorkspaceInvite.class,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        );
                        List<WorkspaceInvite> filtered = new ArrayList<>();
                        for (WorkspaceInvite inv : all) {
                            if (InviteStatus.PENDING.name().equals(inv.getStatus())
                                    || InviteStatus.ACCEPTED.name().equals(inv.getStatus())) {
                                filtered.add(inv);
                            }
                        }
                        listener.onData(filtered);
                    }
                });
    }

    // --- Espacio de trabajo y catálogo inicial ---

    public void ensureDefaultWorkspace(String displayName, ActionCallback<String> callback) {
        String path = "workspaces";
        try {
            String uid = requireUserId();
            db.collection("workspaces")
                    .whereArrayContains("memberUids", uid)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(existing -> {
                        if (!existing.isEmpty()) {
                            callback.onSuccess(existing.getDocuments().get(0).getId());
                            return;
                        }
                        String cleanName = displayName != null ? displayName.trim() : "";
                        if (cleanName.length() > 40) {
                            cleanName = cleanName.substring(0, 40);
                        }
                        String workspaceName = !cleanName.isEmpty()
                                ? "Abarrotes " + cleanName
                                : "Tienda de Abarrotes";
                        if (workspaceName.length() > 80) {
                            workspaceName = workspaceName.substring(0, 80);
                        }

                        DocumentReference docRef = db.collection("workspaces").document();
                        List<String> members = Collections.singletonList(uid);
                        Map<String, Object> payload = new HashMap<>();
                        payload.put("name", workspaceName);
                        payload.put("ownerId", uid);
                        payload.put("memberUids", members);
                        payload.put("createdAt", FieldValue.serverTimestamp());
                        payload.put("updatedAt", FieldValue.serverTimestamp());

                        docRef.set(payload)
                                .addOnSuccessListener(unused -> writeStarterGroceryBatch(docRef.getId(), members, new ActionCallback<Integer>() {
                                    @Override
                                    public void onSuccess(Integer count) {
                                        callback.onSuccess(docRef.getId());
                                    }

                                    @Override
                                    public void onError(String message) {
                                        callback.onSuccess(docRef.getId());
                                    }
                                }))
                                .addOnFailureListener(e -> {
                                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path);
                                    callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                            e, "No se pudo crear el espacio de trabajo."));
                                });
                    })
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo verificar el espacio de trabajo."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path);
            callback.onError(e.getMessage());
        }
    }

    public void seedGroceryCatalogIfEmpty(
            String workspaceId,
            List<String> memberUids,
            ActionCallback<Integer> callback
    ) {
        String path = "workspaces/" + workspaceId + "/products";
        try {
            String uid = requireUserId();
            if (workspaceId == null || workspaceId.trim().isEmpty()) {
                callback.onError("Espacio de trabajo inválido.");
                return;
            }
            List<String> members = buildMemberList(memberUids, uid);
            CollectionReference productsCol = db.collection("workspaces")
                    .document(workspaceId)
                    .collection("products");

            // IMPORTANTE: Incluir whereArrayContains("memberUids", uid) para cumplir con allow list
            productsCol.whereArrayContains("memberUids", uid)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        if (!snapshot.isEmpty()) {
                            callback.onSuccess(0);
                            return;
                        }
                        writeStarterGroceryBatch(workspaceId, members, callback);
                    })
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo comprobar el inventario actual."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path);
            callback.onError(e.getMessage());
        }
    }

    private void writeStarterGroceryBatch(
            String workspaceId,
            List<String> memberUids,
            ActionCallback<Integer> callback
    ) {
        String path = "workspaces/" + workspaceId + "/products";
        CollectionReference productsCol = db.collection("workspaces")
                .document(workspaceId)
                .collection("products");
        WriteBatch batch = db.batch();
        List<GrocerySeedItem> items = StarterGroceryCatalog.getItems();

        for (GrocerySeedItem item : items) {
            DocumentReference docRef = productsCol.document();
            Map<String, Object> payload = new HashMap<>();
            payload.put("workspaceId", workspaceId);
            payload.put("memberUids", memberUids);
            payload.put("name", item.getName());
            payload.put("description", item.getDescription());
            payload.put("category", item.getCategory());
            payload.put("unitCost", item.getUnitCost());
            payload.put("salePrice", item.getSalePrice());
            payload.put("stockQuantity", item.getStockQuantity());
            payload.put("lowStockThreshold", item.getLowStockThreshold());
            payload.put("createdAt", FieldValue.serverTimestamp());
            payload.put("updatedAt", FieldValue.serverTimestamp());
            batch.set(docRef, payload);
        }

        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(items.size()))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path);
                    callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                            e, "No se pudieron guardar los productos de abarrotes."));
                });
    }

    public void updateWorkspaceName(String workspaceId, String newName, ActionCallback<Void> callback) {
        String path = "workspaces/" + workspaceId;
        try {
            requireUserId();
            String trimmed = newName != null ? newName.trim() : "";
            if (trimmed.isEmpty() || trimmed.length() > 80) {
                callback.onError("El nombre del negocio debe tener entre 1 y 80 caracteres.");
                return;
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("name", trimmed);
            updates.put("updatedAt", FieldValue.serverTimestamp());

            db.collection("workspaces").document(workspaceId)
                    .update(updates)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo renombrar el negocio."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
            callback.onError(e.getMessage());
        }
    }

    // --- CRUD Productos ---

    public void createProduct(
            String workspaceId,
            List<String> memberUids,
            String name,
            String description,
            String category,
            double unitCost,
            double salePrice,
            long stockQuantity,
            long lowStockThreshold,
            ActionCallback<Void> callback
    ) {
        String path = "workspaces/" + workspaceId + "/products";
        try {
            String uid = requireUserId();
            String validationError = validateProductInputs(
                    workspaceId, name, description, category, unitCost, salePrice, stockQuantity, lowStockThreshold);
            if (validationError != null) {
                callback.onError(validationError);
                return;
            }

            List<String> members = buildMemberList(memberUids, uid);
            DocumentReference docRef = db.collection("workspaces")
                    .document(workspaceId)
                    .collection("products")
                    .document();
            String docPath = docRef.getPath();

            Map<String, Object> payload = new HashMap<>();
            payload.put("workspaceId", workspaceId);
            payload.put("memberUids", members);
            payload.put("name", name.trim());
            payload.put("description", description != null ? description.trim() : "");
            payload.put("category", category.trim());
            payload.put("unitCost", unitCost);
            payload.put("salePrice", salePrice);
            payload.put("stockQuantity", stockQuantity);
            payload.put("lowStockThreshold", lowStockThreshold);
            payload.put("createdAt", FieldValue.serverTimestamp());
            payload.put("updatedAt", FieldValue.serverTimestamp());

            docRef.set(payload)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, docPath);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo guardar el producto."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path);
            callback.onError(e.getMessage());
        }
    }

    public void updateProduct(
            String workspaceId,
            String productId,
            String name,
            String description,
            String category,
            double unitCost,
            double salePrice,
            long stockQuantity,
            long lowStockThreshold,
            ActionCallback<Void> callback
    ) {
        String path = "workspaces/" + workspaceId + "/products/" + productId;
        try {
            requireUserId();
            if (productId == null || productId.trim().isEmpty()) {
                callback.onError("Identificador de producto inválido.");
                return;
            }
            String validationError = validateProductInputs(
                    workspaceId, name, description, category, unitCost, salePrice, stockQuantity, lowStockThreshold);
            if (validationError != null) {
                callback.onError(validationError);
                return;
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("name", name.trim());
            updates.put("description", description != null ? description.trim() : "");
            updates.put("category", category.trim());
            updates.put("unitCost", unitCost);
            updates.put("salePrice", salePrice);
            updates.put("stockQuantity", stockQuantity);
            updates.put("lowStockThreshold", lowStockThreshold);
            updates.put("updatedAt", FieldValue.serverTimestamp());

            db.collection("workspaces").document(workspaceId)
                    .collection("products").document(productId)
                    .update(updates)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo actualizar el producto."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
            callback.onError(e.getMessage());
        }
    }

    public void deleteProduct(String workspaceId, String productId, ActionCallback<Void> callback) {
        String path = "workspaces/" + workspaceId + "/products/" + productId;
        try {
            requireUserId();
            if (workspaceId == null || workspaceId.trim().isEmpty()
                    || productId == null || productId.trim().isEmpty()) {
                callback.onError("Producto inválido.");
                return;
            }
            db.collection("workspaces").document(workspaceId)
                    .collection("products").document(productId)
                    .delete()
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo eliminar el producto."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path);
            callback.onError(e.getMessage());
        }
    }

    private String validateProductInputs(
            String workspaceId,
            String name,
            String description,
            String category,
            double unitCost,
            double salePrice,
            long stockQuantity,
            long lowStockThreshold
    ) {
        if (workspaceId == null || workspaceId.trim().isEmpty()) {
            return "Espacio de trabajo inválido.";
        }
        String cleanName = name != null ? name.trim() : "";
        String cleanDesc = description != null ? description.trim() : "";
        String cleanCategory = category != null ? category.trim() : "";
        if (cleanName.isEmpty() || cleanName.length() > 100) {
            return "El nombre debe tener entre 1 y 100 caracteres.";
        }
        if (cleanDesc.length() > 400) {
            return "La descripción no puede superar 400 caracteres.";
        }
        if (cleanCategory.isEmpty() || cleanCategory.length() > 50) {
            return "La categoría debe tener entre 1 y 50 caracteres.";
        }
        if (unitCost < 0.0 || unitCost > 1_000_000.0) {
            return "El costo unitario es inválido.";
        }
        if (salePrice < 0.0 || salePrice > 1_000_000.0) {
            return "El precio de venta es inválido.";
        }
        if (stockQuantity < 0L || stockQuantity > 1_000_000L) {
            return "El stock debe ser mayor o igual a 0.";
        }
        if (lowStockThreshold < 0L || lowStockThreshold > 100_000L) {
            return "El umbral de stock bajo es inválido.";
        }
        return null;
    }

    // --- Pedidos con transacción atómica de descuento/restauración de stock ---

    public void createOrderWithStockDeduction(
            String workspaceId,
            List<String> memberUids,
            String customerName,
            String customerContact,
            OrderChannel channel,
            String notes,
            List<OrderLineRequest> requestedLines,
            ActionCallback<Void> callback
    ) {
        String basePath = "workspaces/" + workspaceId + "/orders";
        try {
            String uid = requireUserId();
            String cleanCustomer = customerName != null ? customerName.trim() : "";
            String cleanContact = customerContact != null ? customerContact.trim() : "";
            String cleanNotes = notes != null ? notes.trim() : "";

            if (workspaceId == null || workspaceId.trim().isEmpty()) {
                callback.onError("Espacio de trabajo inválido.");
                return;
            }
            if (cleanCustomer.isEmpty() || cleanCustomer.length() > 100) {
                callback.onError("Ingresa el nombre del cliente (1-100 caracteres).");
                return;
            }
            if (cleanContact.length() > 80) {
                callback.onError("El contacto no puede superar 80 caracteres.");
                return;
            }
            if (cleanNotes.length() > 400) {
                callback.onError("Las notas no pueden superar 400 caracteres.");
                return;
            }

            List<OrderLineRequest> validLines = new ArrayList<>();
            if (requestedLines != null) {
                for (OrderLineRequest line : requestedLines) {
                    if (line.getQuantity() > 0L) {
                        validLines.add(line);
                    }
                }
            }
            if (validLines.isEmpty() || validLines.size() > 30) {
                callback.onError("Selecciona entre 1 y 30 productos para registrar el pedido.");
                return;
            }

            List<String> members = buildMemberList(memberUids, uid);
            DocumentReference orderDocRef = db.collection("workspaces")
                    .document(workspaceId)
                    .collection("orders")
                    .document();
            String orderPath = orderDocRef.getPath();

            db.runTransaction(transaction -> {
                // 1. Todas las lecturas primero
                List<DocumentReference> productRefs = new ArrayList<>();
                List<Long> newStocks = new ArrayList<>();
                List<Map<String, Object>> itemPayloads = new ArrayList<>();

                double totalRevenue = 0.0;
                double totalCost = 0.0;

                for (OrderLineRequest line : validLines) {
                    Product product = line.getProduct();
                    long qty = line.getQuantity();
                    DocumentReference prodRef = db.collection("workspaces")
                            .document(workspaceId)
                            .collection("products")
                            .document(product.getId());
                    DocumentSnapshot snap = transaction.get(prodRef);
                    if (!snap.exists()) {
                        throw new IllegalStateException(
                                "El producto '" + product.getName() + "' ya no existe en el inventario.");
                    }
                    Long stockVal = snap.getLong("stockQuantity");
                    long currentStock = stockVal != null ? stockVal : 0L;
                    if (currentStock < qty) {
                        throw new IllegalStateException(
                                "Stock insuficiente para '" + product.getName()
                                        + "'. Disponible: " + currentStock + ", solicitado: " + qty + ".");
                    }

                    String latestName = snap.getString("name");
                    if (latestName == null) {
                        latestName = product.getName();
                    }
                    if (latestName.length() > 100) {
                        latestName = latestName.substring(0, 100);
                    }
                    Double latestCostObj = snap.getDouble("unitCost");
                    double latestCost = latestCostObj != null ? latestCostObj : product.getUnitCost();
                    Double latestPriceObj = snap.getDouble("salePrice");
                    double latestPrice = latestPriceObj != null ? latestPriceObj : product.getSalePrice();

                    totalRevenue += latestPrice * qty;
                    totalCost += latestCost * qty;

                    Map<String, Object> itemMap = new HashMap<>();
                    itemMap.put("productId", product.getId());
                    itemMap.put("productName", latestName);
                    itemMap.put("quantity", qty);
                    itemMap.put("unitCost", latestCost);
                    itemMap.put("salePrice", latestPrice);

                    productRefs.add(prodRef);
                    newStocks.add(currentStock - qty);
                    itemPayloads.add(itemMap);
                }

                // 2. Escrituras atómicas: descontar stock y crear pedido
                for (int i = 0; i < productRefs.size(); i++) {
                    Map<String, Object> stockUpdate = new HashMap<>();
                    stockUpdate.put("stockQuantity", newStocks.get(i));
                    stockUpdate.put("updatedAt", FieldValue.serverTimestamp());
                    transaction.update(productRefs.get(i), stockUpdate);
                }

                double netProfit = totalRevenue - totalCost;
                Map<String, Object> orderPayload = new HashMap<>();
                orderPayload.put("workspaceId", workspaceId);
                orderPayload.put("memberUids", members);
                orderPayload.put("createdByUid", uid);
                orderPayload.put("customerName", cleanCustomer);
                orderPayload.put("customerContact", cleanContact);
                orderPayload.put("channel", channel.name());
                orderPayload.put("status", OrderStatus.PENDING.name());
                orderPayload.put("notes", cleanNotes);
                orderPayload.put("items", itemPayloads);
                orderPayload.put("totalRevenue", totalRevenue);
                orderPayload.put("totalCost", totalCost);
                orderPayload.put("netProfit", netProfit);
                orderPayload.put("stockDeducted", true);
                orderPayload.put("createdAt", FieldValue.serverTimestamp());
                orderPayload.put("updatedAt", FieldValue.serverTimestamp());

                transaction.set(orderDocRef, orderPayload);
                return null;
            }).addOnSuccessListener(unused -> callback.onSuccess(null))
              .addOnFailureListener(e -> {
                  FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, orderPath);
                  callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                          e, "No se pudo registrar el pedido."));
              });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, basePath);
            callback.onError(e.getMessage());
        }
    }

    public void updateOrderStatus(
            String workspaceId,
            Order order,
            OrderStatus newStatus,
            ActionCallback<Void> callback
    ) {
        String path = "workspaces/" + workspaceId + "/orders/" + order.getId();
        try {
            requireUserId();
            if (workspaceId == null || workspaceId.trim().isEmpty() || order.getId().trim().isEmpty()) {
                callback.onError("Pedido inválido.");
                return;
            }
            if (order.statusEnum() == OrderStatus.CANCELLED) {
                callback.onError("Un pedido cancelado no puede cambiar de estado.");
                return;
            }
            if (order.statusEnum() == newStatus) {
                callback.onSuccess(null);
                return;
            }

            DocumentReference orderRef = db.collection("workspaces")
                    .document(workspaceId)
                    .collection("orders")
                    .document(order.getId());

            if (newStatus == OrderStatus.CANCELLED) {
                db.runTransaction(transaction -> {
                    DocumentSnapshot orderSnap = transaction.get(orderRef);
                    if (!orderSnap.exists()) {
                        throw new IllegalStateException("El pedido no existe.");
                    }
                    String currentStatus = orderSnap.getString("status");
                    if (OrderStatus.CANCELLED.name().equals(currentStatus)) {
                        throw new IllegalStateException("El pedido ya fue cancelado.");
                    }
                    Boolean deductedObj = orderSnap.getBoolean("stockDeducted");
                    boolean wasDeducted = deductedObj != null && deductedObj;

                    List<DocumentReference> refsToRestore = new ArrayList<>();
                    List<Long> restoredQuantities = new ArrayList<>();

                    if (wasDeducted) {
                        for (OrderItem item : order.getItems()) {
                            if (item.getProductId().trim().isEmpty() || item.getQuantity() <= 0L) {
                                continue;
                            }
                            DocumentReference prodRef = db.collection("workspaces")
                                    .document(workspaceId)
                                    .collection("products")
                                    .document(item.getProductId());
                            DocumentSnapshot prodSnap = transaction.get(prodRef);
                            if (prodSnap.exists()) {
                                Long currentStockObj = prodSnap.getLong("stockQuantity");
                                long currentStock = currentStockObj != null ? currentStockObj : 0L;
                                refsToRestore.add(prodRef);
                                restoredQuantities.add(currentStock + item.getQuantity());
                            }
                        }
                    }

                    for (int i = 0; i < refsToRestore.size(); i++) {
                        Map<String, Object> prodUpdate = new HashMap<>();
                        prodUpdate.put("stockQuantity", restoredQuantities.get(i));
                        prodUpdate.put("updatedAt", FieldValue.serverTimestamp());
                        transaction.update(refsToRestore.get(i), prodUpdate);
                    }

                    Map<String, Object> orderUpdate = new HashMap<>();
                    orderUpdate.put("status", OrderStatus.CANCELLED.name());
                    orderUpdate.put("stockDeducted", false);
                    orderUpdate.put("updatedAt", FieldValue.serverTimestamp());
                    transaction.update(orderRef, orderUpdate);
                    return null;
                }).addOnSuccessListener(unused -> callback.onSuccess(null))
                  .addOnFailureListener(e -> {
                      FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
                      callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                              e, "No se pudo cancelar el pedido."));
                  });
            } else {
                Map<String, Object> updates = new HashMap<>();
                updates.put("status", newStatus.name());
                updates.put("updatedAt", FieldValue.serverTimestamp());
                orderRef.update(updates)
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(e -> {
                            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
                            callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                    e, "No se pudo actualizar el estado del pedido."));
                        });
            }
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
            callback.onError(e.getMessage());
        }
    }

    // --- Invitaciones y Equipo ---

    public void inviteMemberByEmail(
            String workspaceId,
            String workspaceName,
            String invitedEmail,
            ActionCallback<Void> callback
    ) {
        String path = "workspace_invites";
        try {
            String uid = requireUserId();
            String cleanEmail = invitedEmail != null ? invitedEmail.trim().toLowerCase(Locale.US) : "";
            if (cleanEmail.length() < 3 || cleanEmail.length() > 120 || !cleanEmail.contains("@")) {
                callback.onError("Ingresa un correo electrónico de Google válido.");
                return;
            }
            DocumentReference docRef = db.collection("workspace_invites").document();
            String docPath = docRef.getPath();

            String safeWsName = workspaceName != null ? workspaceName : "";
            if (safeWsName.length() > 80) {
                safeWsName = safeWsName.substring(0, 80);
            }

            Map<String, Object> payload = new HashMap<>();
            payload.put("workspaceId", workspaceId);
            payload.put("workspaceName", safeWsName);
            payload.put("ownerId", uid);
            payload.put("invitedEmail", cleanEmail);
            payload.put("acceptedUid", "");
            payload.put("status", InviteStatus.PENDING.name());
            payload.put("createdAt", FieldValue.serverTimestamp());
            payload.put("updatedAt", FieldValue.serverTimestamp());

            docRef.set(payload)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, docPath);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo enviar la invitación."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path);
            callback.onError(e.getMessage());
        }
    }

    public void acceptInvite(String inviteId, ActionCallback<Void> callback) {
        String path = "workspace_invites/" + inviteId;
        try {
            String uid = requireUserId();
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", InviteStatus.ACCEPTED.name());
            updates.put("acceptedUid", uid);
            updates.put("updatedAt", FieldValue.serverTimestamp());

            db.collection("workspace_invites").document(inviteId)
                    .update(updates)
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo aceptar la invitación."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path);
            callback.onError(e.getMessage());
        }
    }

    public void completeInviteAndSyncMember(WorkspaceInvite invite, ActionCallback<Void> callback) {
        String workspacePath = "workspaces/" + invite.getWorkspaceId();
        try {
            String uid = requireUserId();
            if (invite.getAcceptedUid().trim().isEmpty()) {
                callback.onError("El operador aún no acepta la invitación.");
                return;
            }
            DocumentReference wsRef = db.collection("workspaces").document(invite.getWorkspaceId());
            wsRef.get().addOnSuccessListener(wsSnap -> {
                Workspace workspace = wsSnap.toObject(Workspace.class);
                if (workspace == null) {
                    callback.onError("No se encontró el espacio de trabajo.");
                    return;
                }
                if (!uid.equals(workspace.getOwnerId())) {
                    callback.onError("Solo el propietario puede habilitar nuevos miembros.");
                    return;
                }

                List<String> updatedMembers = buildMemberList(workspace.getMemberUids(), invite.getAcceptedUid());
                if (updatedMembers.size() > 25) {
                    updatedMembers = new ArrayList<>(updatedMembers.subList(0, 25));
                }
                final List<String> finalMembers = updatedMembers;

                WriteBatch batch = db.batch();
                Map<String, Object> wsUpdate = new HashMap<>();
                wsUpdate.put("memberUids", finalMembers);
                wsUpdate.put("updatedAt", FieldValue.serverTimestamp());
                batch.update(wsRef, wsUpdate);

                DocumentReference inviteRef = db.collection("workspace_invites").document(invite.getId());
                Map<String, Object> invUpdate = new HashMap<>();
                invUpdate.put("status", InviteStatus.COMPLETED.name());
                invUpdate.put("updatedAt", FieldValue.serverTimestamp());
                batch.update(inviteRef, invUpdate);

                batch.commit().addOnSuccessListener(unused ->
                        syncMemberUidsAcrossSubcollections(wsRef, uid, finalMembers, callback)
                ).addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, workspacePath);
                    callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                            e, "No se pudo habilitar al operador."));
                });
            }).addOnFailureListener(e -> {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, workspacePath);
                callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                        e, "No se pudo leer el espacio de trabajo."));
            });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, workspacePath);
            callback.onError(e.getMessage());
        }
    }

    private void syncMemberUidsAcrossSubcollections(
            DocumentReference wsRef,
            String ownerUid,
            List<String> finalMembers,
            ActionCallback<Void> callback
    ) {
        wsRef.collection("products").whereArrayContains("memberUids", ownerUid).get()
                .addOnSuccessListener(prodSnap ->
                        wsRef.collection("orders").whereArrayContains("memberUids", ownerUid).get()
                                .addOnSuccessListener(orderSnap -> {
                                    List<DocumentReference> refs = new ArrayList<>();
                                    for (DocumentSnapshot d : prodSnap.getDocuments()) {
                                        refs.add(d.getReference());
                                    }
                                    for (DocumentSnapshot d : orderSnap.getDocuments()) {
                                        refs.add(d.getReference());
                                    }
                                    commitMemberSyncChunk(refs, 0, finalMembers, callback);
                                })
                                .addOnFailureListener(e -> callback.onSuccess(null))
                )
                .addOnFailureListener(e -> callback.onSuccess(null));
    }

    private void commitMemberSyncChunk(
            List<DocumentReference> refs,
            int startIndex,
            List<String> finalMembers,
            ActionCallback<Void> callback
    ) {
        if (startIndex >= refs.size()) {
            callback.onSuccess(null);
            return;
        }
        int endIndex = Math.min(startIndex + 400, refs.size());
        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            Map<String, Object> update = new HashMap<>();
            update.put("memberUids", finalMembers);
            update.put("updatedAt", FieldValue.serverTimestamp());
            batch.update(refs.get(i), update);
        }
        batch.commit()
                .addOnSuccessListener(unused -> commitMemberSyncChunk(refs, endIndex, finalMembers, callback))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "member_sync");
                    callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                            e, "No se pudo sincronizar todo el historial."));
                });
    }

    public void revokeInvite(String inviteId, ActionCallback<Void> callback) {
        String path = "workspace_invites/" + inviteId;
        try {
            requireUserId();
            db.collection("workspace_invites").document(inviteId)
                    .delete()
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path);
                        callback.onError(FirestoreErrorHandler.friendlyFirestoreErrorMessage(
                                e, "No se pudo eliminar la invitación."));
                    });
        } catch (Exception e) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path);
            callback.onError(e.getMessage());
        }
    }
}
