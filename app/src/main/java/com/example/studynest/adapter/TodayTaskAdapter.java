package com.example.studynest.adapter;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studynest.R;
import com.example.studynest.model.TaskItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter hiển thị danh sách nhiệm vụ hôm nay trên Trang chủ.
 */
public class TodayTaskAdapter extends RecyclerView.Adapter<TodayTaskAdapter.TaskViewHolder> {

    public interface OnTaskCheckedListener {
        void onTaskToggled(TaskItem task, boolean isDone);
    }

    private final List<TaskItem> items = new ArrayList<>();
    private final OnTaskCheckedListener listener;

    public TodayTaskAdapter(OnTaskCheckedListener listener) {
        this.listener = listener;
    }

    public void submitList(List<TaskItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_today_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskItem item = items.get(position);
        Context context = holder.itemView.getContext();

        holder.tvTitle.setText(item.getTitle());
        applyStrikeThrough(holder.tvTitle, item.isDone());

        String time = item.getDueTime();
        holder.tvTime.setText(time == null || time.trim().isEmpty() ? "Hôm nay" : "Hôm nay • " + time);

        bindPriorityBadge(context, holder.tvPriority, item.getPriority());

        holder.cbDone.setOnCheckedChangeListener(null);
        holder.cbDone.setChecked(item.isDone());
        holder.cbDone.setOnCheckedChangeListener((buttonView, isChecked) -> {
            item.setDone(isChecked);
            applyStrikeThrough(holder.tvTitle, isChecked);
            if (listener != null) {
                listener.onTaskToggled(item, isChecked);
            }
        });

        boolean isLast = position == items.size() - 1;
        holder.divider.setVisibility(isLast ? View.GONE : View.VISIBLE);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static void applyStrikeThrough(TextView tv, boolean done) {
        if (done) {
            tv.setPaintFlags(tv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            tv.setAlpha(0.6f);
        } else {
            tv.setPaintFlags(tv.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            tv.setAlpha(1.0f);
        }
    }

    private static void bindPriorityBadge(Context context, TextView badge, String priority) {
        int bgColor;
        int textColor;
        if (TaskItem.PRIORITY_HIGH.equals(priority)) {
            badge.setText("Quan trọng");
            bgColor = ContextCompat.getColor(context, R.color.priority_high_bg);
            textColor = ContextCompat.getColor(context, R.color.priority_high_text);
        } else if (TaskItem.PRIORITY_LOW.equals(priority)) {
            badge.setText("Thấp");
            bgColor = ContextCompat.getColor(context, R.color.priority_low_bg);
            textColor = ContextCompat.getColor(context, R.color.priority_low_text);
        } else {
            badge.setText("Trung bình");
            bgColor = ContextCompat.getColor(context, R.color.priority_medium_bg);
            textColor = ContextCompat.getColor(context, R.color.priority_medium_text);
        }

        android.graphics.drawable.GradientDrawable pill =
                new android.graphics.drawable.GradientDrawable();
        pill.setColor(bgColor);
        pill.setCornerRadius(
                30f * context.getResources().getDisplayMetrics().density
        );
        badge.setBackground(pill);
        badge.setTextColor(textColor);
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        final CheckBox cbDone;
        final TextView tvTitle;
        final TextView tvTime;
        final TextView tvPriority;
        final View divider;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            cbDone = itemView.findViewById(R.id.cb_task_done);
            tvTitle = itemView.findViewById(R.id.tv_task_title);
            tvTime = itemView.findViewById(R.id.tv_task_time);
            tvPriority = itemView.findViewById(R.id.tv_task_priority);
            divider = itemView.findViewById(R.id.v_task_divider);
        }
    }
}
