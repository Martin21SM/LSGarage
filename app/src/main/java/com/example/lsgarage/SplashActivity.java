package com.example.lsgarage;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

/** Pantalla de carga (no cuenta como Activity funcional). Decide a dónde ir según la sesión. */
public class SplashActivity extends AppCompatActivity {

    private static final long DELAY_MS = 1800L;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        View logo = findViewById(R.id.splashLogo);
        ObjectAnimator slideUp = ObjectAnimator.ofFloat(logo, View.TRANSLATION_Y, 120f, 0f);
        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f);
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.6f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.6f, 1f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(slideUp, fadeIn, scaleX, scaleY);
        set.setDuration(900);
        set.setInterpolator(new OvershootInterpolator(1.2f));
        set.start();

        handler.postDelayed(this::goNext, DELAY_MS);
    }

    private void goNext() {
        boolean logged = FirebaseAuth.getInstance().getCurrentUser() != null;
        Intent i = new Intent(this, logged ? MainActivity.class : LoginActivity.class); // explícito
        startActivity(i);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
