package com.example.studynest;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.util.Locale;

/**
 * Màn hình Đồng hồ tập trung (Pomodoro):
 * - Hỗ trợ 2 chế độ: Pomodoro và Nghỉ ngắn (đã bỏ Nghỉ dài).
 * - Đếm ngược, Bắt đầu / Tạm dừng / Tiếp tục / Đặt lại.
 * - Tùy chỉnh Tự động chuyển chế độ, Ẩn số phiên Pomodoro, thời lượng, âm thanh & âm lượng.
 */
public class FocusTimerActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "studynest_focus_prefs";
    private static final String KEY_POMODORO_MINUTES = "pomodoro_minutes";
    private static final String KEY_SHORT_BREAK_MINUTES = "short_break_minutes";
    private static final String KEY_AUTO_TRANSITION = "auto_transition";
    private static final String KEY_HIDE_COUNT = "hide_count";
    private static final String KEY_SOUND_INDEX = "sound_index";
    private static final String KEY_VOLUME = "volume_percent";
    private static final String KEY_COMPLETED_COUNT = "completed_count";

    private static final int MODE_POMODORO = 0;
    private static final int MODE_SHORT_BREAK = 1;

    private static final String[] SOUND_OPTIONS = {
            "Twinkle",
            "Bell",
            "Digital",
            "Im lặng"
    };

    private TextView tvModeBadge;
    private TextView tvPomodoroCount;
    private TextView tvTimer;
    private MaterialButton btnStartPause;
    private ImageButton btnResetTimer;

    private LinearLayout tabPomodoro;
    private LinearLayout tabShortBreak;
    private TextView tvTabPomodoro;
    private TextView tvTabShortBreak;
    private View indicatorPomodoro;
    private View indicatorShortBreak;
    private ImageButton btnToggleSettings;
    private LinearLayout layoutTimerSettings;

    private CheckBox cbAutoTransition;
    private CheckBox cbHideCount;
    private EditText etPomodoroMinutes;
    private EditText etShortBreakMinutes;
    private Spinner spinnerTimerSound;
    private ImageButton btnPreviewSound;
    private SeekBar seekBarVolume;
    private MaterialButton btnSaveSettings;

    private SharedPreferences prefs;
    private CountDownTimer countDownTimer;
    private final Handler soundHandler = new Handler(Looper.getMainLooper());
    private AudioTrack activeAudioTrack;

    private int currentMode = MODE_POMODORO;
    private int pomodoroMinutes = 25;
    private int shortBreakMinutes = 5;
    private boolean autoTransition = false;
    private boolean hideCount = false;
    private int soundIndex = 0;
    private int volumePercent = 80;
    private int completedCount = 0;

    private long remainingMillis;
    private long targetEndElapsedMillis;
    private boolean isRunning = false;
    private boolean isSettingsVisible = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.taptrung);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        loadSavedSettings();
        bindViews();
        setupSoundSpinner();
        applyLoadedSettingsToUi();
        switchMode(MODE_POMODORO, false);
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isRunning && targetEndElapsedMillis > 0L) {
            long left = targetEndElapsedMillis - SystemClock.elapsedRealtime();
            if (left <= 0L) {
                cancelTimer();
                remainingMillis = 0L;
                isRunning = false;
                updateTimerText(0L);
                onSessionCompleted();
            } else {
                remainingMillis = left;
                startTimer();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelTimer();
        soundHandler.removeCallbacksAndMessages(null);
        releaseAudioTrack();
    }

    private void loadSavedSettings() {
        pomodoroMinutes = Math.max(1, prefs.getInt(KEY_POMODORO_MINUTES, 25));
        shortBreakMinutes = Math.max(1, prefs.getInt(KEY_SHORT_BREAK_MINUTES, 5));
        autoTransition = prefs.getBoolean(KEY_AUTO_TRANSITION, false);
        hideCount = prefs.getBoolean(KEY_HIDE_COUNT, false);
        soundIndex = prefs.getInt(KEY_SOUND_INDEX, 0);
        if (soundIndex < 0 || soundIndex >= SOUND_OPTIONS.length) {
            soundIndex = 0;
        }
        volumePercent = Math.max(0, Math.min(100, prefs.getInt(KEY_VOLUME, 80)));
        completedCount = Math.max(0, prefs.getInt(KEY_COMPLETED_COUNT, 0));
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btn_back_focus);
        btnBack.setOnClickListener(v -> finish());

        tvModeBadge = findViewById(R.id.tv_mode_badge);
        tvPomodoroCount = findViewById(R.id.tv_pomodoro_count);
        tvTimer = findViewById(R.id.tv_timer);
        btnStartPause = findViewById(R.id.btn_start_pause);
        btnResetTimer = findViewById(R.id.btn_reset_timer);

        tabPomodoro = findViewById(R.id.tab_pomodoro);
        tabShortBreak = findViewById(R.id.tab_short_break);
        tvTabPomodoro = findViewById(R.id.tv_tab_pomodoro);
        tvTabShortBreak = findViewById(R.id.tv_tab_short_break);
        indicatorPomodoro = findViewById(R.id.indicator_pomodoro);
        indicatorShortBreak = findViewById(R.id.indicator_short_break);
        btnToggleSettings = findViewById(R.id.btn_toggle_settings);
        layoutTimerSettings = findViewById(R.id.layout_timer_settings);

        cbAutoTransition = findViewById(R.id.cb_auto_transition);
        cbHideCount = findViewById(R.id.cb_hide_count);
        etPomodoroMinutes = findViewById(R.id.et_pomodoro_minutes);
        etShortBreakMinutes = findViewById(R.id.et_short_break_minutes);
        spinnerTimerSound = findViewById(R.id.spinner_timer_sound);
        btnPreviewSound = findViewById(R.id.btn_preview_sound);
        seekBarVolume = findViewById(R.id.seekbar_volume);
        btnSaveSettings = findViewById(R.id.btn_save_settings);
    }

    private void setupSoundSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                SOUND_OPTIONS
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTimerSound.setAdapter(adapter);
    }

    private void applyLoadedSettingsToUi() {
        cbAutoTransition.setChecked(autoTransition);
        cbHideCount.setChecked(hideCount);
        etPomodoroMinutes.setText(String.valueOf(pomodoroMinutes));
        etShortBreakMinutes.setText(String.valueOf(shortBreakMinutes));
        spinnerTimerSound.setSelection(soundIndex);
        seekBarVolume.setProgress(volumePercent);
        updatePomodoroCountUi();
    }

    private void setupListeners() {
        btnStartPause.setOnClickListener(v -> {
            if (isRunning) {
                pauseTimer();
            } else {
                startTimer();
            }
        });

        btnResetTimer.setOnClickListener(v -> resetCurrentTimer());

        tabPomodoro.setOnClickListener(v -> switchMode(MODE_POMODORO, false));
        tabShortBreak.setOnClickListener(v -> switchMode(MODE_SHORT_BREAK, false));

        btnToggleSettings.setOnClickListener(v -> {
            isSettingsVisible = !isSettingsVisible;
            layoutTimerSettings.setVisibility(isSettingsVisible ? View.VISIBLE : View.GONE);
        });

        cbHideCount.setOnCheckedChangeListener((buttonView, isChecked) -> {
            hideCount = isChecked;
            updatePomodoroCountUi();
        });

        cbAutoTransition.setOnCheckedChangeListener((buttonView, isChecked) ->
                autoTransition = isChecked);

        spinnerTimerSound.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                soundIndex = position;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        seekBarVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                volumePercent = progress;
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        btnPreviewSound.setOnClickListener(v -> {
            soundIndex = Math.max(0, spinnerTimerSound.getSelectedItemPosition());
            volumePercent = seekBarVolume.getProgress();
            playNotificationSound(soundIndex, volumePercent);
        });

        btnSaveSettings.setOnClickListener(v -> saveSettingsFromUi());
    }

    private void startTimer() {
        if (remainingMillis <= 0L) {
            remainingMillis = getModeDurationMillis(currentMode);
        }
        cancelTimer();
        isRunning = true;
        targetEndElapsedMillis = SystemClock.elapsedRealtime() + remainingMillis;
        btnStartPause.setText("Tạm dừng");

        countDownTimer = new CountDownTimer(remainingMillis, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingMillis = millisUntilFinished;
                updateTimerText(remainingMillis);
            }

            @Override
            public void onFinish() {
                remainingMillis = 0L;
                targetEndElapsedMillis = 0L;
                isRunning = false;
                updateTimerText(0L);
                onSessionCompleted();
            }
        }.start();
    }

    private void pauseTimer() {
        cancelTimer();
        isRunning = false;
        targetEndElapsedMillis = 0L;
        btnStartPause.setText("Tiếp tục");
    }

    private void resetCurrentTimer() {
        cancelTimer();
        isRunning = false;
        targetEndElapsedMillis = 0L;
        remainingMillis = getModeDurationMillis(currentMode);
        updateTimerText(remainingMillis);
        btnStartPause.setText("Bắt đầu");
    }

    private void switchMode(int targetMode, boolean autoStart) {
        cancelTimer();
        isRunning = false;
        targetEndElapsedMillis = 0L;
        currentMode = targetMode;
        remainingMillis = getModeDurationMillis(currentMode);

        boolean isPomodoro = currentMode == MODE_POMODORO;
        tvModeBadge.setText(isPomodoro ? "Cá nhân • Tập trung" : "Cá nhân • Nghỉ ngắn");

        tvTabPomodoro.setTextColor(Color.parseColor(isPomodoro ? "#333333" : "#757575"));
        tvTabPomodoro.setTypeface(null, isPomodoro ? Typeface.BOLD : Typeface.NORMAL);
        indicatorPomodoro.setVisibility(isPomodoro ? View.VISIBLE : View.INVISIBLE);

        tvTabShortBreak.setTextColor(Color.parseColor(!isPomodoro ? "#333333" : "#757575"));
        tvTabShortBreak.setTypeface(null, !isPomodoro ? Typeface.BOLD : Typeface.NORMAL);
        indicatorShortBreak.setVisibility(!isPomodoro ? View.VISIBLE : View.INVISIBLE);

        updateTimerText(remainingMillis);
        btnStartPause.setText("Bắt đầu");

        if (autoStart) {
            startTimer();
        }
    }

    private void onSessionCompleted() {
        playNotificationSound(soundIndex, volumePercent);

        int nextMode;
        String message;
        if (currentMode == MODE_POMODORO) {
            completedCount++;
            prefs.edit().putInt(KEY_COMPLETED_COUNT, completedCount).apply();
            updatePomodoroCountUi();
            nextMode = MODE_SHORT_BREAK;
            message = "Hoàn thành Pomodoro! Chuyển sang Nghỉ ngắn.";
        } else {
            nextMode = MODE_POMODORO;
            message = "Hết giờ nghỉ ngắn! Sẵn sàng cho phiên Pomodoro tiếp theo.";
        }

        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        switchMode(nextMode, autoTransition);
    }

    private void saveSettingsFromUi() {
        int newPomodoro = parsePositiveMinutes(etPomodoroMinutes, "Nhập số phút từ 1 đến 180");
        if (newPomodoro < 0) {
            return;
        }
        int newShortBreak = parsePositiveMinutes(etShortBreakMinutes, "Nhập số phút từ 1 đến 180");
        if (newShortBreak < 0) {
            return;
        }

        pomodoroMinutes = newPomodoro;
        shortBreakMinutes = newShortBreak;
        autoTransition = cbAutoTransition.isChecked();
        hideCount = cbHideCount.isChecked();
        soundIndex = Math.max(0, spinnerTimerSound.getSelectedItemPosition());
        volumePercent = seekBarVolume.getProgress();

        prefs.edit()
                .putInt(KEY_POMODORO_MINUTES, pomodoroMinutes)
                .putInt(KEY_SHORT_BREAK_MINUTES, shortBreakMinutes)
                .putBoolean(KEY_AUTO_TRANSITION, autoTransition)
                .putBoolean(KEY_HIDE_COUNT, hideCount)
                .putInt(KEY_SOUND_INDEX, soundIndex)
                .putInt(KEY_VOLUME, volumePercent)
                .apply();

        updatePomodoroCountUi();
        if (!isRunning) {
            remainingMillis = getModeDurationMillis(currentMode);
            updateTimerText(remainingMillis);
            btnStartPause.setText("Bắt đầu");
        }

        Toast.makeText(this, "Đã lưu cài đặt đồng hồ", Toast.LENGTH_SHORT).show();
    }

    private int parsePositiveMinutes(EditText editText, String errorMsg) {
        String text = editText.getText().toString().trim();
        if (text.isEmpty()) {
            editText.setError(errorMsg);
            editText.requestFocus();
            return -1;
        }
        try {
            int minutes = Integer.parseInt(text);
            if (minutes < 1 || minutes > 180) {
                editText.setError(errorMsg);
                editText.requestFocus();
                return -1;
            }
            return minutes;
        } catch (NumberFormatException e) {
            editText.setError(errorMsg);
            editText.requestFocus();
            return -1;
        }
    }

    private void updatePomodoroCountUi() {
        tvPomodoroCount.setText("Đã xong: " + completedCount + " phiên");
        tvPomodoroCount.setVisibility(hideCount ? View.GONE : View.VISIBLE);
    }

    private void updateTimerText(long millis) {
        long totalSeconds = Math.max(0L, (millis + 999L) / 1000L);
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        tvTimer.setText(String.format(Locale.US, "%02d:%02d", minutes, seconds));
    }

    private long getModeDurationMillis(int mode) {
        int minutes = (mode == MODE_SHORT_BREAK) ? shortBreakMinutes : pomodoroMinutes;
        return minutes * 60L * 1000L;
    }

    private void cancelTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }

    private void playNotificationSound(int selectedSoundIndex, int volume) {
        // Mục cuối ("Im lặng") hoặc âm lượng 0% thì không phát tiếng
        if (selectedSoundIndex == 3 || volume <= 0) {
            return;
        }
        soundHandler.removeCallbacksAndMessages(null);
        releaseAudioTrack();

        final int sampleRate = 22050;
        short[] samples;
        if (selectedSoundIndex == 0) {
            samples = buildTwinkleSamples(sampleRate);
        } else if (selectedSoundIndex == 1) {
            samples = buildBellSamples(sampleRate);
        } else {
            samples = buildDigitalSamples(sampleRate);
        }

        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.length * 2)
                    .build();
            track.write(samples, 0, samples.length);
            float gain = Math.max(0f, Math.min(1f, volume / 100f));
            track.setVolume(gain);
            track.play();
            activeAudioTrack = track;

            long durationMs = (samples.length * 1000L) / sampleRate;
            soundHandler.postDelayed(this::releaseAudioTrack, durationMs + 300L);
        } catch (RuntimeException e) {
            playSystemRingtoneFallback();
        }
    }

    private short[] buildTwinkleSamples(int sampleRate) {
        double[] notes = {523.25, 659.25, 783.99, 1046.50}; // C5, E5, G5, C6
        int noteLen = (int) (sampleRate * 0.35);
        short[] buffer = new short[noteLen * notes.length];
        for (int n = 0; n < notes.length; n++) {
            double freq = notes[n];
            int offset = n * noteLen;
            for (int i = 0; i < noteLen; i++) {
                double t = (double) i / sampleRate;
                double env = Math.exp(-5.0 * t) * Math.min(1.0, i / 120.0);
                double wave = Math.sin(2.0 * Math.PI * freq * t) * 0.75
                        + Math.sin(2.0 * Math.PI * freq * 2.0 * t) * 0.25;
                buffer[offset + i] = (short) (wave * env * 28000);
            }
        }
        return buffer;
    }

    private short[] buildBellSamples(int sampleRate) {
        int strikeLen = (int) (sampleRate * 0.9);
        short[] buffer = new short[strikeLen * 2];
        for (int s = 0; s < 2; s++) {
            int offset = s * strikeLen;
            for (int i = 0; i < strikeLen; i++) {
                double t = (double) i / sampleRate;
                double env = Math.exp(-3.8 * t) * Math.min(1.0, i / 100.0);
                double wave = Math.sin(2.0 * Math.PI * 880.0 * t) * 0.65
                        + Math.sin(2.0 * Math.PI * 1318.5 * t) * 0.25
                        + Math.sin(2.0 * Math.PI * 1760.0 * t) * 0.10;
                buffer[offset + i] = (short) (wave * env * 30000);
            }
        }
        return buffer;
    }

    private short[] buildDigitalSamples(int sampleRate) {
        int beepLen = (int) (sampleRate * 0.16);
        int gapLen = (int) (sampleRate * 0.12);
        int step = beepLen + gapLen;
        short[] buffer = new short[step * 4];
        for (int b = 0; b < 4; b++) {
            int offset = b * step;
            for (int i = 0; i < beepLen; i++) {
                double t = (double) i / sampleRate;
                double env = Math.min(1.0, i / 60.0) * Math.min(1.0, (beepLen - i) / 60.0);
                double wave = Math.sin(2.0 * Math.PI * 1800.0 * t);
                buffer[offset + i] = (short) (wave * env * 28000);
            }
        }
        return buffer;
    }

    private void playSystemRingtoneFallback() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) {
                uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            if (uri != null) {
                Ringtone r = RingtoneManager.getRingtone(getApplicationContext(), uri);
                if (r != null) {
                    r.play();
                }
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void releaseAudioTrack() {
        if (activeAudioTrack != null) {
            try {
                if (activeAudioTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                    activeAudioTrack.stop();
                }
                activeAudioTrack.release();
            } catch (RuntimeException ignored) {
            }
            activeAudioTrack = null;
        }
    }
}
