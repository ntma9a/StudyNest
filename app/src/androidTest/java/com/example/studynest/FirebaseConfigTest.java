package com.example.studynest;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Kiểm tra cấu hình Firebase gốc (studynest-45de3) được nạp từ google-services.json.
 */
@RunWith(AndroidJUnit4.class)
public class FirebaseConfigTest {

    @Test
    public void firebaseOptions_matchRootProject() {
        FirebaseOptions options = FirebaseApp.getInstance().getOptions();
        assertEquals("studynest-45de3", options.getProjectId());
        assertEquals("1:866781474553:android:9810829f19d63089b73c28", options.getApplicationId());
        assertNotNull(FirebaseAuth.getInstance());
        assertNotNull(FirebaseFirestore.getInstance());
    }
}
