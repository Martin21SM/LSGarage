package com.example.lsgarage;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.example.lsgarage.util.Validator;

/** Login y registro del dueño con Firebase Authentication (correo y contraseña). */
public class LoginActivity extends AppCompatActivity {

    private static final String PREFS = "lsgarage_prefs";

    private EditText editName, editEmail, editPassword, editConfirm;
    private CheckBox chkShowPassword, chkRemember;
    private TextView txtTitle, txtError;
    private ProgressBar progress;
    private Button btnAction, btnToggle;

    private boolean registerMode = false;
    private FirebaseAuth auth;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        editName = findViewById(R.id.editName);
        editEmail = findViewById(R.id.editEmail);
        editPassword = findViewById(R.id.editPassword);
        editConfirm = findViewById(R.id.editConfirm);
        chkShowPassword = findViewById(R.id.chkShowPassword);
        chkRemember = findViewById(R.id.chkRemember);
        txtTitle = findViewById(R.id.txtTitle);
        txtError = findViewById(R.id.txtError);
        progress = findViewById(R.id.progressLogin);
        btnAction = findViewById(R.id.btnAction);
        btnToggle = findViewById(R.id.btnToggle);

        auth = FirebaseAuth.getInstance();
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        // Recordar correo (SharedPreferences)
        if (prefs.getBoolean("remember", false)) {
            editEmail.setText(prefs.getString("email", ""));
            chkRemember.setChecked(true);
        }

        chkShowPassword.setOnCheckedChangeListener((b, checked) -> togglePasswordVisibility(checked));
        btnToggle.setOnClickListener(v -> setRegisterMode(!registerMode));
        btnAction.setOnClickListener(v -> attempt());

        setRegisterMode(false);
    }

    private void setRegisterMode(boolean on) {
        registerMode = on;
        int vis = on ? View.VISIBLE : View.GONE;
        editName.setVisibility(vis);
        editConfirm.setVisibility(vis);
        txtTitle.setText(on ? R.string.title_register : R.string.title_login);
        btnAction.setText(on ? R.string.btn_register : R.string.btn_login);
        btnToggle.setText(on ? R.string.btn_have_account : R.string.btn_register);
        txtError.setVisibility(View.GONE);
    }

    private void togglePasswordVisibility(boolean show) {
        int variation = show ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_TEXT_VARIATION_PASSWORD;
        editPassword.setInputType(InputType.TYPE_CLASS_TEXT | variation);
        editConfirm.setInputType(InputType.TYPE_CLASS_TEXT | variation);
        editPassword.setSelection(editPassword.getText().length());
    }

    /** Validación de formularios antes de llamar a Firebase. */
    private void attempt() {
        String name = editName.getText().toString().trim();
        String email = editEmail.getText().toString().trim();
        String pass = editPassword.getText().toString();
        String confirm = editConfirm.getText().toString();

        editName.setError(null);
        editEmail.setError(null);
        editPassword.setError(null);
        editConfirm.setError(null);

        if (!Validator.isValidEmail(email)) {
            editEmail.setError(getString(R.string.err_email));
            return;
        }
        if (!Validator.isValidPassword(pass)) {
            editPassword.setError(getString(R.string.err_password));
            return;
        }
        if (registerMode) {
            if (Validator.isEmpty(name)) {
                editName.setError(getString(R.string.err_name));
                return;
            }
            if (!pass.equals(confirm)) {
                editConfirm.setError(getString(R.string.err_password_mismatch));
                return;
            }
            register(name, email, pass);
        } else {
            login(email, pass);
        }
    }

    private void login(String email, String pass) {
        setLoading(true);
        auth.signInWithEmailAndPassword(email, pass).addOnCompleteListener(this, task -> {
            setLoading(false);
            if (task.isSuccessful()) {
                saveRemember(email);
                goToMain();
            } else {
                showError(task.getException());
            }
        });
    }

    private void register(String name, String email, String pass) {
        setLoading(true);
        auth.createUserWithEmailAndPassword(email, pass).addOnCompleteListener(this, task -> {
            setLoading(false);
            if (task.isSuccessful()) {
                FirebaseUser user = auth.getCurrentUser();
                if (user != null) {
                    user.updateProfile(new UserProfileChangeRequest.Builder()
                            .setDisplayName(name).build());
                }
                saveRemember(email);
                Toast.makeText(this, getString(R.string.msg_welcome, name), Toast.LENGTH_SHORT).show();
                goToMain();
            } else {
                showError(task.getException());
            }
        });
    }

    private void saveRemember(String email) {
        boolean remember = chkRemember.isChecked();
        prefs.edit()
                .putBoolean("remember", remember)
                .putString("email", remember ? email : "")
                .apply();
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class));   // explícito
        finish();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnAction.setEnabled(!loading);
        btnToggle.setEnabled(!loading);
    }

    /** Manejo de errores: sin conexión, credenciales o cuenta ya existente. */
    private void showError(Exception e) {
        String detail = e == null ? "desconocido" : e.getMessage();
        String msg = (e instanceof FirebaseNetworkException)
                ? getString(R.string.err_network)
                : getString(R.string.err_auth, detail);
        txtError.setText(msg);
        txtError.setVisibility(View.VISIBLE);
    }
}
