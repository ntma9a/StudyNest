package com.example.studynest.adapter;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studynest.R;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class OnboardingAdapter
        extends RecyclerView.Adapter<OnboardingAdapter.OnboardingViewHolder> {

    private static final ExecutorService IMAGE_EXECUTOR =
            Executors.newFixedThreadPool(2);
    private static final Handler MAIN_HANDLER =
            new Handler(Looper.getMainLooper());

    // Giới hạn kích thước giải mã khi View chưa được đo xong.
    private static final int FALLBACK_WIDTH_PX = 800;
    private static final int FALLBACK_HEIGHT_PX = 1000;

    private final String[] titles = {
            "Chào mừng đến với StudyNest",
            "Tổng quan học tập",
            "Thời khóa biểu",
            "Danh sách việc cần làm",
            "Widget StudyNest"
    };

    private final int[] illustrations = {
            R.drawable.onboarding_welcome,
            R.drawable.onboarding_home,
            R.drawable.onboarding_schedule,
            R.drawable.onboarding_tasks,
            R.drawable.onboarding_widgets
    };

    private final String[] descriptions = {
            "Ứng dụng giúp bạn quản lý thời gian"
                    + " học tập và công việc theo thời gian.",

            "Theo dõi hoạt động học tập của bạn "
                    + "và nắm bắt những nhiệm vụ cần hoàn thành trong ngày.",

            "Quản lý lịch học theo tuần, "
                    + "theo dõi môn học, thời gian và địa điểm học tập.",

            "Tạo nhiệm vụ, thiết lập thời hạn, "
                    + "sắp xếp mức độ ưu tiên và đánh dấu hoàn thành.",

            "Đưa danh sách việc cần làm và thời khóa biểu ra màn hình chính. "
                    + "Nhấn giữ khoảng trống trên màn hình chính, chọn Widget, "
                    + "tìm StudyNest, sau đó nhấn giữ hoặc kéo widget mong muốn "
                    + "ra màn hình chính. Bạn có thể di chuyển hoặc thay đổi "
                    + "kích thước widget sau khi thêm."
    };

    @NonNull
    @Override
    public OnboardingViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_onboarding, parent, false);
        return new OnboardingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull OnboardingViewHolder holder, int position) {

        holder.title.setText(titles[position]);
        holder.description.setText(descriptions[position]);

        int imageRes = illustrations[position];
        holder.bindImage(imageRes);
    }

    @Override
    public void onViewRecycled(@NonNull OnboardingViewHolder holder) {
        holder.clearImage();
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return titles.length;
    }

    private static Bitmap decodeSampledBitmap(
            Resources resources, int imageRes, int requestedWidth, int requestedHeight) {

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;

        // openRawResource + decodeStream tránh tự scale ảnh theo density.
        try (InputStream input = resources.openRawResource(imageRes)) {
            BitmapFactory.decodeStream(input, null, bounds);
        } catch (Exception e) {
            return null;
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        int sampleSize = 1;
        while ((bounds.outWidth / (sampleSize * 2)) >= requestedWidth
                && (bounds.outHeight / (sampleSize * 2)) >= requestedHeight) {
            sampleSize *= 2;
        }

        BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
        decodeOptions.inSampleSize = sampleSize;
        decodeOptions.inPreferredConfig = Bitmap.Config.ARGB_8888;
        decodeOptions.inDither = true;

        try (InputStream input = resources.openRawResource(imageRes)) {
            return BitmapFactory.decodeStream(input, null, decodeOptions);
        } catch (Exception e) {
            return null;
        }
    }

    static class OnboardingViewHolder extends RecyclerView.ViewHolder {

        final TextView title;
        final TextView description;
        final ImageView illustration;

        private Future<?> imageTask;
        private int boundImageRes;
        private int bindVersion;

        OnboardingViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.onboardingTitle);
            description = itemView.findViewById(R.id.onboardingDescription);
            illustration = itemView.findViewById(R.id.onboardingIllustration);
        }

        void bindImage(int imageRes) {
            cancelImageTask();
            boundImageRes = imageRes;
            final int currentVersion = ++bindVersion;

            illustration.setImageDrawable(null);
            illustration.setVisibility(imageRes == 0 ? View.GONE : View.VISIBLE);
            if (imageRes == 0) return;

            final Resources resources = itemView.getResources();
            int width = illustration.getWidth();
            int height = illustration.getHeight();
            if (width <= 0) width = FALLBACK_WIDTH_PX;
            if (height <= 0) height = FALLBACK_HEIGHT_PX;
            final int targetWidth = width;
            final int targetHeight = height;

            imageTask = IMAGE_EXECUTOR.submit(() -> {
                Bitmap bitmap = decodeSampledBitmap(
                        resources, imageRes, targetWidth, targetHeight);

                MAIN_HANDLER.post(() -> {
                    if (bindVersion == currentVersion
                            && boundImageRes == imageRes) {
                        illustration.setImageBitmap(bitmap);
                    } else if (bitmap != null && !bitmap.isRecycled()) {
                        bitmap.recycle();
                    }
                });
            });
        }

        void clearImage() {
            cancelImageTask();
            bindVersion++;
            boundImageRes = 0;
            illustration.setImageDrawable(null);
            illustration.setVisibility(View.GONE);
        }

        private void cancelImageTask() {
            if (imageTask != null) {
                imageTask.cancel(true);
                imageTask = null;
            }
        }
    }
}
