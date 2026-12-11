package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.InviteStatus
import com.example.data.model.UiState
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceInvite
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltOnContainer
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SilverText
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant

@Composable
fun TeamScreen(
    currentUserId: String,
    currentUserEmail: String?,
    currentUserName: String?,
    workspacesState: UiState<List<Workspace>>,
    activeWorkspace: Workspace?,
    ownerInvitesState: UiState<List<WorkspaceInvite>>,
    incomingInvitesState: UiState<List<WorkspaceInvite>>,
    isBusy: Boolean,
    onSelectWorkspace: (String) -> Unit,
    onRenameWorkspace: (String) -> Unit,
    onInviteMember: (String, () -> Unit) -> Unit,
    onAcceptIncomingInvite: (WorkspaceInvite) -> Unit,
    onApproveAcceptedInvite: (WorkspaceInvite) -> Unit,
    onRevokeInvite: (WorkspaceInvite) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var businessNameInput by remember(activeWorkspace?.id, activeWorkspace?.name) {
        mutableStateOf(activeWorkspace?.name ?: "")
    }
    var inviteEmailInput by remember { mutableStateOf("") }

    val workspaces = (workspacesState as? UiState.Success)?.data.orEmpty()
    val ownerInvites = (ownerInvitesState as? UiState.Success)?.data.orEmpty()
    val incomingInvites = (incomingInvitesState as? UiState.Success)?.data.orEmpty()
    val isOwner = activeWorkspace?.ownerId == currentUserId

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Equipo y Cuenta",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // Perfil del operador conectado
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = SlateSurface,
                border = BorderStroke(1.dp, SlateOutline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = CobaltContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Operador autenticado",
                                tint = CobaltOnContainer,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUserName?.takeIf { it.isNotBlank() } ?: "Operador del Equipo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = currentUserEmail ?: currentUserId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOutClick,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDanger),
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Cerrar sesión")
                    }
                }
            }
        }

        // Invitaciones recibidas para unirse a otro negocio
        if (incomingInvites.isNotEmpty()) {
            item {
                Text(
                    text = "Invitaciones a Equipos",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(incomingInvites, key = { it.id }) { invite ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = CobaltContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, CobaltSecondary.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Invitación a: ${invite.workspaceName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (invite.statusEnum() == InviteStatus.PENDING) {
                            Button(
                                onClick = { onAcceptIncomingInvite(invite) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Aceptar invitación", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = "Aceptada. Esperando que el propietario sincronice tu acceso.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CobaltOnContainer,
                            )
                        }
                    }
                }
            }
        }

        // Espacio de trabajo activo
        if (activeWorkspace != null) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SlateSurface,
                    border = BorderStroke(1.dp, SlateOutline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = "Negocio activo",
                                tint = EmeraldPrimary,
                            )
                            Text(
                                text = "Espacio de Trabajo Activo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Text(
                            text = "Miembros activos: ${activeWorkspace.memberUids.size} · Rol: ${if (isOwner) "Propietario" else "Operador"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText,
                        )

                        if (workspaces.size > 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Cambiar negocio:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SilverText,
                                )
                                workspaces.forEach { ws ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        RadioButton(
                                            selected = ws.id == activeWorkspace.id,
                                            onClick = { onSelectWorkspace(ws.id) },
                                        )
                                        Text(
                                            text = ws.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        if (isOwner) {
                            OutlinedTextField(
                                value = businessNameInput,
                                onValueChange = { if (it.length <= 80) businessNameInput = it },
                                label = { Text("Nombre del negocio") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("workspace_name_input"),
                            )
                            Button(
                                onClick = { onRenameWorkspace(businessNameInput) },
                                enabled = !isBusy && businessNameInput.trim().isNotBlank() &&
                                    businessNameInput.trim() != activeWorkspace.name,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CobaltSecondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Guardar nombre", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Invitar miembros (solo propietario)
            if (isOwner) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = SlateSurface,
                        border = BorderStroke(1.dp, SlateOutline),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GroupAdd,
                                    contentDescription = "Invitar miembro al equipo",
                                    tint = CobaltSecondary,
                                )
                                Text(
                                    text = "Invitar Miembro del Equipo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "Ingresa el correo de Google de tu compañero para compartir este inventario y pedidos en tiempo real.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText,
                            )
                            OutlinedTextField(
                                value = inviteEmailInput,
                                onValueChange = { if (it.length <= 120) inviteEmailInput = it },
                                label = { Text("Correo Google del operador") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("invite_email_input"),
                            )
                            Button(
                                onClick = {
                                    onInviteMember(inviteEmailInput) {
                                        inviteEmailInput = ""
                                    }
                                },
                                enabled = !isBusy && inviteEmailInput.contains("@"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("send_invite_button"),
                            ) {
                                Text("Enviar invitación", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (ownerInvites.isNotEmpty()) {
            item {
                Text(
                    text = "Invitaciones Enviadas",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(ownerInvites, key = { it.id }) { invite ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SlateSurfaceVariant,
                    border = BorderStroke(1.dp, SlateOutline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = invite.invitedEmail,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            when (invite.statusEnum()) {
                                InviteStatus.PENDING -> StatusPill("Pendiente", AmberContainer, AmberOnContainer)
                                InviteStatus.ACCEPTED -> StatusPill("Por habilitar", CobaltContainer, CobaltOnContainer)
                                InviteStatus.COMPLETED -> StatusPill("Activo", EmeraldContainer, EmeraldOnContainer)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (invite.statusEnum() == InviteStatus.ACCEPTED) {
                                Button(
                                    onClick = { onApproveAcceptedInvite(invite) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Habilitar acceso", fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(
                                onClick = { onRevokeInvite(invite) },
                                enabled = !isBusy,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Revocar", color = CrimsonDanger)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
