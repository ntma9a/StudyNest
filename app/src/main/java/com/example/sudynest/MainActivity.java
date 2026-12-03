package com.example.studynest;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.sudynest.R;

public class HomeFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.home, container, false);

        ImageButton btnFocusClock = view.findViewById(R.id.btn_focus_clock);
        ImageButton btnNotification = view.findViewById(R.id.btn_notification);
        TextView tvSeeAllTasks = view.findViewById(R.id.tv_see_all_tasks);

        btnFocusClock.setOnClickListener(v ->
                startActivity(new Intent(getActivity(), TapTrungActivity.class)));

        btnNotification.setOnClickListener(v ->
                startActivity(new Intent(getActivity(), ThongBaoActivity.class)));

        tvSeeAllTasks.setOnClickListener(v ->
                startActivity(new Intent(getActivity(), TasksActivity.class)));

        return view;
    }
}