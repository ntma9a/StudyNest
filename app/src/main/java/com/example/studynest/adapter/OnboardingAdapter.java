package com.example.studynest.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studynest.R;

public class OnboardingAdapter
        extends RecyclerView.Adapter<OnboardingAdapter.OnboardingViewHolder> {

    private final String[] titles = {
            "Chào mừng đến với StudyNest",
            "Tổng quan học tập",
            "Thời khóa biểu",
            "Danh sách việc cần làm",
            "Widget StudyNest"
    };

    // Mỗi trang có một ảnh riêng.
    // Số 0 nghĩa là chưa có ảnh minh họa.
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

        if (imageRes != 0) {
            holder.illustration.setImageResource(imageRes);
            holder.illustration.setVisibility(View.VISIBLE);
        } else {
            holder.illustration.setImageDrawable(null);
            holder.illustration.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return titles.length;
    }

    static class OnboardingViewHolder extends RecyclerView.ViewHolder {

        TextView title;
        TextView description;
        ImageView illustration;

        public OnboardingViewHolder(@NonNull View itemView) {
            super(itemView);

            title = itemView.findViewById(R.id.onboardingTitle);
            description = itemView.findViewById(R.id.onboardingDescription);
            illustration = itemView.findViewById(R.id.onboardingIllustration);
        }
    }
}
