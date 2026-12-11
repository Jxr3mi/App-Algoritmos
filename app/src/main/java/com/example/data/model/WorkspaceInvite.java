package com.example.data.model;

import androidx.annotation.Keep;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class WorkspaceInvite {
    @DocumentId
    private String id = "";
    private String workspaceId = "";
    private String workspaceName = "";
    private String ownerId = "";
    private String invitedEmail = "";
    private String acceptedUid = "";
    private String status = InviteStatus.PENDING.name();
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public WorkspaceInvite() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id != null ? id : "";
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId != null ? workspaceId : "";
    }

    public String getWorkspaceName() {
        return workspaceName;
    }

    public void setWorkspaceName(String workspaceName) {
        this.workspaceName = workspaceName != null ? workspaceName : "";
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId != null ? ownerId : "";
    }

    public String getInvitedEmail() {
        return invitedEmail;
    }

    public void setInvitedEmail(String invitedEmail) {
        this.invitedEmail = invitedEmail != null ? invitedEmail : "";
    }

    public String getAcceptedUid() {
        return acceptedUid;
    }

    public void setAcceptedUid(String acceptedUid) {
        this.acceptedUid = acceptedUid != null ? acceptedUid : "";
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status != null ? status : InviteStatus.PENDING.name();
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Exclude
    public InviteStatus statusEnum() {
        return InviteStatus.fromRaw(status);
    }
}
