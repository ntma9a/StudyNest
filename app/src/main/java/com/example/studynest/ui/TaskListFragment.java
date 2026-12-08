package com.example.studynest.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.studynest.MainActivity;
import com.example.studynest.R;

/**
 * Màn hình nhánh Danh sách nhiệm vụ đầy đủ (do thành viên nhóm phụ trách hoàn thiện).
 */
public class TaskListFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.listcv, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainActivity.bindBackToHome(this, view, R.id.btn_back_tasks);
    }
}
