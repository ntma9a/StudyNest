package com.example.studynest.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Lưu ảnh đại diện vào bộ nhớ trong của app, mỗi tài khoản một file riêng:
 *   files/avatars/avatar_<uid>.jpg
 * → Tắt hẳn app vẫn còn ảnh, đổi tài khoản không bị lộ ảnh của người khác.
 */
public final class AvatarStore {

    private static final int MAX_SIZE = 512;

    private AvatarStore() {
    }

    private static File fileCua(Context context, String uid) {
        File dir = new File(context.getFilesDir(), "avatars");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        String safeUid = (uid == null || uid.trim().isEmpty()) ? "guest" : uid.replaceAll("[^A-Za-z0-9_-]", "_");
        return new File(dir, "avatar_" + safeUid + ".jpg");
    }

    /** Đọc ảnh từ thư viện, thu nhỏ, xoay đúng chiều theo EXIF rồi lưu cho tài khoản uid. */
    public static Bitmap luuTuUri(Context context, String uid, Uri uri) throws Exception {
        // 1. Đọc kích thước để thu nhỏ
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        while ((bounds.outWidth / (sample * 2)) >= MAX_SIZE && (bounds.outHeight / (sample * 2)) >= MAX_SIZE) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            bitmap = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bitmap == null) return null;

        // 2. Xoay theo EXIF (ảnh chụp dọc từ camera hay bị nằm ngang)
        int goc = 0;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in != null) {
                ExifInterface exif = new ExifInterface(in);
                int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (o == ExifInterface.ORIENTATION_ROTATE_90) goc = 90;
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) goc = 180;
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) goc = 270;
            }
        } catch (Exception ignored) {
        }
        if (goc != 0) {
            Matrix m = new Matrix();
            m.postRotate(goc);
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
        }

        // 3. Ghi ra file
        try (FileOutputStream out = new FileOutputStream(fileCua(context, uid))) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
        }
        return bitmap;
    }

    /** Ảnh đại diện đã lưu của tài khoản, hoặc null nếu chưa có. */
    public static Bitmap doc(Context context, String uid) {
        File f = fileCua(context, uid);
        if (!f.exists()) return null;
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }
}
