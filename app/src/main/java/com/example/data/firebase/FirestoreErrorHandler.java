package com.example.data.firebase;

import android.util.Log;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.concurrent.CancellationException;
import org.json.JSONArray;
import org.json.JSONObject;

public final class FirestoreErrorHandler {

    private static final String TAG = "FirestoreError";

    public enum OperationType {
        CREATE("create"),
        UPDATE("update"),
        DELETE("delete"),
        LIST("list"),
        GET("get"),
        WRITE("write");

        private final String value;

        OperationType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    private FirestoreErrorHandler() {
    }

    public static String handleFirestoreError(Throwable exception, OperationType operationType, String path) {
        Throwable rootError = findRootError(exception);
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        JSONArray providerArray = new JSONArray();
        if (currentUser != null) {
            for (UserInfo provider : currentUser.getProviderData()) {
                try {
                    JSONObject pObj = new JSONObject();
                    pObj.put("providerId", provider.getProviderId());
                    pObj.put("email", provider.getEmail());
                    providerArray.put(pObj);
                } catch (Exception ignored) {
                }
            }
        }

        JSONObject authInfoJson = new JSONObject();
        try {
            authInfoJson.put("userId", currentUser != null ? currentUser.getUid() : JSONObject.NULL);
            authInfoJson.put("email", currentUser != null ? currentUser.getEmail() : JSONObject.NULL);
            authInfoJson.put("emailVerified", currentUser != null ? currentUser.isEmailVerified() : JSONObject.NULL);
            authInfoJson.put("tenantId", currentUser != null && currentUser.getTenantId() != null ? currentUser.getTenantId() : JSONObject.NULL);
            authInfoJson.put("providerInfo", providerArray);
        } catch (Exception ignored) {
        }

        JSONObject errorInfoJson = new JSONObject();
        try {
            String message = rootError != null && rootError.getMessage() != null
                    ? rootError.getMessage()
                    : String.valueOf(rootError);
            errorInfoJson.put("error", message);
            errorInfoJson.put("operationType", operationType.getValue());
            errorInfoJson.put("path", path != null ? path : JSONObject.NULL);
            errorInfoJson.put("authInfo", authInfoJson);
        } catch (Exception ignored) {
        }

        String jsonString = errorInfoJson.toString();
        Log.e(TAG, "Firestore Error: " + jsonString);
        return jsonString;
    }

    public static String friendlyFirestoreErrorMessage(Throwable error, String fallback) {
        if (error == null) {
            return fallback;
        }
        Throwable root = findRootError(error);
        if (root instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException fsError = (FirebaseFirestoreException) root;
            switch (fsError.getCode()) {
                case PERMISSION_DENIED:
                    return "Sin permisos suficientes para esta operación.";
                case UNAVAILABLE:
                    return "Sin conexión con la nube. Verifica tu internet e intenta nuevamente.";
                case RESOURCE_EXHAUSTED:
                    return "Se alcanzó el límite diario de consultas de Firestore.";
                case ABORTED:
                    return "Conflicto al actualizar datos simultáneamente. Intenta nuevamente.";
                default:
                    return fsError.getLocalizedMessage() != null ? fsError.getLocalizedMessage() : fallback;
            }
        }
        return root != null && root.getLocalizedMessage() != null ? root.getLocalizedMessage() : fallback;
    }

    private static Throwable findRootError(Throwable exception) {
        Throwable cursor = exception;
        Throwable firstNonCancel = null;
        while (cursor != null) {
            if (cursor instanceof FirebaseFirestoreException) {
                return cursor;
            }
            if (firstNonCancel == null && !(cursor instanceof CancellationException)) {
                firstNonCancel = cursor;
            }
            cursor = cursor.getCause();
        }
        return firstNonCancel != null ? firstNonCancel : exception;
    }
}
