package com.example.studynest;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;

/**
 * Kiểm thử giao diện và chức năng Đồng hồ tập trung (Pomodoro / Nghỉ ngắn, không có Nghỉ dài).
 */
@RunWith(AndroidJUnit4.class)
public class FocusTimerActivityTest {

    @Before
    public void resetPrefs() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("studynest_focus_prefs", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit();
    }

    @Test
    public void focusTimer_hasNoLongBreak_andSupportsSettingsAndModes() {
        try (ActivityScenario<FocusTimerActivity> scenario =
                     ActivityScenario.launch(FocusTimerActivity.class)) {

            // Xác nhận không có Nghỉ dài / Long Break
            onView(withText("Nghỉ dài")).check(doesNotExist());
            onView(withText("Long Break")).check(doesNotExist());

            // Mặc định hiển thị 25:00 ở chế độ Pomodoro
            onView(withId(R.id.tv_timer)).check(matches(withText("25:00")));

            // Sửa Pomodoro thành 40 phút, Nghỉ ngắn thành 5 phút và Lưu
            onView(withId(R.id.et_pomodoro_minutes))
                    .perform(scrollTo(), replaceText("40"), closeSoftKeyboard());
            onView(withId(R.id.et_short_break_minutes))
                    .perform(scrollTo(), replaceText("5"), closeSoftKeyboard());
            onView(withId(R.id.btn_save_settings)).perform(scrollTo(), click());

            onView(withId(R.id.tv_timer)).check(matches(withText("40:00")));

            // Chuyển sang tab Nghỉ ngắn -> hiển thị 05:00
            onView(withId(R.id.tab_short_break)).perform(scrollTo(), click());
            onView(withId(R.id.tv_timer)).check(matches(withText("05:00")));

            // Quay lại Pomodoro -> hiển thị 40:00
            onView(withId(R.id.tab_pomodoro)).perform(scrollTo(), click());
            onView(withId(R.id.tv_timer)).check(matches(withText("40:00")));

            // Tick Ẩn số phiên Pomodoro -> tv_pomodoro_count bị ẩn
            onView(withId(R.id.cb_hide_count)).perform(scrollTo(), click());
            onView(withId(R.id.tv_pomodoro_count)).check(matches(not(isDisplayed())));

            // Bấm nghe thử âm thanh không lỗi
            onView(withId(R.id.btn_preview_sound)).perform(scrollTo(), click());

            // Bắt đầu -> đổi nút thành Tạm dừng, bấm lại -> Tiếp tục, Đặt lại -> 40:00 & Bắt đầu
            onView(withId(R.id.btn_start_pause)).perform(scrollTo(), click());
            onView(withId(R.id.btn_start_pause)).check(matches(withText("Tạm dừng")));

            onView(withId(R.id.btn_start_pause)).perform(click());
            onView(withId(R.id.btn_start_pause)).check(matches(withText("Tiếp tục")));

            onView(withId(R.id.btn_reset_timer)).perform(click());
            onView(withId(R.id.btn_start_pause)).check(matches(withText("Bắt đầu")));
            onView(withId(R.id.tv_timer)).check(matches(withText("40:00")));
        }
    }
}
