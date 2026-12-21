package com.example.studynest.util;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gửi thông báo của StudyNest tới email của người dùng qua EmailJS (https://www.emailjs.com).
 *
 * CÀI ĐẶT (làm 1 lần):
 *  1. Tạo tài khoản EmailJS → Email Services → Add Service (chọn Gmail) → lấy SERVICE_ID.
 *  2. Email Templates → Create Template:
 *       - To Email : {{to_email}}
 *       - Subject  : [StudyNest] {{title}}
 *       - Content  : {{message}}  (gửi lúc {{time}})
 *     → lấy TEMPLATE_ID.
 *  3. Account → General: lấy Public Key và Private Key, điền vào bên dưới.
 *  4. Account → Security: bật "Allow EmailJS API for non-browser applications"
 *     (nếu không bật, EmailJS sẽ từ chối yêu cầu gửi từ app Android).
 */
public final class EmailSender {

    // ====== ĐIỀN THÔNG TIN EMAILJS CỦA NHÓM VÀO ĐÂY ======
    private static final String SERVICE_ID = "YOUR_SERVICE_ID";
    private static final String TEMPLATE_ID = "YOUR_TEMPLATE_ID";
    private static final String PUBLIC_KEY = "YOUR_PUBLIC_KEY";
    private static final String PRIVATE_KEY = "YOUR_PRIVATE_KEY";
    // =====================================================

    private static final String TAG = "EmailSender";
    private static final String API_URL = "https://api.emailjs.com/api/v1.0/email/send";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private EmailSender() {
    }

    public static boolean daCauHinh() {
        return !SERVICE_ID.startsWith("YOUR_") && !TEMPLATE_ID.startsWith("YOUR_")
                && !PUBLIC_KEY.startsWith("YOUR_");
    }

    /** Email của tài khoản đang đăng nhập, hoặc null nếu chưa đăng nhập. */
    public static String layEmailNguoiDung() {
        try {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null && user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                return user.getEmail().trim();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Gửi thông báo tới email của người dùng đang đăng nhập (chạy nền). */
    public static void guiThongBaoQuaEmail(String title, String message) {
        guiThongBaoQuaEmail(layEmailNguoiDung(), title, message, null);
    }

    /**
     * Gửi email ở luồng nền.
     *
     * @param onDone chạy sau khi gửi xong (có thể null) – dùng cho BroadcastReceiver.goAsync().
     */
    public static void guiThongBaoQuaEmail(String toEmail, String title, String message, Runnable onDone) {
        if (toEmail == null || toEmail.isEmpty() || !daCauHinh()) {
            if (!daCauHinh()) Log.w(TAG, "Chưa điền SERVICE_ID / TEMPLATE_ID / PUBLIC_KEY của EmailJS");
            if (onDone != null) onDone.run();
            return;
        }

        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                JSONObject params = new JSONObject();
                params.put("to_email", toEmail);
                params.put("title", title);
                params.put("message", message);
                params.put("time", new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault()).format(new Date()));

                JSONObject body = new JSONObject();
                body.put("service_id", SERVICE_ID);
                body.put("template_id", TEMPLATE_ID);
                body.put("user_id", PUBLIC_KEY);
                if (!PRIVATE_KEY.startsWith("YOUR_")) {
                    body.put("accessToken", PRIVATE_KEY);
                }
                body.put("template_params", params);

                conn = (HttpURLConnection) new URL(API_URL).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }

                int code = conn.getResponseCode();
                if (code == 200) {
                    Log.d(TAG, "Đã gửi email thông báo tới " + toEmail);
                } else {
                    Log.w(TAG, "EmailJS trả về mã lỗi " + code);
                }
            } catch (Exception e) {
                Log.w(TAG, "Không gửi được email: " + e.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
                if (onDone != null) onDone.run();
            }
        });
    }
}
