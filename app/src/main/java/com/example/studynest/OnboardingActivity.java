package com.example.studynest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.example.studynest.adapter.OnboardingAdapter;
import com.google.android.material.button.MaterialButton;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private LinearLayout indicators;
    private MaterialButton buttonNext;
    private TextView buttonSkip;

    private final int PAGE_COUNT = 4;
    private final TextView[] dots = new TextView[PAGE_COUNT];

    private static final String PREF_NAME = "StudyNestPreferences";
    private static final String KEY_ONBOARDING_COMPLETED = "onboarding_completed";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        viewPager = findViewById(R.id.onboardingViewPager);
        indicators = findViewById(R.id.onboardingIndicators);
        buttonNext = findViewById(R.id.buttonNext);
        buttonSkip = findViewById(R.id.buttonSkip);

        OnboardingAdapter adapter = new OnboardingAdapter();
        viewPager.setAdapter(adapter);

        setupIndicators();
        setCurrentIndicator(0);

        viewPager.registerOnPageChangeCallback(
                new ViewPager2.OnPageChangeCallback() {
                    @Override
                    public void onPageSelected(int position) {
                        setCurrentIndicator(position);
                        updateButtons(position);
                    }
                });

        buttonNext.setOnClickListener(v -> {
            int currentPosition = viewPager.getCurrentItem();

            if (currentPosition < PAGE_COUNT - 1) {
                viewPager.setCurrentItem(currentPosition + 1, true);
            } else {
                finishOnboarding();
            }
        });

        buttonSkip.setOnClickListener(v -> finishOnboarding());

        updateButtons(0);
    }

    private void setupIndicators() {
        indicators.removeAllViews();

        for (int i = 0; i < PAGE_COUNT; i++) {
            TextView dot = new TextView(this);
            dot.setText("●");
            dot.setTextSize(12);
            dot.setTextColor(getColor(R.color.figma_accent_purple_light));

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);

            params.setMargins(8, 0, 8, 0);

            indicators.addView(dot, params);
            dots[i] = dot;
        }
    }

    private void setCurrentIndicator(int position) {
        for (int i = 0; i < PAGE_COUNT; i++) {
            if (i == position) {
                dots[i].setTextColor(
                        getColor(R.color.figma_accent_purple));
            } else {
                dots[i].setTextColor(
                        getColor(R.color.figma_accent_purple_light));
            }
        }
    }

    private void updateButtons(int position) {
        if (position == PAGE_COUNT - 1) {
            buttonNext.setText("Khám phá StudyNest");
            buttonSkip.setVisibility(View.GONE);
        } else if (position == 0) {
            buttonNext.setText("Bắt đầu");
            buttonSkip.setVisibility(View.VISIBLE);
        } else {
            buttonNext.setText("Tiếp tục");
            buttonSkip.setVisibility(View.VISIBLE);
        }
    }

    private void finishOnboarding() {
        SharedPreferences preferences =
                getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        preferences.edit()
                .putBoolean(KEY_ONBOARDING_COMPLETED, true)
                .apply();

        Intent intent = new Intent(
                OnboardingActivity.this,
                LoginActivity.class);

        startActivity(intent);
        finish();
    }
}
