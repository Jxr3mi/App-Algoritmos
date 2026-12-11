package com.example.ui.viewmodel;

import androidx.lifecycle.ViewModel;
import com.example.data.model.DashboardMetrics;
import com.example.data.model.InviteStatus;
import com.example.data.model.Order;
import com.example.data.model.OrderChannel;
import com.example.data.model.OrderStatus;
import com.example.data.model.Product;
import com.example.data.model.UiState;
import com.example.data.model.Workspace;
import com.example.data.model.WorkspaceInvite;
import com.example.data.repository.OpsRepository;
import com.example.data.repository.OpsRepository.ActionCallback;
import com.example.data.repository.OpsRepository.DataListener;
import com.example.data.repository.OpsRepository.OrderLineRequest;
import com.example.domain.AppMenuOption;
import com.example.domain.DashboardCalculator;
import com.example.domain.InventoryStockFilter;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import kotlinx.coroutines.flow.MutableStateFlow;
import kotlinx.coroutines.flow.StateFlow;
import kotlinx.coroutines.flow.StateFlowKt;

public class OpsViewModel extends ViewModel {

    public interface WorkspaceSeedStore {
        boolean isSeeded(String workspaceId);
        void markSeeded(String workspaceId);
    }

    private final OpsRepository repository;
    private final String currentUserId;
    private final String currentUserEmail;
    private final String currentUserName;
    private final WorkspaceSeedStore seedStore;

    private boolean bootstrapAttempted = false;
    private final Set<String> seedInFlightWorkspaces = new HashSet<>();

    private ListenerRegistration workspacesListener;
    private ListenerRegistration productsListener;
    private ListenerRegistration ordersListener;
    private ListenerRegistration ownerInvitesListener;
    private ListenerRegistration incomingInvitesListener;
    private String subscribedWorkspaceId;

    private final MutableStateFlow<String> selectedWorkspaceId = StateFlowKt.MutableStateFlow(null);
    private final MutableStateFlow<String> actionMessage = StateFlowKt.MutableStateFlow(null);
    private final MutableStateFlow<Boolean> isBusy = StateFlowKt.MutableStateFlow(false);
    private final MutableStateFlow<AppMenuOption> currentMenuOption =
            StateFlowKt.MutableStateFlow(AppMenuOption.DASHBOARD);
    private final MutableStateFlow<InventoryStockFilter> inventoryStockFilter =
            StateFlowKt.MutableStateFlow(InventoryStockFilter.ALL);

    private final MutableStateFlow<UiState<List<Workspace>>> workspacesState =
            StateFlowKt.MutableStateFlow(new UiState.Loading<>());
    private final MutableStateFlow<Workspace> activeWorkspace = StateFlowKt.MutableStateFlow(null);
    private final MutableStateFlow<UiState<List<Product>>> productsState =
            StateFlowKt.MutableStateFlow(new UiState.Loading<>());
    private final MutableStateFlow<UiState<List<Order>>> ordersState =
            StateFlowKt.MutableStateFlow(new UiState.Loading<>());
    private final MutableStateFlow<UiState<List<WorkspaceInvite>>> ownerInvitesState =
            StateFlowKt.MutableStateFlow(new UiState.Loading<>());
    private final MutableStateFlow<UiState<List<WorkspaceInvite>>> incomingInvitesState =
            StateFlowKt.MutableStateFlow(new UiState.Loading<>());
    private final MutableStateFlow<DashboardMetrics> dashboardMetrics =
            StateFlowKt.MutableStateFlow(new DashboardMetrics());

    private List<Product> latestProducts = Collections.emptyList();
    private List<Order> latestOrders = Collections.emptyList();

    public OpsViewModel(
            OpsRepository repository,
            String currentUserId,
            String currentUserEmail,
            String currentUserName,
            WorkspaceSeedStore seedStore
    ) {
        this.repository = repository;
        this.currentUserId = currentUserId;
        this.currentUserEmail = currentUserEmail;
        this.currentUserName = currentUserName;
        this.seedStore = seedStore;
        startObservers();
    }

    private void startObservers() {
        workspacesListener = repository.observeWorkspaces(currentUserId, new DataListener<List<Workspace>>() {
            @Override
            public void onData(List<Workspace> list) {
                workspacesState.setValue(new UiState.Success<>(list));
                if (list.isEmpty() && !bootstrapAttempted) {
                    bootstrapAttempted = true;
                    repository.ensureDefaultWorkspace(currentUserName, new ActionCallback<String>() {
                        @Override
                        public void onSuccess(String workspaceId) {
                            seedStore.markSeeded(workspaceId);
                        }

                        @Override
                        public void onError(String message) {
                            actionMessage.setValue(message);
                        }
                    });
                }
                updateActiveWorkspace(list);
            }

            @Override
            public void onError(String message) {
                workspacesState.setValue(new UiState.Error<>(message));
            }
        });

        ownerInvitesListener = repository.observeInvitesForOwner(currentUserId, new DataListener<List<WorkspaceInvite>>() {
            @Override
            public void onData(List<WorkspaceInvite> data) {
                ownerInvitesState.setValue(new UiState.Success<>(data));
            }

            @Override
            public void onError(String message) {
                ownerInvitesState.setValue(new UiState.Error<>(message));
            }
        });

        incomingInvitesListener = repository.observeIncomingInvites(
                currentUserId,
                currentUserEmail,
                new DataListener<List<WorkspaceInvite>>() {
                    @Override
                    public void onData(List<WorkspaceInvite> data) {
                        incomingInvitesState.setValue(new UiState.Success<>(data));
                    }

                    @Override
                    public void onError(String message) {
                        incomingInvitesState.setValue(new UiState.Error<>(message));
                    }
                }
        );
    }

    private void updateActiveWorkspace(List<Workspace> workspaces) {
        if (workspaces == null || workspaces.isEmpty()) {
            activeWorkspace.setValue(null);
            detachWorkspaceSubListeners();
            productsState.setValue(new UiState.Success<>(Collections.emptyList()));
            ordersState.setValue(new UiState.Success<>(Collections.emptyList()));
            latestProducts = Collections.emptyList();
            latestOrders = Collections.emptyList();
            recalculateDashboard();
            return;
        }

        String wantedId = selectedWorkspaceId.getValue();
        Workspace chosen = null;
        if (wantedId != null) {
            for (Workspace ws : workspaces) {
                if (wantedId.equals(ws.getId())) {
                    chosen = ws;
                    break;
                }
            }
        }
        if (chosen == null) {
            chosen = workspaces.get(0);
            selectedWorkspaceId.setValue(chosen.getId());
        }
        activeWorkspace.setValue(chosen);
        attachWorkspaceSubListeners(chosen);
    }

    private void attachWorkspaceSubListeners(Workspace workspace) {
        String wsId = workspace.getId();
        if (wsId.equals(subscribedWorkspaceId)) {
            return;
        }
        detachWorkspaceSubListeners();
        subscribedWorkspaceId = wsId;
        productsState.setValue(new UiState.Loading<>());
        ordersState.setValue(new UiState.Loading<>());

        productsListener = repository.observeProducts(wsId, currentUserId, new DataListener<List<Product>>() {
            @Override
            public void onData(List<Product> list) {
                latestProducts = list;
                productsState.setValue(new UiState.Success<>(list));
                recalculateDashboard();

                if (list.isEmpty() && !seedStore.isSeeded(wsId) && seedInFlightWorkspaces.add(wsId)) {
                    repository.seedGroceryCatalogIfEmpty(wsId, workspace.getMemberUids(), new ActionCallback<Integer>() {
                        @Override
                        public void onSuccess(Integer count) {
                            seedInFlightWorkspaces.remove(wsId);
                            seedStore.markSeeded(wsId);
                            if (count != null && count > 0) {
                                actionMessage.setValue("Inventario inicial de abarrotes cargado (" + count + " productos).");
                            }
                        }

                        @Override
                        public void onError(String message) {
                            seedInFlightWorkspaces.remove(wsId);
                            actionMessage.setValue(message);
                        }
                    });
                } else if (!list.isEmpty() && !seedStore.isSeeded(wsId)) {
                    seedStore.markSeeded(wsId);
                }
            }

            @Override
            public void onError(String message) {
                productsState.setValue(new UiState.Error<>(message));
            }
        });

        ordersListener = repository.observeOrders(wsId, currentUserId, new DataListener<List<Order>>() {
            @Override
            public void onData(List<Order> list) {
                latestOrders = list;
                ordersState.setValue(new UiState.Success<>(list));
                recalculateDashboard();
            }

            @Override
            public void onError(String message) {
                ordersState.setValue(new UiState.Error<>(message));
            }
        });
    }

    private void detachWorkspaceSubListeners() {
        if (productsListener != null) {
            productsListener.remove();
            productsListener = null;
        }
        if (ordersListener != null) {
            ordersListener.remove();
            ordersListener = null;
        }
        subscribedWorkspaceId = null;
    }

    private void recalculateDashboard() {
        dashboardMetrics.setValue(DashboardCalculator.compute(latestProducts, latestOrders));
    }

    // --- Getters de estado ---

    public String getCurrentUserId() {
        return currentUserId;
    }

    public String getCurrentUserEmail() {
        return currentUserEmail;
    }

    public String getCurrentUserName() {
        return currentUserName;
    }

    public StateFlow<String> getActionMessage() {
        return actionMessage;
    }

    public StateFlow<Boolean> getIsBusy() {
        return isBusy;
    }

    public StateFlow<UiState<List<Workspace>>> getWorkspacesState() {
        return workspacesState;
    }

    public StateFlow<Workspace> getActiveWorkspace() {
        return activeWorkspace;
    }

    public StateFlow<UiState<List<Product>>> getProductsState() {
        return productsState;
    }

    public StateFlow<UiState<List<Order>>> getOrdersState() {
        return ordersState;
    }

    public StateFlow<UiState<List<WorkspaceInvite>>> getOwnerInvitesState() {
        return ownerInvitesState;
    }

    public StateFlow<UiState<List<WorkspaceInvite>>> getIncomingInvitesState() {
        return incomingInvitesState;
    }

    public StateFlow<DashboardMetrics> getDashboardMetrics() {
        return dashboardMetrics;
    }

    public StateFlow<AppMenuOption> getCurrentMenuOption() {
        return currentMenuOption;
    }

    public StateFlow<InventoryStockFilter> getInventoryStockFilter() {
        return inventoryStockFilter;
    }

    public void selectMenuOption(AppMenuOption option) {
        if (option == null) {
            return;
        }
        if (option == AppMenuOption.INVENTORY) {
            inventoryStockFilter.setValue(InventoryStockFilter.ALL);
        }
        currentMenuOption.setValue(option);
    }

    public void openInventoryLowStockAlerts() {
        inventoryStockFilter.setValue(InventoryStockFilter.LOW_STOCK);
        currentMenuOption.setValue(AppMenuOption.INVENTORY);
    }

    public void navigateBackToDashboard() {
        currentMenuOption.setValue(AppMenuOption.DASHBOARD);
    }

    public void selectWorkspace(String workspaceId) {
        selectedWorkspaceId.setValue(workspaceId);
        UiState<List<Workspace>> current = workspacesState.getValue();
        if (current instanceof UiState.Success) {
            updateActiveWorkspace(((UiState.Success<List<Workspace>>) current).getData());
        }
    }

    public void clearActionMessage() {
        actionMessage.setValue(null);
    }

    // --- Acciones de Inventario ---

    public void saveProduct(
            String editingProductId,
            String name,
            String description,
            String category,
            double unitCost,
            double salePrice,
            long stockQuantity,
            long lowStockThreshold,
            Runnable onSuccess
    ) {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            actionMessage.setValue("Aún se está inicializando el espacio de trabajo.");
            return;
        }
        isBusy.setValue(true);
        ActionCallback<Void> callback = new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue(editingProductId == null
                        ? "Producto registrado en el inventario."
                        : "Producto actualizado correctamente.");
                onSuccess.run();
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        };

        if (editingProductId == null) {
            repository.createProduct(
                    workspace.getId(),
                    workspace.getMemberUids(),
                    name,
                    description,
                    category,
                    unitCost,
                    salePrice,
                    stockQuantity,
                    lowStockThreshold,
                    callback
            );
        } else {
            repository.updateProduct(
                    workspace.getId(),
                    editingProductId,
                    name,
                    description,
                    category,
                    unitCost,
                    salePrice,
                    stockQuantity,
                    lowStockThreshold,
                    callback
            );
        }
    }

    public void deleteProduct(Product product) {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            return;
        }
        isBusy.setValue(true);
        repository.deleteProduct(workspace.getId(), product.getId(), new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue("Producto '" + product.getName() + "' eliminado.");
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    public void loadStarterGroceryCatalog() {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            return;
        }
        isBusy.setValue(true);
        repository.seedGroceryCatalogIfEmpty(
                workspace.getId(),
                workspace.getMemberUids(),
                new ActionCallback<Integer>() {
                    @Override
                    public void onSuccess(Integer count) {
                        isBusy.setValue(false);
                        seedStore.markSeeded(workspace.getId());
                        if (count != null && count > 0) {
                            actionMessage.setValue("Se cargaron " + count + " productos de abarrotes al inventario.");
                        } else {
                            actionMessage.setValue("El inventario ya contiene productos.");
                        }
                    }

                    @Override
                    public void onError(String message) {
                        isBusy.setValue(false);
                        actionMessage.setValue(message);
                    }
                }
        );
    }

    // --- Acciones de Pedidos ---

    public void createOrder(
            String customerName,
            String customerContact,
            OrderChannel channel,
            String notes,
            List<OrderLineRequest> lines,
            Runnable onSuccess
    ) {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            actionMessage.setValue("Aún se está inicializando el espacio de trabajo.");
            return;
        }
        isBusy.setValue(true);
        repository.createOrderWithStockDeduction(
                workspace.getId(),
                workspace.getMemberUids(),
                customerName,
                customerContact,
                channel,
                notes,
                lines,
                new ActionCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        isBusy.setValue(false);
                        actionMessage.setValue("Pedido registrado y stock actualizado automáticamente.");
                        onSuccess.run();
                    }

                    @Override
                    public void onError(String message) {
                        isBusy.setValue(false);
                        actionMessage.setValue(message);
                    }
                }
        );
    }

    public void updateOrderStatus(Order order, OrderStatus newStatus) {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            return;
        }
        isBusy.setValue(true);
        repository.updateOrderStatus(workspace.getId(), order, newStatus, new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                if (newStatus == OrderStatus.CANCELLED) {
                    actionMessage.setValue("Pedido cancelado y stock restaurado al inventario.");
                } else {
                    actionMessage.setValue("Estado actualizado a " + newStatus.getLabel() + ".");
                }
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    // --- Acciones de Equipo ---

    public void renameWorkspace(String newName) {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            return;
        }
        isBusy.setValue(true);
        repository.updateWorkspaceName(workspace.getId(), newName, new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue("Nombre del negocio actualizado.");
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    public void inviteMember(String email, Runnable onSuccess) {
        Workspace workspace = activeWorkspace.getValue();
        if (workspace == null) {
            return;
        }
        isBusy.setValue(true);
        repository.inviteMemberByEmail(workspace.getId(), workspace.getName(), email, new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue("Invitación enviada a " + email + ".");
                onSuccess.run();
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    public void acceptIncomingInvite(WorkspaceInvite invite) {
        isBusy.setValue(true);
        repository.acceptInvite(invite.getId(), new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue("Invitación aceptada. El administrador finalizará tu acceso al equipo.");
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    public void approveAcceptedInvite(WorkspaceInvite invite) {
        if (invite.statusEnum() != InviteStatus.ACCEPTED) {
            return;
        }
        isBusy.setValue(true);
        repository.completeInviteAndSyncMember(invite, new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue("Operador incorporado y sincronizado con el inventario y pedidos.");
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    public void revokeInvite(WorkspaceInvite invite) {
        isBusy.setValue(true);
        repository.revokeInvite(invite.getId(), new ActionCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                isBusy.setValue(false);
                actionMessage.setValue("Invitación eliminada.");
            }

            @Override
            public void onError(String message) {
                isBusy.setValue(false);
                actionMessage.setValue(message);
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (workspacesListener != null) {
            workspacesListener.remove();
            workspacesListener = null;
        }
        if (ownerInvitesListener != null) {
            ownerInvitesListener.remove();
            ownerInvitesListener = null;
        }
        if (incomingInvitesListener != null) {
            incomingInvitesListener.remove();
            incomingInvitesListener = null;
        }
        detachWorkspaceSubListeners();
    }
}
