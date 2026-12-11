package com.example.data.firebase;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import com.example.R;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import java.util.concurrent.Executor;

public final class GoogleAuthManager {

    private static final String TAG = "Auth";

    public interface AuthCallback {
        void onSuccess();
        void onError(String message);
        void onCancelled();
    }

    private GoogleAuthManager() {
    }

    public static void attemptAutoSignIn(Context context, Runnable onSuccess, Runnable onUnauthenticated) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            onSuccess.run();
            return;
        }
        String clientId;
        try {
            clientId = context.getString(R.string.default_web_client_id);
        } catch (Exception e) {
            onUnauthenticated.run();
            return;
        }

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        CredentialManager credentialManager = CredentialManager.create(context);
        Executor executor = ContextCompat.getMainExecutor(context);

        credentialManager.getCredentialAsync(
                context,
                request,
                null,
                executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            try {
                                String idToken = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
                                AuthCredential firebaseCred = GoogleAuthProvider.getCredential(idToken, null);
                                auth.signInWithCredential(firebaseCred)
                                        .addOnSuccessListener(authResult -> onSuccess.run())
                                        .addOnFailureListener(e -> onUnauthenticated.run());
                            } catch (Exception e) {
                                onUnauthenticated.run();
                            }
                        } else {
                            onUnauthenticated.run();
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        onUnauthenticated.run();
                    }
                }
        );
    }

    public static void signInWithGoogle(Context context, AuthCallback callback) {
        String clientId;
        try {
            clientId = context.getString(R.string.default_web_client_id);
        } catch (Exception e) {
            callback.onError("Falta la configuración de Google Sign-In (default_web_client_id).");
            return;
        }

        GetSignInWithGoogleOption signInOption = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build();

        Context activityContext = (context instanceof Activity) ? context : context;
        CredentialManager credentialManager = CredentialManager.create(context);
        Executor executor = ContextCompat.getMainExecutor(context);

        credentialManager.getCredentialAsync(
                activityContext,
                request,
                null,
                executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            try {
                                String idToken = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
                                AuthCredential firebaseCred = GoogleAuthProvider.getCredential(idToken, null);
                                FirebaseAuth.getInstance().signInWithCredential(firebaseCred)
                                        .addOnSuccessListener(authResult -> callback.onSuccess())
                                        .addOnFailureListener(e -> {
                                            Log.e(TAG, "Firebase credential sign-in failed", e);
                                            callback.onError(e.getLocalizedMessage() != null
                                                    ? e.getLocalizedMessage()
                                                    : "No se pudo autenticar con Firebase.");
                                        });
                            } catch (Exception e) {
                                Log.e(TAG, "Failed to parse Google ID token", e);
                                callback.onError("No se pudo leer la credencial de Google.");
                            }
                        } else {
                            callback.onError("Tipo de credencial inesperado.");
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            Log.w(TAG, "Google Sign-In cancelled or dismissed: " + e.getMessage(), e);
                            callback.onCancelled();
                        } else {
                            Log.e(TAG, "Google Sign-In failed", e);
                            callback.onError(e.getLocalizedMessage() != null
                                    ? e.getLocalizedMessage()
                                    : "No se pudo iniciar sesión con Google.");
                        }
                    }
                }
        );
    }

    public static void signOut(Context context, Runnable onComplete) {
        CredentialManager credentialManager = CredentialManager.create(context);
        Executor executor = ContextCompat.getMainExecutor(context);
        credentialManager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                null,
                executor,
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) {
                        FirebaseAuth.getInstance().signOut();
                        onComplete.run();
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(TAG, "Failed to clear credential state: " + e.getMessage());
                        FirebaseAuth.getInstance().signOut();
                        onComplete.run();
                    }
                }
        );
    }
}
